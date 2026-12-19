package local.pixelboard.asr;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.inputmethodservice.InputMethodService;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.FileOutputStream;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** Test IME-sized Android views in a full-height window without an ADB connection. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,qualifiers="w412dp-h812dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class EchoAndroidTest {
    static void settle(int millis) { shadowOf(Looper.getMainLooper()).idleFor(millis,TimeUnit.MILLISECONDS); }
    static void tap(View root,View target) {
        int[] to=new int[2], from=new int[2];
        target.getLocationInWindow(to);
        root.getLocationInWindow(from);
        float x=to[0]-from[0]+target.getWidth()/2f,y=to[1]-from[1]+target.getHeight()/2f;
        long start=SystemClock.uptimeMillis();
        for(int action:new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,x,y,0);
            try { assertTrue(root.dispatchTouchEvent(event)); } finally { event.recycle(); }
            settle(18);
        }
    }
    static void snapshot(EchoBar bar,String name) throws Exception {
        Bitmap bm=Bitmap.createBitmap(bar.getWidth()*2,bar.getHeight()*2,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bm);
        canvas.scale(2,2);
        bar.draw(canvas);
        try (FileOutputStream stream=new FileOutputStream(name+".png")) {
            assertTrue(bm.compress(Bitmap.CompressFormat.PNG,100,stream));
        }
        assertNotEquals(bm.getPixel(7,bm.getHeight()/2),bm.getPixel(bm.getWidth()-18,bm.getHeight()/2));
        bm.recycle();
    }

    @Test public void toolbar() throws Exception { runCase("light",48); }
    @Test @Config(qualifiers="ru-rRU-w320dp-h720dp-night-mdpi")
    public void keyboardLanguageOverridesSystem() throws Exception {
        try(var ctl=Robolectric.buildActivity(Activity.class).setup()){
            Activity a=ctl.get();
            assertEquals("ru",a.getResources().getConfiguration().getLocales().get(0).getLanguage());
            FrameLayout root=a.findViewById(android.R.id.content), input=new FrameLayout(a);
            input.setBackgroundColor(0xff131a14);
            View header=new View(a);header.setId(EchoHost.HEADER);
            input.addView(header,new FrameLayout.LayoutParams(-1,48,Gravity.CENTER_VERTICAL));
            a.setContentView(input);settle(55);
            String[][] cases={
                {"ru-RU","Запуск","Слушаю","Диктовка","Уточняю"},
                {"en-GB","Starting","Listening","Dictating","Refining"},
                {"uk-UA","Запуск","Слухаю","Диктування","Уточнюю"},
                {"en-US","Starting","Listening","Dictating","Refining"},
                {"ar-EG","بدء التشغيل","أستمع","إملاء","تصحيح"},
                {"ru-RU","Запуск","Слушаю","Диктовка","Уточняю"}
            };
            for(String[] test:cases){
                java.util.Locale layout=java.util.Locale.forLanguageTag(test[0]);
                String decoder=ModelCatalog.match(layout).decoder;
                EchoSignal signal=new EchoSignal();
                EchoHost host=new EchoHost(root,signal,decoder,()->{});
                EchoBar bar=host.bar;
                TextView label=(TextView)bar.getChildAt(0);
                assertEquals(layout.getLanguage(),label.getTextLocale().getLanguage());
                assertEquals(test[1],label.getText().toString());
                bar.listening();settle(255);
                assertEquals(test[2],label.getText().toString());
                if(decoder.equals("en")){
                    assertEquals("Hide keyboard",bar.foldKey.getContentDescription().toString());
                    assertEquals("Stop dictation",bar.stopKey.getContentDescription().toString());
                    snapshot(bar,"english-listening");
                }
                short[] pcm={15000,-15000,15000,-15000};
                for(int j=0;j<4;j++){
                    signal.accept(pcm,pcm.length,SystemClock.uptimeMillis());
                    settle(65);
                }
                assertEquals(test[3],label.getText().toString());
                if(decoder.equals("en"))snapshot(bar,"english-dictating");
                bar.correction();settle(45);
                assertEquals(test[4],label.getText().toString());
                tap(root,bar.foldKey);settle(270);
                if(decoder.equals("en"))assertEquals("Show keyboard",bar.foldKey.getContentDescription().toString());
                // A correction has its own 540 ms lifetime, independent of the animation clock.
                // Trigger a new one with the keyboard already folded.
                bar.correction();settle(45);
                assertEquals(test[4],label.getText().toString());
                settle(720);
                assertEquals(test[2],label.getText().toString());
                assertEquals(0,label.getLayout().getEllipsisCount(0));
                host.dismiss();settle(160);
                assertFalse(host.attached());
            }
            System.out.println("PASS: Russian system, same field, RU/EN/UK/EN/AR/RU, four Echo states and controls");
        }
    }
    @Test @Config(qualifiers="w320dp-h720dp-night-mdpi")
    public void nightWithExtraRow() throws Exception { runCase("dark",87); }
    @Test public void reserveKeyboardControls() {
        // Pixel recording: 1080 x 2410, 2.625 density, 24dp gesture inset.
        // The switcher icon begins about 84px from the bottom.
        assertEquals(2266,EchoHost.safeBottom(2410,2410,63,126,18));
        assertEquals(2266,EchoHost.safeBottom(2347,2410,63,126,18));
        assertEquals(2222,EchoHost.safeBottom(2410,2410,170,126,18));
        assertEquals(2222,EchoHost.safeBottom(2240,2410,170,126,18));
    }

    @Test public void customPaletteOverridesSystem() {
        try (var ctl=Robolectric.buildActivity(Activity.class).setup()){
            Activity a=ctl.get();
            View keyboard=new View(a);
            keyboard.setBackgroundColor(0xff141320);
            EchoPalette shade=EchoPalette.read(keyboard,null,keyboard,null);
            assertEquals(0xff141320,shade.surface);
            assertTrue(android.graphics.Color.luminance(shade.label)>.55);
            assertTrue(EchoPalette.contrast(shade.surface,shade.action)>=3);
            keyboard.setBackgroundColor(0xff131a14);
            EchoPalette green=EchoPalette.read(keyboard,null,keyboard,null);
            assertNotEquals(shade.surface,green.surface);
            assertNotEquals(shade.action,green.action);
            assertNotEquals(shade.thread,green.thread);
            keyboard.setBackgroundColor(0xffedeee5);
            EchoPalette light=EchoPalette.read(keyboard,null,keyboard,null);
            assertEquals(0xffedeee5,light.surface);
            assertTrue(android.graphics.Color.luminance(light.label)<.18);
            assertTrue(EchoPalette.contrast(light.surface,light.action)>=3);
        }
    }

    @Test public void liveThemeSwitchAndNativePreview() throws Exception {
        try (var ctl=Robolectric.buildActivity(Activity.class).setup()){
            Activity a=ctl.get();
            FrameLayout root=a.findViewById(android.R.id.content), input=new FrameLayout(a);
            View background=new View(a);
            background.setTag(".keyboard-background");
            input.addView(background,new FrameLayout.LayoutParams(-1,264,Gravity.BOTTOM));
            FrameLayout header=new FrameLayout(a);header.setId(EchoHost.HEADER);
            FrameLayout.LayoutParams headerPos=new FrameLayout.LayoutParams(-1,48,Gravity.BOTTOM);
            headerPos.bottomMargin=216;
            input.addView(header,headerPos);
            TextView voice=new TextView(a), enter=new TextView(a);
            voice.setId(EchoHost.VOICE);enter.setId(0x7f0b0505);
            header.addView(voice,new FrameLayout.LayoutParams(48,48,Gravity.RIGHT));
            input.addView(enter,new FrameLayout.LayoutParams(48,48,Gravity.BOTTOM|Gravity.RIGHT));
            a.setContentView(input);settle(55);
            int[][] colors={
                {0xff131a14,0xff242e25,0xffe1ebdf,0xffb8d0b6,0xff203720},
                {0xfff2e9f1,0xfffffaff,0xff332331,0xff853c78,0xffffffff},
                {0xff131925,0xff27334a,0xffe0e9fb,0xffa5c9ff,0xff162d53},
                {0xfffff1dc,0xfffffbf4,0xff412c17,0xff925322,0xffffffff}
            };
            EchoHost host=null;
            EchoSignal signal=new EchoSignal();
            Bitmap sheet=null;
            for(int i=0;i<colors.length;i++){
                int[] rgb=colors[i];
                background.setBackgroundColor(rgb[0]);
                voice.setBackgroundColor(rgb[1]);voice.setTextColor(rgb[2]);
                enter.setBackgroundColor(rgb[3]);enter.setTextColor(rgb[4]);
                if(host==null)host=new EchoHost(root,signal,"ru",()->{});
                EchoBar bar=host.bar;
                bar.listening();
                settle(760);
                short[] pcm={14000,-14000,14000,-14000};
                for(int j=0;j<5;j++){
                    signal.accept(pcm,pcm.length,SystemClock.uptimeMillis());
                    settle(50);
                }
                assertEquals(rgb[2],((TextView)bar.getChildAt(0)).getCurrentTextColor());
                assertEquals(1f,bar.opening(),.001f);
                int w=bar.getWidth(),h=bar.getHeight();
                if(sheet==null)sheet=Bitmap.createBitmap(2*w,2*((h+10)*colors.length-10),Bitmap.Config.ARGB_8888);
                Canvas canvas=new Canvas(sheet);canvas.scale(2,2);
                int top=i*(h+10);
                canvas.translate(0,top);canvas.clipRect(0,0,w,h);
                bar.progress(1);bar.draw(canvas);
                assertEquals(rgb[0],sheet.getPixel(96,2*top+h));
                // Sample the keycap inside its rim but outside the keyboard glyph.
                assertEquals(rgb[1],sheet.getPixel(22,2*top+h));
                assertEquals(rgb[3],sheet.getPixel((w-34)*2,2*top+h));
                assertEquals(rgb[4],sheet.getPixel((w-24)*2,2*top+h));
            }
            try(FileOutputStream file=new FileOutputStream("echo-themes.png")){
                assertTrue(sheet.compress(Bitmap.CompressFormat.PNG,100,file));
            }
            sheet.recycle();host.remove();settle(750);
            System.out.println("PASS same active bar, four live theme changes, PixelBoard key colours");
        }
    }

    @Test public void contrastAndNeutralThemes() {
        try (var ctl=Robolectric.buildActivity(Activity.class).setup()){
            Activity a=ctl.get();FrameLayout input=new FrameLayout(a);
            TextView enter=new TextView(a),voice=new TextView(a);
            voice.setId(EchoHost.VOICE);enter.setId(0x7f0b0505);
            input.addView(voice);input.addView(enter);
            for(int i=0;i<=255;i+=3) {
                int bg=android.graphics.Color.rgb(i,i,i);
                input.setBackgroundColor(bg);voice.setBackgroundColor(bg);
                voice.setTextColor(bg);enter.setTextColor(bg);enter.setBackgroundColor(bg);
                EchoPalette p=EchoPalette.read(input,null,null,null);
                assertTrue(EchoPalette.contrast(p.surface,p.label)>=4.5f);
                assertTrue(EchoPalette.contrast(p.action,p.symbol)>=4.5f);
                assertTrue(EchoPalette.contrast(p.surface,p.action)>=3f);
                assertTrue(EchoPalette.contrast(p.key,p.icon)>=4.5f);
                assertEquals(android.graphics.Color.red(p.thread),android.graphics.Color.blue(p.thread));
            }
        }
    }

    @Test public void circularClipAndImmediateReversal() {
        try (var ctl=Robolectric.buildActivity(Activity.class).setup()){
            Activity a=ctl.get();
            FrameLayout root=a.findViewById(android.R.id.content), input=new FrameLayout(a);
            FrameLayout header=new FrameLayout(a);
            header.setId(EchoHost.HEADER);
            View mic=new View(a);mic.setId(EchoHost.VOICE);
            FrameLayout.LayoutParams pos=new FrameLayout.LayoutParams(40,40,Gravity.LEFT|Gravity.CENTER_VERTICAL);
            pos.leftMargin=73;
            header.addView(mic,pos);
            input.addView(header,new FrameLayout.LayoutParams(-1,48,Gravity.CENTER_VERTICAL));
            a.setContentView(input);settle(50);
            EchoHost host=new EchoHost(root,new EchoSignal(),"ru",()->{});
            EchoBar bar=host.bar;settle(255);
            bar.reveal(.12f);
            Bitmap bmp=Bitmap.createBitmap(bar.getWidth(),bar.getHeight(),Bitmap.Config.ARGB_8888);
            bar.draw(new Canvas(bmp));
            assertEquals(0,bmp.getPixel(8,24));
            assertNotEquals(0,bmp.getPixel(93,24));
            assertEquals(0,bmp.getPixel(bar.getWidth()-24,24));
            host.dismiss();
            assertFalse(bar.isClickable());
            assertFalse(bar.stopKey.isClickable());
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO,header.getImportantForAccessibility());
            EchoHost next=new EchoHost(root,new EchoSignal(),"ru",()->{});
            settle(265);
            assertFalse(host.attached());assertTrue(next.attached());
            assertEquals(1f,next.bar.opening(),.001f);
            next.remove();bmp.recycle();
        }
    }

    void runCase(String name,int headerHeight) throws Exception {
        try (var ctl=Robolectric.buildActivity(Activity.class).setup()){
            Activity a=ctl.get();
            FrameLayout root=a.findViewById(android.R.id.content);
            FrameLayout input=new FrameLayout(a);
            FrameLayout box=new FrameLayout(a);
            box.setBackgroundColor(name.equals("dark")?0xff131a14:0xffe9efe5);
            FrameLayout header=new FrameLayout(a);
            box.setId(EchoHost.KEYBOARD);
            header.setId(EchoHost.HEADER);
            View keys=new View(a); keys.setId(EchoHost.BODY);
            keys.setScaleX(.94f);keys.setTranslationY(2);
            box.addView(header,new FrameLayout.LayoutParams(-1,headerHeight,Gravity.TOP));
            box.addView(keys,new FrameLayout.LayoutParams(-1,214,Gravity.BOTTOM));
            input.addView(box,new FrameLayout.LayoutParams(-1,headerHeight+214,Gravity.BOTTOM));
            a.setContentView(input); settle(60);
            final int[] stopped={0};
            EchoSignal signal=new EchoSignal();
            EchoHost host=new EchoHost(root,signal,"ru",()->stopped[0]++);
            EchoBar bar=host.bar;
            bar.listening(); settle(220);
            assertTrue(host.attached());assertEquals(48,bar.getHeight());
            assertEquals(root.getWidth(),bar.getWidth());
            int[] p=new int[2],q=new int[2];
            bar.getLocationInWindow(p);keys.getLocationInWindow(q);
            assertEquals(q[1]-2,p[1]+bar.getHeight());
            assertTrue(p[1]>200);
            TextView label=(TextView)bar.getChildAt(0);
            assertEquals("Слушаю",label.getText().toString());
            short[] samples={12000,-12000,16500,-16500};
            for(int i=0;i<5;i++){
                signal.accept(samples,samples.length,SystemClock.uptimeMillis());
                settle(80);
            }
            assertEquals("Диктовка",label.getText().toString());
            snapshot(bar,name+"-echo");
            bar.correction();settle(64);
            assertEquals("Уточняю",label.getText().toString());
            tap(root,bar.foldKey);settle(260);
            assertEquals(0f,input.getAlpha(),0f);
            assertEquals(.94f*.69f,keys.getScaleX(),.002f);
            assertTrue(host.attached());
            InputMethodService.Insets out = new InputMethodService.Insets();
            out.touchableRegion.set(0,0,root.getWidth(),root.getHeight());
            host.insets(out);
            assertEquals(InputMethodService.Insets.TOUCHABLE_INSETS_REGION,out.touchableInsets);
            bar.getLocationInWindow(q);
            assertTrue(q[1]>p[1]+100);
            assertTrue(q[1]+48<=root.getRootView().getHeight()-55);
            assertEquals(new Rect(q[0],q[1],q[0]+bar.getWidth(),q[1]+48),out.touchableRegion.getBounds());
            assertFalse(out.touchableRegion.contains(p[0]+50,p[1]+12));
            assertEquals(q[1],out.visibleTopInsets);assertEquals(q[1],out.contentTopInsets);
            snapshot(bar,name+"-folded");
            tap(root,bar.foldKey); settle(265);assertEquals(1f,input.getAlpha(),0f);
            assertEquals(0f,input.getTranslationY(),.1f);
            bar.getLocationInWindow(q);assertArrayEquals(p,q);
            settle(720);assertEquals("Слушаю",label.getText().toString());
            tap(root,bar.foldKey);settle(40);
            tap(root,bar.foldKey);settle(225);
            assertEquals(1f,input.getAlpha(),0f);
            assertEquals(0f,input.getTranslationY(),.1f);
            tap(root,bar.foldKey);settle(265);
            tap(root,bar.stopKey); assertEquals(1,stopped[0]);
            host.dismiss();
            assertFalse(bar.stopKey.isClickable());
            assertEquals(.94f,keys.getScaleX(),.001f);
            assertEquals(2f,keys.getTranslationY(),.001f);
            assertEquals(1f,input.getAlpha(),0f);
            assertEquals(0f,input.getTranslationY(),.1f);
            out.visibleTopInsets=11;
            host.insets(out);assertEquals(11,out.visibleTopInsets);
            settle(165);assertFalse(host.attached());
            host.remove();host.remove();settle(80);
            assertFalse(host.attached());assertEquals(1f,input.getAlpha(),0f);
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO,header.getImportantForAccessibility());
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO,input.getImportantForAccessibility());
            System.out.println("PASS "+name+" toolbar, speech, correction, insets, restore and stop");
        }
    }
}
