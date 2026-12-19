package local.pixelboard.asr;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Rect;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

/** Place the bar in IME window coordinates, anchored to the actual voice row.
 * The input frame itself can occupy the full screen on this Gboard version.
 */
final class EchoHost implements ViewTreeObserver.OnGlobalLayoutListener {
    // Checked against the 18.8.3 ARM64 resource table during assembly.
    static final int HEADER=0x7f0b05df, KEYBOARD=0x7f0b05bb, BODY=0x7f0b05be, VOICE=0x7f0b0503;
    static final int OPEN_MS=195, CLOSE_MS=110, FOLD_MS=215, EXPAND_MS=220;
    private final FrameLayout root;
    private final View input, header, keyboard, body, tray;
    private final int originalHeaderAccess, originalInputAccess;
    private final int row, margin, gap;
    private final int[] point = new int[2];
    private final Rect bounds = new Rect(), window = new Rect(), main = new Rect();
    private final Rect anchor = new Rect(), button = new Rect(), keys = new Rect();
    final EchoBar bar;
    private float oldAlpha, oldY, shift, progress, oldScaleX, oldBodyY, lift;
    private boolean folded, removed, inactive, adjusting;
    private ValueAnimator motion, iris;
    private final DecelerateInterpolator ease=new DecelerateInterpolator();

    static EchoHost attach(InputMethodService service,EchoSignal signal,String decoder,Runnable stop) {
        View decor=service.getWindow().getWindow().getDecorView();
        View host=decor.findViewById(android.R.id.content);
        if (!(host instanceof FrameLayout)) throw new IllegalStateException("IME content unavailable");
        return new EchoHost((FrameLayout)host,signal,decoder,stop);
    }

    EchoHost(FrameLayout root,EchoSignal signal,String decoder,Runnable stop) {
        this.root=root;
        header=root.findViewById(HEADER);
        keyboard=root.findViewById(KEYBOARD);
        body=root.findViewById(BODY);
        View v=header!=null?header:keyboard!=null?keyboard:body;
        if (v==null) throw new IllegalStateException("No IME keyboard anchor");
        while (v.getParent() instanceof View && v.getParent()!=root &&
                !v.getClass().getName().equals("com.google.android.libraries.inputmethod.inputview.InputView"))
            v=(View)v.getParent();
        input=v;
        // Only compress the dedicated key tray, never the input window or the OS controls.
        tray=body!=null && body!=input && body!=keyboard && body.findViewById(HEADER)==null?body:null;
        originalInputAccess=input.getImportantForAccessibility();
        originalHeaderAccess=header==null?0:header.getImportantForAccessibility();
        float density=root.getResources().getDisplayMetrics().density;
        row=Math.round(48*density);
        margin=Math.round(9*density);
        gap=Math.round(7*density);
        bar=new EchoBar(root.getContext(),signal,
                EchoPalette.read(input,header,keyboard,body),EchoLabels.forDecoder(decoder),this::toggle,stop);
        // A sibling of the input tree survives folding without moving system IME controls.
        bar.setOutlineProvider(null);
        bar.setTranslationZ(12*density);
        if (!place()) throw new IllegalStateException("IME row unavailable");
        try {
            if(header!=null)header.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            root.addView(bar);
            root.getViewTreeObserver().addOnGlobalLayoutListener(this);
            place();
            if(ValueAnimator.areAnimatorsEnabled()) {
                bar.reveal(0);
                reveal(true);
            }
            bar.postDelayed(refresh,350);
        } catch (RuntimeException failure) {
            remove();
            throw failure;
        }
    }

    // Theme changes can be applied to an existing drawable without a new layout.
    // Only sample while dictating, on the UI thread, outside the drawing loop.
    private final Runnable refresh=this::refreshColors;
    private void refreshColors() {
        if(inactive || !attached())return;
        bar.theme(EchoPalette.read(input,header,keyboard,body));
        bar.postDelayed(refresh,700);
    }

    private void cancelIris() {
        if(iris==null)return;
        iris.removeAllListeners();
        iris.removeAllUpdateListeners();
        iris.cancel();
        iris=null;
    }

