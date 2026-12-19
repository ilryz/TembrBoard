package local.pixelboard.asr;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import com.akshaykadam.pixelboard.extension.keyboard.KeyboardThemeColors;

/** Read the active IME's background and control paints, never text or screen pixels. */
final class EchoPalette {
    private static final int BACKGROUND=0x7f0b05bc, ENTER=0x7f0b0505, SPACE=0x7f0b05ab, MENU=0x7f0b04f8;
    final int surface, label, key, action, symbol, icon, thread, crest, tail, bloom;

    static int blend(int a,int b,float t) {
        return Color.rgb(Math.round(Color.red(a)*(1-t)+Color.red(b)*t),
                Math.round(Color.green(a)*(1-t)+Color.green(b)*t),
                Math.round(Color.blue(a)*(1-t)+Color.blue(b)*t));
    }

    private static int solid(View v) {
        if (v==null) return 0;
        ColorStateList tint=v.getBackgroundTintList();
        Drawable drawable=v.getBackground();
        if (tint!=null && drawable!=null) return tint.getDefaultColor();
        if (drawable instanceof ColorDrawable) return ((ColorDrawable)drawable).getColor();
        if (drawable instanceof GradientDrawable) {
            ColorStateList fill=((GradientDrawable)drawable).getColor();
            if (fill!=null) return fill.getDefaultColor();
        }
        return v.getSolidColor();
    }

    static float contrast(int a,int b) {
        float x=Color.luminance(a), y=Color.luminance(b);
        return (Math.max(x,y)+.05f)/(Math.min(x,y)+.05f);
    }

    // Keep an exact theme colour when it meets the target. Otherwise move only
    // as far as needed towards a readable neutral in the same light/dark mode.
    private static int legible(int base,int preferred,float minimum) {
        int ink=Color.luminance(base)<.179f?Color.WHITE:Color.BLACK;
        if(preferred==0)preferred=blend(base,ink,.88f);
        if(contrast(base,preferred)>=minimum)return preferred;
        if(contrast(base,ink)<minimum)ink=ink==Color.BLACK?Color.WHITE:Color.BLACK;
        int lo=0,hi=255;
        while(hi-lo>1) {
            int mid=(lo+hi)/2;
            if(contrast(base,blend(preferred,ink,mid/255f))>=minimum)hi=mid;
            else lo=mid;
        }
        return blend(preferred,ink,hi/255f);
    }

    private static int fill(View view,int bg) {
        if(view==null||view.getVisibility()!=View.VISIBLE)return 0;
        int color=solid(view);
        if(Color.alpha(color)==255)return color;
        return KeyboardThemeColors.extractKeyFillColor(view,bg);
    }

    private static int first(int... values) {
        for(int c:values)if(Color.alpha(c)==255)return c;
        return 0;
    }

    static EchoPalette read(View input, View header, View keyboard, View body) {
        Context ctx=input.getContext();
        int base=0, accent=0, enterInk=0, cap=0, primaryInk=0, soft=0;
        try {
            View bg=input.findViewWithTag(".keyboard-background");
            if(bg==null)bg=input.findViewById(BACKGROUND);
            int board=bg==null?0:KeyboardThemeColors.extractKeyboardBackgroundColor(bg);
            base=first(solid(header),board,solid(keyboard),solid(body),solid(input));
            View enter=input.findViewById(ENTER), mic=input.findViewById(EchoHost.VOICE);
            View space=input.findViewById(SPACE), menu=input.findViewById(MENU);
            accent=fill(enter,base);
            enterInk=KeyboardThemeColors.extractForegroundColor(enter);
            cap=first(fill(mic,base),fill(menu,base),fill(space,base));
            primaryInk=first(KeyboardThemeColors.extractForegroundColor(mic),
                    KeyboardThemeColors.extractForegroundColor(menu),
                    KeyboardThemeColors.extractForegroundColor(space));
            soft=fill(space,base);
        } catch (RuntimeException | LinkageError ignored) {
            // A custom drawable or a view being detached must never block dictation.
        }
        return new EchoPalette(ctx,base,accent,enterInk,cap,primaryInk,soft);
    }

    private static int shade(float hue,float saturation,float value) {
        return Color.HSVToColor(new float[]{(hue+360)%360,Math.min(1,saturation),Math.min(1,value)});
    }

    private EchoPalette(Context ctx,int base,int accent,int enterInk,int cap,int primaryInk,int soft) {
        boolean night=(ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        boolean dark=base==0?night:Color.luminance(base)<.18f;
        int neutral=dark?0xff191b1d:0xffeef0f2;
        if(base==0 && Build.VERSION.SDK_INT>=31) {
            try {
                int bg=ctx.getColor(dark?android.R.color.system_neutral1_900:android.R.color.system_neutral2_50);
                if(Color.alpha(bg)==255)neutral=bg;
                if(accent==0)accent=ctx.getColor(dark?android.R.color.system_accent1_100:android.R.color.system_accent1_700);
            } catch(Resources.NotFoundException ignored) {}
        }
        surface=base!=0?base:neutral;
        label=legible(surface,primaryInk,4.5f);
        // Even a nearly white cap on a light theme is a deliberate style choice.
        // Maintain contrast on the icon without recolouring the supplied fill.
        key=cap!=0?cap:blend(surface,label,.11f);
        icon=legible(key,label,4.5f);
        // Prefer Enter, then keyboard-specific controls, including borderless themes.
        int seed=first(accent,cap,soft,surface);
        float[] hsv=new float[3];
        Color.colorToHSV(seed,hsv);
        if(hsv[1]<.04f) {
            for(int c:new int[]{enterInk,cap,primaryInk,surface}) {
                if(c==0)continue;
                Color.colorToHSV(c,hsv);
                if(hsv[1]>=.04f)break;
            }
        }
        float h=hsv[0], sat=hsv[1]<.04f?0:Math.min(.78f,Math.max(.26f,hsv[1]*1.18f));
        int derived=shade(h,sat*(dark?.61f:1),dark?.9f:.46f);
        int fill=accent!=0&&contrast(accent,surface)>=3?accent:derived;
        action=legible(surface,fill,3);
        symbol=legible(action,enterInk!=0&&contrast(action,enterInk)>=4.5f?enterInk:surface,4.5f);
        // Analogous highlights follow the keyboard hue. Pure greys stay neutral.
        thread=legible(surface,shade(h,sat,dark?.87f:.58f),2.6f);
        tail=legible(surface,shade(h+23,sat*1.14f,dark?.76f:.54f),2.1f);
        crest=legible(surface,shade(h-21,sat*.72f,dark?1:.66f),2.6f);
        bloom=shade(h-8,sat*1.13f,dark?.93f:.74f);
    }

    boolean matches(EchoPalette other) {
        return surface==other.surface && action==other.action && symbol==other.symbol &&
                key==other.key && icon==other.icon && label==other.label && thread==other.thread &&
                tail==other.tail && crest==other.crest && bloom==other.bloom;
    }
}
