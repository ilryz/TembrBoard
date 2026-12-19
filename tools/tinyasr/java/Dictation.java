package local.pixelboard.asr;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.inputmethodservice.InputMethodService;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.Toast;

import java.io.*;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.zip.GZIPInputStream;

/** Entry points are invoked by the PixelBoard 1.4.1 input method, on its UI thread. */
public final class Dictation {
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final ExecutorService ASR = Executors.newSingleThreadExecutor();
    private static final ExecutorService CAPTURE = Executors.newSingleThreadExecutor();
    private static final ExecutorService LOADER = Executors.newSingleThreadExecutor();
    private static final int LAUNCH = -10042, DIRECT = -10190, STOP = -10066;
    private static Dictation current;
    // Only LOADER owns this handle. Queue all requests through ASR so unload
    // cannot run while a native session is using it, even after a field change.
    private static long models;
    private static ModelCatalog.Pack loaded;
    private static void unload() {
        if (models != 0) { Engine.unload(models); models = 0; }
        loaded = null;
    }
    private static final Runnable RELEASE = () -> ASR.execute(() -> LOADER.execute(Dictation::unload));

    private static boolean installed(Context app, ModelCatalog.Pack pack) {
        return pack.bundled() || ModelStore.file(app.getNoBackupFilesDir(), pack).isFile();
    }

    private static Future<Long> load(Context app, ModelCatalog.Pack pack) {
        return LOADER.submit(() -> {
            if (loaded != pack) unload();
            if (models == 0) {
                String path = pack.bundled() ? asset(app,pack.name + ".tzf")
                        : ModelStore.file(app.getNoBackupFilesDir(), pack).getAbsolutePath();
                models = Engine.load(path, asset(app,"silero_vad.onnx"));
                if (models == 0) throw new IOException("model");
                loaded = pack;
            }
            return models;
        });
    }

