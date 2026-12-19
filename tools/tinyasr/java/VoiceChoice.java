package local.pixelboard.asr;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import android.widget.Toast;

import com.akshaykadam.pixelboard.extension.advancedvoice.GboardAdvancedVoiceSettings;
import com.akshaykadam.pixelboard.extension.rambler.GboardRamblerSettings;

/** Only an explicit user selection may route a mic press to native speech. */
enum VoiceChoice {
    TINY, RAMBLER, STANDARD;
    private static final String STORE = "tembrboard_voice";
    private static final String LOCAL = "tinyasr";

    private static SharedPreferences prefs(Context context) {
        Context storage = context.isDeviceProtectedStorage() ? context
                : context.createDeviceProtectedStorageContext();
        return storage.getSharedPreferences(STORE, Context.MODE_PRIVATE);
    }

    static boolean tiny(Context context) {
        // Old builds intercepted all taps, even with enable_jetson set.
        // Never infer permission to use native dictation from that stale flag.
        try { return prefs(context).getBoolean(LOCAL, true); }
        catch (RuntimeException unavailable) { return true; }
    }

    static VoiceChoice current(Context context) {
        if (tiny(context)) return TINY;
        return GboardRamblerSettings.isRamblerEnabled(context) ? RAMBLER : STANDARD;
    }

    static boolean ru(Context c) {
        return "ru".equals(c.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    String title(Context c) {
        if (this == TINY) return "TinyASR";
        if (this == RAMBLER) return "Rambler";
        return ru(c) ? "Стандартный" : "Standard";
    }

    String summary(Context c) {
        boolean ru = ru(c);
        switch (this) {
            case TINY:
                return ru ? "Быстрая диктовка на устройстве. Язык берётся из раскладки."
                        : "Fast on-device dictation in the current keyboard language.";
            case RAMBLER:
                return ru ? "Диктовка с обработкой речи в Rambler. Может потребоваться интернет."
                        : "Natural voice typing with Rambler. May require internet access.";
            default:
                return ru ? "Обычный голосовой ввод Google." : "Standard Google voice typing.";
        }
    }

    boolean select(Context context) {
        try {
            SharedPreferences p = prefs(context);
            // PixelBoard maintains in-memory runtime flags in addition to the files.
            // Go through its setters, including when a previously disabled mode is reselected.
            if (this == RAMBLER && !GboardAdvancedVoiceSettings.writeEnabled(context, true))
                throw new IllegalStateException("advanced voice");
            if (!GboardAdvancedVoiceSettings.writeBackend(context,
                    this == RAMBLER ? GboardAdvancedVoiceSettings.BACKEND_RAMBLER
                                    : GboardAdvancedVoiceSettings.BACKEND_ADVANCED))
                throw new IllegalStateException("voice backend");
            if (!GboardRamblerSettings.writeRamblerEnabled(context, this == RAMBLER))
                throw new IllegalStateException("native selection");
            if (!p.edit().putBoolean(LOCAL, this == TINY).commit())
                throw new IllegalStateException("microphone route");
            return true;
        } catch (RuntimeException | LinkageError failure) {
            Log.w("TembrBoard", "Unable to change dictation engine", failure);
            Toast.makeText(context, ru(context) ? "Не удалось сохранить выбор диктовки"
                    : "Could not save dictation type", Toast.LENGTH_LONG).show();
            return false;
        }
    }
}
