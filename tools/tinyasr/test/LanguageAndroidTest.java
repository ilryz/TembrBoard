package local.pixelboard.asr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Looper;
import android.view.WindowManager;
import android.widget.TextView;
import java.lang.reflect.Field;
import java.util.Locale;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, manifest=Config.NONE)
public class LanguageAndroidTest {
    @Test public void activeLayoutReadAtEachTap() throws Exception {
        try (var ctl = Robolectric.buildActivity(Activity.class).setup()) {
            Field active = Class.forName("aakf").getField("active");
            try {
                for (String code : new String[]{"ru-RU", "en-US", "uk-UA", "fr-CA", "eo", "ru"}) {
                    Locale layout = Locale.forLanguageTag(code);
                    active.set(null, layout);
                    assertEquals(layout, KeyboardLanguage.current(ctl.get()));
                }
            } finally { active.set(null, null); }
        }
    }

    @Test public void consentBoundToKeyboardAndCancellable() {
        try (var ctl = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = ctl.get();
            Locale locale = Locale.CANADA_FRENCH;
            ModelCatalog.Pack pack = ModelCatalog.match(locale).pack;
            var token = activity.getWindow().getDecorView().getWindowToken();
            for (int i = 0; i < 2; i++) {
                ModelPrompt.show(activity, token, locale, pack);
                AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
                assertTrue(dialog.isShowing());
                assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG,
                        dialog.getWindow().getAttributes().type);
                assertEquals(token, dialog.getWindow().getAttributes().token);
                TextView text = dialog.findViewById(android.R.id.message);
                assertTrue(text.getText().toString().contains("fr-de"));
                assertTrue(text.getText().toString().contains("GitHub"));
                if (i==0) dialog.getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
                else ModelPrompt.close();
                shadowOf(Looper.getMainLooper()).idle();
                assertFalse(dialog.isShowing());
                assertFalse(ModelStore.file(activity.getNoBackupFilesDir(), pack).exists());
            }
        }
    }
}