    /** Prepare only the model assets. No input connection or audio device needed. */
    public static void warm(InputMethodService service, EditorInfo info) {
        try {
            if (Looper.myLooper() != Looper.getMainLooper() || current != null || !allowed(info)
                    || service.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
                return;
            Context app = service.getApplicationContext();
            if (!VoiceChoice.tiny(service)) return;
            ModelCatalog model = ModelCatalog.match(KeyboardLanguage.current(service));
            if (model == null || !installed(app, model.pack)) return;
            UI.removeCallbacks(RELEASE);
            UI.postDelayed(RELEASE, 60_000);
            ASR.execute(() -> load(app, model.pack));
        } catch (RuntimeException | LinkageError ignored) {
            // Optional preloading. An explicit tap can still try a cold start.
        }
    }

    private final InputMethodService ime;
    private final InputConnection field;
    private final LiveEditor editor;
    private final Transcript stream;
    private final Context app;
    private final ModelCatalog model;
    private volatile boolean stopping, cancelled;
    private volatile long stopAt;
    private final EchoSignal signal = new EchoSignal();
    private EchoHost echo;
    private String previousDraft = "";
    private final EchoAudio audio = new EchoAudio();
    private final Runnable tick = new Runnable() {
        public void run() {
            if (current != Dictation.this || echo == null) return;
            if (!valid() || (!stopping && !echo.attached())) { detach(ime); return; }
            UI.postDelayed(this, 250);
        }
    };

    public static void insets(InputMethodService service, InputMethodService.Insets out) {
        Dictation run = current;
        if (run != null && run.ime == service && run.echo != null) run.echo.insets(out);
    }

    private Dictation(InputMethodService service, ModelCatalog model) {
        ime = service;
        this.model = model;
        app = ime.getApplicationContext();
        field = ime.getCurrentInputConnection();
        if (field == null) throw new IllegalStateException();
        editor = new LiveEditor(new AndroidEditor(field));
        stream = new Transcript(editor.needSpace);
    }

    private static boolean allowed(EditorInfo e) {
        if (e == null || (e.inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false;
        int kind = e.inputType & InputType.TYPE_MASK_VARIATION;
        return kind != InputType.TYPE_TEXT_VARIATION_PASSWORD &&
               kind != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD &&
               kind != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
    }

    private boolean valid() {
        return current == this && !cancelled && ime.isInputViewShown() &&
            ime.getCurrentInputConnection() == field && allowed(ime.getCurrentInputEditorInfo());
    }

    /** Return true exactly when the original key must be consumed. */
    public static boolean key(InputMethodService service, int code, Object data) {
        boolean mic = code == LAUNCH || code == DIRECT;
        // Return to Gboard's original dispatcher with the entire event intact.
        // This includes resume and direct-start requests from native dictation.
        if (mic && !VoiceChoice.tiny(service)) {
            if (Looper.myLooper() == Looper.getMainLooper() && current != null) detach(current.ime);
            return false;
        }
        if (Looper.myLooper() != Looper.getMainLooper()) return mic;
        if (!mic) {
            if (current == null || current.ime != service) return false;
            if (code == STOP) { current.stop(); return true; }
            // Let the user's first edit take effect on the visible text.
            if (code > 0 || code == -5 || code == -4) detach(service);
            return false;
        }
        // Never start from a request to resume, a connection retry, or an app's auto-start.
        if (code == LAUNCH && data != null && !"".equals(data)) return true;
        try {
            if (current != null && current.stopping) detach(current.ime);
            if (current != null) {
                if (current.ime == service) { current.stop(); return true; }
                detach(current.ime);
            }
            if (!service.isInputViewShown() || !allowed(service.getCurrentInputEditorInfo())) {
                note(service, "Диктовка доступна в обычном текстовом поле");
                return true;
            }
            Locale locale = KeyboardLanguage.current(service);
            ModelCatalog model = ModelCatalog.match(locale);
            if (model == null) {
                note(service, locale == null ? "Выбери язык клавиатуры и повтори диктовку"
                        : "В TinyASR пока нет модели для этой раскладки (" + locale.toLanguageTag() + ")");
                return true;
            }
            if (!installed(service, model.pack)) {
                ModelPrompt.ask(service, locale, model.pack);
                return true;
            }
            if (service.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                note(service, "Разреши TembrBoard доступ к микрофону и нажми ещё раз");
                service.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + service.getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return true;
            }
            Dictation run = new Dictation(service, model);
            current = run;
            try {
                run.echo = EchoHost.attach(service,run.signal,model.decoder,run::stop);
            } catch (RuntimeException | LinkageError failure) {
                detach(service);
                note(service, "Панель диктовки недоступна. Открой обычную клавиатуру");
                return true;
            }
            UI.post(run.tick);
            UI.removeCallbacks(RELEASE);
            CAPTURE.execute(run::capture);
            ASR.execute(run::listen);
        } catch (RuntimeException | LinkageError failure) {
            detach(service);
            note(service, "Не удалось начать диктовку. Поставь курсор без выделения текста");
        }
        return true;
    }

    private static void note(Context c, String text) {
        try { Toast.makeText(c.getApplicationContext(), text, Toast.LENGTH_LONG).show(); }
        catch (RuntimeException ignored) {}
    }


    private void stop() {
        if (stopping) return;
        stopAt = SystemClock.elapsedRealtime();
        stopping = true;
        // Restore the keyboard immediately. The remaining audio still belongs
        // to this field until another edit, focus change, or dictation begins.
        if (echo != null) { echo.dismiss(); echo = null; }
    }

    public static void detach(InputMethodService service) {
        ModelPrompt.close();
        Dictation run = current;
        if (run == null || run.ime != service) return;
        current = null;
        run.cancelled = true;
        run.stopping = true;
        run.audio.discard();
        UI.removeCallbacks(run.tick);
        try {
            if (run.echo != null) run.echo.remove();
        } catch (RuntimeException ignored) {}
        run.echo = null;
        run.previousDraft = "";
        try {
            if (service.getCurrentInputConnection() == run.field) run.editor.close();
        } catch (RuntimeException ignored) {}
        UI.removeCallbacks(RELEASE);
        UI.postDelayed(RELEASE, 60_000);
    }

    private static String asset(Context c, String name) throws IOException {
        File dir = c.getNoBackupFilesDir();
        File file = new File(dir, "tinyasr-" + ModelCatalog.REVISION.substring(0, 7) + "-" + name);
        if (!file.isFile()) {
            File tmp = File.createTempFile("pbt", ".tmp", dir);
            try {
                try (InputStream input = new GZIPInputStream(c.getAssets().open("tinyasr/" + name + ".gz"));
                     OutputStream out = new BufferedOutputStream(new FileOutputStream(tmp))) {
                    byte[] buf = new byte[65536];
                    for (int n; (n = input.read(buf)) != -1;) out.write(buf, 0, n);
                }
                if (!tmp.renameTo(file)) throw new IOException("model rename");
            } finally { if (tmp.exists()) tmp.delete(); }
        }
        return file.getAbsolutePath();
    }

    private void deliver(String events, boolean finish) throws Exception {
        Transcript.Update update = stream.decode(events, finish);
        if (update == null) return;
        UI.post(() -> {
            if (current != this) return;
            try {
                if (valid() && editor.render(update)) {
                    if (!stopping && !finish && !previousDraft.isEmpty() &&
                            EchoSignal.revised(previousDraft,update.fixed + update.draft))
                        echo.bar.correction();
                    previousDraft=update.draft;
                    return;
                }
            } catch (RuntimeException ignored) {}
            detach(ime);
        });
    }

    private void capture() {
        AudioRecord mic = null;
        boolean failed = false;
        try {
            if (cancelled || stopping) return;
            int min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            if (min <= 0) throw new IOException("input");
            mic = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 128000));
            if (cancelled || stopping) return;
            mic.startRecording();
            if (mic.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) throw new IOException("mic");
            long now = SystemClock.elapsedRealtime();
            UI.post(() -> {
                if (current != this || stopping) return;
                echo.bar.listening();
            });
            short[] frame = new short[EchoAudio.CAPTURE_BLOCK];
            long fed = 0;
            while (!cancelled && !stopping) {
                int n = mic.read(frame,0,frame.length,AudioRecord.READ_BLOCKING);
                if (n < 0) throw new IOException("read");
                if (n == 0) continue;
                if (stopping) n = (int)Math.min(n, (stopAt - now) * 16 - fed);
                if (cancelled || n <= 0) break;
                fed += n;
                signal.accept(frame,n,SystemClock.uptimeMillis());
                if (!audio.push(frame,n)) break;
            }
        } catch (Exception | LinkageError failure) {
            failed = !cancelled && !stopping;
        } finally {
            audio.end(failed);
            if (mic != null) {
                try { mic.stop(); } catch (RuntimeException ignored) {}
                try { mic.release(); } catch (RuntimeException ignored) {}
            }
        }
    }

    private void listen() {
        long session = 0;
        String error = null;
        try {
            if (cancelled) return;
            Future<Long> ready = load(app, model.pack);
            short[] frame = new short[EchoAudio.DECODE_BLOCK];
            int n = audio.read(frame);
            if (cancelled || n == 0) return;
            long handle = ready.get();
            if (cancelled) return;
            session = Engine.start(handle, model.decoder);
            if (session == 0) throw new IOException("session");
            while (!cancelled && n > 0) {
                deliver(Engine.events(session, frame, n), false);
                n = audio.read(frame);
            }
            if (!cancelled) deliver(Engine.events(session, null, 0), true);
        } catch (Exception | LinkageError failure) {
            error = "TinyASR не смог продолжить запись. Проверь микрофон и свободное место";
        } finally {
            audio.discard();
            if (session != 0) Engine.end(session);
            String message = error;
            UI.post(() -> {
                if (current != this) return;
                detach(ime);
                if (message != null) note(ime, message);
            });
        }
    }
}
