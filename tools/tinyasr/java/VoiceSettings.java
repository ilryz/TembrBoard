package local.pixelboard.asr;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.Log;

import com.akshaykadam.pixelboard.extension.settings.GboardPatchesSettingsContract.RadioRow;
import com.akshaykadam.pixelboard.extension.settings.GboardPatchesSettingsContract.Row;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

/** Bridges the two PixelBoard settings screens and the original 18.8.3 radio group. */
public final class VoiceSettings {
    private static final String KEY = "tembrboard_tinyasr_choice";
    private static final String TAG = "TembrBoard";

    private static final class WaveIcon extends Drawable {
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int size;
        private static final int[] HEIGHTS = {2,5,9,4,2};
        WaveIcon(Context c) {
            size = Math.round(24 * c.getResources().getDisplayMetrics().density);
            android.content.res.TypedArray theme = c.obtainStyledAttributes(new int[]{android.R.attr.textColorSecondary});
            try { stroke.setColor(theme.getColor(0, 0xff808080)); }
            finally { theme.recycle(); }
            stroke.setStrokeWidth(2);
            stroke.setStrokeCap(Paint.Cap.ROUND);
        }
        public int getIntrinsicWidth() { return size; }
        public int getIntrinsicHeight() { return size; }
        public void setAlpha(int a) { stroke.setAlpha(a); invalidateSelf(); }
        public void setColorFilter(ColorFilter filter) { stroke.setColorFilter(filter); invalidateSelf(); }
        public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        public void draw(Canvas canvas) {
            int save = canvas.save();
            canvas.translate(getBounds().left, getBounds().top);
            canvas.scale(getBounds().width()/24f, getBounds().height()/24f);
            for (int i=0; i<HEIGHTS.length; i++) {
                int x = 4 + 4*i;
                canvas.drawLine(x, 12-HEIGHTS[i], x, 12+HEIGHTS[i], stroke);
            }
            canvas.restoreToCount(save);
        }
    }

    public static String rows(Activity activity, List<Row> rows) {
        VoiceChoice selected = VoiceChoice.current(activity);
        List<Row> options = new ArrayList<>();
        for (VoiceChoice choice : VoiceChoice.values()) {
            options.add(new RadioRow(choice.title(activity), choice.summary(activity), true,
                    selected == choice, () -> {
                if (!choice.select(activity)) return;
                try {
                    Method refresh = activity.getClass().getDeclaredMethod("renderCurrentScreenSafely");
                    refresh.setAccessible(true);
                    refresh.invoke(activity);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    activity.recreate();
                }
            }));
        }
        rows.clear();
        rows.addAll(options);
        return VoiceChoice.ru(activity) ? "Способ диктовки" : "Dictation type";
    }

    // The secondary AI and voice panel still offers its original Rambler switch.
    public static boolean rambler(Context context) {
        return VoiceChoice.current(context) == VoiceChoice.RAMBLER;
    }

    public static boolean toggle(Context context, boolean enabled) {
        return (enabled ? VoiceChoice.RAMBLER : VoiceChoice.STANDARD).select(context);
    }

    /** Invoked on an explicit stock selection only. Opening settings must never change routing. */
    public static void stock(boolean rambler, Object nativeRow, Object standardRow) {
        try {
            Context c = (Context) nativeRow.getClass().getField("j").get(nativeRow);
            if ((rambler ? VoiceChoice.RAMBLER : VoiceChoice.STANDARD).select(c)) {
                Object local = find(nativeRow);
                if (local != null) checked(local, false);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w(TAG, "Cannot sync voice preference", e);
        }
    }

    private static Object find(Object row) throws ReflectiveOperationException {
        Field parent = row.getClass().getField("G");
        Object group = parent.get(row);
        if (group == null) return null;
        return parent.getType().getMethod("l", CharSequence.class).invoke(group, KEY);
    }

    private static void checked(Object row, boolean value) throws ReflectiveOperationException {
        row.getClass().getMethod("k", boolean.class).invoke(row, value);
    }

    private static void refresh(Context c, Object local, Object nativeRow, Object standardRow)
            throws ReflectiveOperationException {
        VoiceChoice selected = VoiceChoice.current(c);
        checked(local, selected == VoiceChoice.TINY);
        checked(nativeRow, selected == VoiceChoice.RAMBLER);
        checked(standardRow, selected == VoiceChoice.STANDARD);
    }

    /** Add one preference of exactly the same class as the two host rows, once per group. */
    public static void bind(Object nativeRow, Object standardRow) {
        try {
            Class<?> type = nativeRow.getClass();
            Context c = (Context) type.getField("j").get(nativeRow);
            Field parent = type.getField("G");
            Object group = parent.get(nativeRow);
            if (group == null || group != parent.get(standardRow)) return;
            Object existing = find(nativeRow);
            Object local = existing != null ? existing
                    : type.getConstructor(Context.class, AttributeSet.class).newInstance(c, null);
            if (existing == null) {
                // Like the two native options, the row itself must not persist another boolean.
                type.getField("w").setBoolean(local, false);
                type.getMethod("P", String.class).invoke(local, KEY);
                type.getMethod("N", Drawable.class).invoke(local, new WaveIcon(c));
                type.getMethod("V", CharSequence.class).invoke(local, VoiceChoice.TINY.title(c));
                type.getMethod("n", CharSequence.class).invoke(local, VoiceChoice.TINY.summary(c));
                int order = type.getField("p").getInt(nativeRow);
                type.getMethod("Q", int.class).invoke(local, order > Integer.MIN_VALUE ? order - 1 : order);
            }
            Field listener = type.getField("c");
            Class<?> callback = listener.getType();
            listener.set(local, Proxy.newProxyInstance(callback.getClassLoader(), new Class<?>[]{callback},
                    (proxy, method, args) -> {
                switch (method.getName()) {
                    case "equals": return proxy == args[0];
                    case "hashCode": return System.identityHashCode(proxy);
                    case "toString": return KEY;
                    case "a":
                        if (VoiceChoice.TINY.select(c)) {
                            try { refresh(c, local, nativeRow, standardRow); }
                            catch (ReflectiveOperationException | RuntimeException e) {
                                Log.w(TAG, "Cannot update radio group", e);
                            }
                        }
                        return null;
                    default: return null;
                }
            }));
            if (existing == null)
                parent.getType().getMethod("an", parent.getDeclaringClass()).invoke(group, local);
            refresh(c, local, nativeRow, standardRow);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // Different layout or unavailable host controls. Advanced settings still works.
            Log.w(TAG, "Voice layout unavailable", e);
        }
    }
}
