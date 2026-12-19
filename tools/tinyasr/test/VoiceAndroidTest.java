package local.pixelboard.asr;

import android.app.Activity;
import android.content.Context;
import android.inputmethodservice.InputMethodService;
import android.util.AttributeSet;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import com.akshaykadam.pixelboard.extension.advancedvoice.GboardAdvancedVoiceSettings;
import com.akshaykadam.pixelboard.extension.rambler.GboardRamblerSettings;
import com.akshaykadam.pixelboard.extension.rambler.GboardRambler1803OfficialSelectionRuntime;
import com.akshaykadam.pixelboard.extension.settings.GboardPatchesSettingsContract.Row;
import com.akshaykadam.pixelboard.extension.settings.GboardPatchesSettingsContract.RadioRow;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, manifest=Config.NONE)
public class VoiceAndroidTest {
    public static final class Screen extends Activity {
        List<Row> entries = new ArrayList<>();
        private void renderCurrentScreenSafely() { VoiceSettings.rows(this, entries); }
        RadioRow row(int i) { return (RadioRow)entries.get(i); }
        void verify(int selection) {
            assertEquals(3, entries.size());
            for (int i=0;i<3;i++) {
                assertTrue(row(i).isEnabled());
                assertEquals(i==selection, row(i).isChecked());
            }
        }
    }

    @Test @Config(qualifiers="ru-rRU") public void upgradeThenSwitchOnAdvancedScreen() {
        try (var screen=Robolectric.buildActivity(Screen.class).setup()) {
            Screen s=screen.get();
            assertTrue(GboardRamblerSettings.writeRamblerEnabled(s,true));
            assertTrue(GboardAdvancedVoiceSettings.writeEnabled(s,false));
            assertEquals("Способ диктовки", VoiceSettings.rows(s,s.entries));
            assertFalse(VoiceSettings.rambler(s));
            s.verify(0);
            assertEquals("TinyASR",s.row(0).getTitle());
            assertEquals("Rambler",s.row(1).getTitle());
            s.row(1).getSelectAction().run();
            s.verify(1);
            assertTrue(GboardAdvancedVoiceSettings.readEnabled(GboardAdvancedVoiceSettings.preferences(s)));
            assertEquals("rambler",GboardAdvancedVoiceSettings.readBackend(GboardAdvancedVoiceSettings.preferences(s)));
            assertTrue(GboardRamblerSettings.isRamblerEnabled(s));
            assertTrue(GboardRambler1803OfficialSelectionRuntime.shouldEnableAgenticDictation());
            assertEquals(VoiceChoice.RAMBLER, VoiceChoice.current(s.getApplicationContext()));
            s.row(2).getSelectAction().run();
            s.verify(2);
            assertFalse(GboardRamblerSettings.isRamblerEnabled(s));
            assertFalse(GboardRambler1803OfficialSelectionRuntime.shouldEnableAgenticDictation());
            s.row(0).getSelectAction().run();
            s.verify(0);
            assertTrue(VoiceChoice.tiny(s));
        }
    }

    @Test public void actualMicRouter() {
        var ctl=Robolectric.buildService(InputMethodService.class);
        InputMethodService ime=ctl.get();
        Context settings=ime.getApplicationContext();
        assertTrue(Dictation.key(ime,-10042,"resume"));
        for (boolean rambler : new boolean[]{true,false,true}) {
            assertTrue(VoiceSettings.toggle(settings,rambler));
            assertEquals(rambler, VoiceSettings.rambler(ime));
            assertFalse(Dictation.key(ime,-10042,null));
            assertFalse(Dictation.key(ime,-10042,"resume"));
            assertFalse(Dictation.key(ime,-10190,null));
            assertFalse(Dictation.key(ime,-10066,null));
            assertFalse(Dictation.key(ime,65,null));
        }
        assertTrue(VoiceChoice.TINY.select(settings));
        assertTrue(Dictation.key(ime,-10042,"resume"));
        assertTrue(Dictation.key(ime,-10042,null));
        assertTrue(Dictation.key(ime,-10190,null));
        assertFalse(Dictation.key(ime,65,null));
    }

    // Public surface of the obfuscated 18.8.3 radio group, verified in VoiceHooks.
    public interface Click { void a(); }
    public static class Group {
        int added;
        public Preference extra;
        public void an(Preference row) { added++; extra=row; row.G=this; }
        public Preference l(CharSequence key) { return extra!=null && key.equals(extra.key) ? extra : null; }
    }
    public static class Preference {
        public final Context j;
        public Group G;
        public int p=10;
        public boolean w=true;
        public android.graphics.drawable.Drawable icon;
        String key;
        CharSequence title, description;
        Preference(Context c) { j=c; }
        public void P(String k) { key=k; }
        public void V(CharSequence s) { title=s; }
        public void n(CharSequence s) { description=s; }
        public void Q(int order) { p=order; }
        public void N(android.graphics.drawable.Drawable value) { icon=value; }
    }
    public static final class Selector extends Preference {
        public Click c;
        public boolean selected;
        public Selector(Context context, AttributeSet attrs) { super(context); }
        public void k(boolean value) { selected=value; }
    }
    @Test public void stockScreenBindsOnceAndSharesSelection() {
        try (var screen=Robolectric.buildActivity(Screen.class).setup()) {
            Screen s=screen.get();
            Selector ram=new Selector(s,null), std=new Selector(s,null);
            Group parent=new Group();
            ram.G=std.G=parent;
            VoiceSettings.bind(ram,std);
            VoiceSettings.bind(ram,std);
            assertEquals(1,parent.added);
            Selector tiny=(Selector)parent.extra;
            assertEquals("TinyASR",tiny.title);
            assertFalse(tiny.w);
            assertNotNull(tiny.icon);
            assertTrue(tiny.selected);
            assertFalse(std.selected || ram.selected);
            VoiceSettings.stock(true,ram,std);
            assertFalse(tiny.selected);
            VoiceSettings.bind(ram,std);
            assertTrue(ram.selected);
            assertFalse(std.selected || tiny.selected);
            assertEquals("Dictation type", VoiceSettings.rows(s,s.entries));
            s.verify(1);
            VoiceSettings.stock(false,ram,std);
            VoiceSettings.bind(ram,std);
            assertTrue(std.selected);
            assertFalse(ram.selected || tiny.selected);
            assertFalse(GboardRambler1803OfficialSelectionRuntime.shouldEnableAgenticDictation());
            GboardRambler1803OfficialSelectionRuntime.enterVoiceSettingsScope();
            try {
                assertTrue(GboardRambler1803OfficialSelectionRuntime.shouldEnableAgenticDictation());
                assertFalse(VoiceSettings.rambler(s));
            } finally { GboardRambler1803OfficialSelectionRuntime.exitVoiceSettingsScope(); }
            assertFalse(GboardRambler1803OfficialSelectionRuntime.shouldEnableAgenticDictation());
            tiny.c.a();
            assertTrue(tiny.selected);
            assertFalse(std.selected || ram.selected);
            s.renderCurrentScreenSafely();
            s.verify(0);
            assertEquals(1,parent.added);
        }
    }
}
