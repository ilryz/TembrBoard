package local.pixelboard.asr;

import android.content.Context;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import java.lang.reflect.Method;
import java.util.Locale;

/** Resolver for the supported 18.8.3 base. The Android subtype can lag an internal switch. */
final class KeyboardLanguage {
    private static final Method[] READER = reader();

    private static Method[] reader() {
        try {
            // Same current keyboard metadata as the first choice in Gboard's voice dispatcher.
            // aakf.l() -> pho.i() -> skw.t(). Hook.java verifies all three descriptors.
            Method layout = Class.forName("aakf", false, KeyboardLanguage.class.getClassLoader()).getMethod("l");
            Method primary = layout.getReturnType().getMethod("i");
            Method locale = primary.getReturnType().getMethod("t");
            return new Method[] {layout, primary, locale};
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            return null;
        }
    }

    private static boolean usable(Locale locale) {
        return locale != null && !locale.getLanguage().isEmpty()
            && !"und".equals(locale.getLanguage()) && !"zxx".equals(locale.getLanguage());
    }

    @SuppressWarnings("deprecation")
    static Locale current(Context context) {
        // Cache the method descriptors only. The primary layout can change with the field open.
        if (READER != null) {
            try {
                Object layout = READER[0].invoke(null);
                Object tag = layout == null ? null : READER[1].invoke(layout);
                Locale value = tag == null ? null : (Locale)READER[2].invoke(tag);
                if (usable(value)) return value;
            } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {}
        }
        try {
            InputMethodManager imm = context.getSystemService(InputMethodManager.class);
            InputMethodSubtype subtype = imm == null ? null : imm.getCurrentInputMethodSubtype();
            if (subtype != null) {
                Locale value = Locale.forLanguageTag(subtype.getLanguageTag());
                if (usable(value)) return value;
                value = Locale.forLanguageTag(subtype.getLocale().replace('_', '-'));
                if (usable(value)) return value;
            }
        } catch (RuntimeException | LinkageError ignored) {}
        return null;
    }
}