    private void reveal(boolean opening) {
        cancelIris();
        float target=opening?1:0;
        float distance=Math.abs(target-bar.opening());
        if(distance==0 || !ValueAnimator.areAnimatorsEnabled()) {
            bar.reveal(target);
            if(!opening)remove();
            return;
        }
        iris=ValueAnimator.ofFloat(bar.opening(),target);
        iris.setDuration(Math.max(32,Math.round(distance*(opening?OPEN_MS:CLOSE_MS))));
        iris.setInterpolator(ease);
        iris.addUpdateListener(v->bar.reveal((Float)v.getAnimatedValue()));
        iris.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator a) {
                iris=null;
                if(!opening)remove();
            }
        });
        iris.start();
    }

    private boolean rect(View view,Rect out) {
        out.setEmpty();
        if(view==null || !view.isShown() || view.getWidth()<=0 || view.getHeight()<=0) return false;
        view.getLocationInWindow(point);
        // The native row moves with the key grid while folding. Compute all
        // positions from the untransformed grid, even if Gboard relayouts it.
        if(view!=root)point[1]-=Math.round(shift+(view==tray?lift:0));
        out.set(point[0],point[1],point[0]+view.getWidth(),point[1]+view.getHeight());
        return true;
    }
    private int bottom() {
        WindowInsets insets=root.getRootWindowInsets();
        int nav=0;
        if(insets!=null)nav=Build.VERSION.SDK_INT>=30
                ? insets.getInsets(WindowInsets.Type.navigationBars()).bottom : insets.getSystemWindowInsetBottom();
        // Gesture insets can be smaller than the IME switcher and down arrow.
        // Keep a full button row above the window edge in either navigation mode.
        return safeBottom(window.bottom,root.getRootView().getHeight(),nav,row,gap);
    }

    static int safeBottom(int contentBottom,int rootHeight,int nav,int row,int gap) {
        return Math.min(contentBottom,rootHeight-Math.max(row,nav))-gap;
    }

    private boolean place() {
        if (inactive || !rect(root,window)) return false;
        boolean hasHeader=rect(header,anchor) && anchor.width()>=row*3 && anchor.height()>=row/2;
        boolean hasBox=rect(keyboard,main) && main.width()>=row*3;
        boolean hasBody=rect(body,keys) && keys.width()>=row*3;
        int y;
        if (hasHeader) {
            // Some themes put a separate favourites row above the microphone.
            int height=Math.max(row*5/6,Math.min(row,anchor.height()));
            y=anchor.bottom-height;
            boolean voice=rect(header.findViewById(VOICE),button) && anchor.contains(button.centerX(),button.centerY());
            if (anchor.height()>row*5/4 && voice)
                y=Math.max(anchor.top,Math.min(y,button.centerY()-height/2));
            y=Math.max(window.top, y);
            bounds.set(anchor.left,y,anchor.right,y+height);
            if(voice && bounds.contains(button.centerX(),button.centerY()))
                bar.anchor((button.exactCenterX()-bounds.left)/bounds.width(),(button.exactCenterY()-y)/height);
        } else if (hasBody || hasBox) {
            y=hasBody?keys.top-row:main.top;
            Rect r=hasBox?main:keys;
            y=Math.max(window.top,Math.max(hasBox?main.top:window.top,y));
            bounds.set(r.left,y,r.right,y+row);
        } else return false;
        if (progress>0) {
            int safe=bottom();
            if(safe-row<window.top)return false;
            int dy=Math.round(progress*(safe-row-bounds.top));
            int targetHeight=bounds.height()+Math.round(progress*(row-bounds.height()));
            int pinch=Math.round(row*(20f/48f)*(float)Math.sin(Math.PI*progress));
            int space=Math.max(0,(bounds.width()-3*row)/2);
            pinch=Math.min(pinch,space);
            bounds.left+=Math.round((window.left+margin-bounds.left)*progress)+pinch;
            bounds.right+=Math.round((window.right-margin-bounds.right)*progress)-pinch;
            bounds.top+=dy;
            bounds.bottom=bounds.top+targetHeight;
            if(shift!=dy) { shift=dy; input.setTranslationY(oldY+shift); }
        }
        if (!bounds.intersect(window) || bounds.width()<2*row || bounds.height()<row/2) return false;
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)bar.getLayoutParams();
        if(lp==null || lp.width!=bounds.width() || lp.height!=bounds.height())
            bar.setLayoutParams(new FrameLayout.LayoutParams(bounds.width(),bounds.height(),Gravity.TOP|Gravity.LEFT));
        bar.setX(bounds.left-window.left);
        bar.setY(bounds.top-window.top);
        return true;
    }

    @Override public void onGlobalLayout() {
        if(!inactive && input.isAttachedToWindow())place();
    }

    private void toggle() {
        if(inactive || bottom()-row<window.top)return;
        cancelMotion();
        if(!adjusting) {
            oldAlpha=input.getAlpha();
            oldY=input.getTranslationY();
            if(tray!=null){oldScaleX=tray.getScaleX();oldBodyY=tray.getTranslationY();}
            adjusting=true;
            input.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        folded=!folded;
        bar.setFolded(folded);
        float target=folded?1f:0f;
        if(!ValueAnimator.areAnimatorsEnabled() || progress==target) {
            move(target);
            return;
        }
        motion=ValueAnimator.ofFloat(progress,target);
        motion.setDuration(Math.max(50,Math.round((folded?FOLD_MS:EXPAND_MS)*Math.abs(target-progress))));
        motion.setInterpolator(v->EchoBar.smooth(0,1,v));
        motion.addUpdateListener(v->move((Float)v.getAnimatedValue()));
        motion.start();
    }

    private void cancelMotion() {
        if (motion!=null) {
            motion.removeAllUpdateListeners();
            motion.cancel();
            motion=null;
        }
    }

    private void move(float fraction) {
        progress=fraction;
        if (!folded && progress==0) restoreInput();
        else {
            input.setAlpha(oldAlpha*(1-EchoBar.smooth(.02f,.85f,progress)));
            if(tray!=null) {
                lift=margin*(float)Math.sin(Math.PI*progress);
                tray.setTranslationY(oldBodyY+lift);
                tray.setScaleX(oldScaleX*(1-.31f*progress));
            }
        }
        if (!place()) {
            cancelMotion();
            restoreInput();
            bar.setFolded(false);
            place();
        }
        bar.progress(progress);
        root.requestLayout();
    }

    private void restoreInput() {
        if(!adjusting)return;
        adjusting=false;
        folded=false;
        progress=0;
        shift=0;
        lift=0;
        if(tray!=null){tray.setScaleX(oldScaleX);tray.setTranslationY(oldBodyY);}
        input.setAlpha(oldAlpha);
        input.setTranslationY(oldY);
        input.setImportantForAccessibility(originalInputAccess);
        if(header==input)header.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    // Called after the real keyboard computed its original region, never outside dictation.
    void insets(InputMethodService.Insets out) {
        if (inactive || bounds.isEmpty())return;
        if(folded || progress>0) {
            out.visibleTopInsets=bounds.top;
            out.contentTopInsets=bounds.top;
            out.touchableInsets=InputMethodService.Insets.TOUCHABLE_INSETS_REGION;
            out.touchableRegion.set(bounds);
        } else {
            if(out.touchableInsets==InputMethodService.Insets.TOUCHABLE_INSETS_REGION)
                out.touchableRegion.union(bounds);
            out.visibleTopInsets=Math.min(out.visibleTopInsets,bounds.top);
            out.contentTopInsets=Math.min(out.contentTopInsets,bounds.top);
        }
    }
    boolean attached() {
        return !removed && input.isAttachedToWindow() && bar.isAttachedToWindow() && bar.isShown();
    }
    private void deactivate() {
        if(inactive)return;
        inactive=true;
        bar.removeCallbacks(refresh);
        cancelMotion();
        if(root.getViewTreeObserver().isAlive())root.getViewTreeObserver().removeOnGlobalLayoutListener(this);
        restoreInput();
        if(header!=null)header.setImportantForAccessibility(originalHeaderAccess);
        root.requestLayout();
    }

    // The disappearing artwork is passive. Keys and editor insets are restored
    // on the tap itself, even if the native final pass has not started yet.
    void dismiss() {
        if(inactive)return;
        deactivate();
        bar.done();
        reveal(false);
    }
    void remove() {
        if(removed)return;
        removed=true;
        deactivate();
        cancelIris();
        if(bar.getParent()==root)root.removeView(bar);
    }
}
