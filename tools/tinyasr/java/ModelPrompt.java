package local.pixelboard.asr;

import android.app.AlertDialog;
import android.content.Context;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Toast;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** An IME-attached confirmation. Recording always requires a fresh microphone tap. */
final class ModelPrompt {
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final ExecutorService TRANSFER = Executors.newSingleThreadExecutor();
    private static final Locale RU = Locale.forLanguageTag("ru");
    private static AlertDialog prompt;
    private static ModelCatalog.Pack pending;

    static void close() {
        AlertDialog d = prompt;
        prompt = null;
        if (d != null) {
            try { d.dismiss(); } catch (RuntimeException ignored) {}
        }
    }

    static void ask(InputMethodService service, Locale locale, ModelCatalog.Pack pack) {
        try {
            IBinder token = service.getWindow().getWindow().getDecorView().getWindowToken();
            show(service, token, locale, pack);
        } catch (RuntimeException e) {
            close();
            note(service, "Не удалось показать запрос на загрузку. Открой клавиатуру ещё раз");
        }
    }

    static void show(Context context, IBinder token, Locale locale, ModelCatalog.Pack pack) {
        if (pending != null) {
            note(context, "TinyASR уже загружает пакет " + pending.name);
            return;
        }
        if (token == null) throw new IllegalStateException("Keyboard not attached");
        close();
        Context app = context.getApplicationContext();
        String size = String.format(RU, "%.1f МБ", pack.bytes / 1_000_000.0);
        AlertDialog d = new AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Загрузить язык для диктовки?")
                .setMessage(locale.getDisplayName(RU) + " · " + size + "\n\n"
                        + "Пакет TinyASR «" + pack.name + "» загрузится с GitHub один раз. "
                        + "Диктовка работает на телефоне без отправки звука и текста.")
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Загрузить", (dialog, button) -> {
                    if (dialog == prompt && pending == null) start(app, pack);
                })
                .create();
        Window window = d.getWindow();
        WindowManager.LayoutParams params = window.getAttributes();
        params.type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG;
        params.token = token;
        window.setAttributes(params);
        window.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        prompt = d;
        d.setOnDismissListener(dialog -> { if (prompt == d) prompt = null; });
        d.show();
    }

    private static void start(Context app, ModelCatalog.Pack pack) {
        pending = pack;
        note(app, "Загружаю пакет " + pack.name + " для TinyASR");
        TRANSFER.execute(() -> {
            boolean installed;
            try {
                ModelStore.download(app.getNoBackupFilesDir(), pack);
                installed = true;
            } catch (IOException | RuntimeException e) {
                installed = false;
            }
            String status = installed ? "Язык готов. Нажми микрофон для диктовки"
                    : "Не удалось загрузить пакет. Проверь интернет, свободное место и нажми микрофон ещё раз";
            UI.post(() -> {
                pending = null;
                note(app, status);
            });
        });
    }

    private static void note(Context context, String message) {
        try { Toast.makeText(context.getApplicationContext(), message, Toast.LENGTH_LONG).show(); }
        catch (RuntimeException ignored) {}
    }
}
