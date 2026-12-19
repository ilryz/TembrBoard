package local.pixelboard.asr;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

/** A single local IME row. All positions inside the artwork are in dp. */
final class EchoBar extends FrameLayout {
    private static final int BOOT=0, LIVE=1, DONE=2;
    private static final float TAU = (float)(Math.PI * 2);
    private static final int STEPS = 80;
    private static final float[] X = new float[STEPS], Y = new float[STEPS];
    static {
        for (int i=0;i<STEPS;i++) {
            X[i]=(float)Math.cos(TAU*i/STEPS);
            Y[i]=(float)Math.sin(TAU*i/STEPS);
        }
    }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Path path = new Path(), clip = new Path();
    private EchoPalette tone;
    private LinearGradient threads, edge;
    private RadialGradient near, middle, far;
    private final Path iris=new Path();
    private float opening=1, origin=-1, centerY=.5f;
    private final float d;
    private final EchoSignal signal;
    private final TextView label;
    private final EchoLabels labels;
    final View foldKey, stopKey;
    private final boolean animate;
    private float foldProgress;
    private long born, corrected=-1000;
    private int state = BOOT;
    private float level;

    EchoBar(Context context, EchoSignal signal, EchoPalette tone, EchoLabels labels, Runnable fold, Runnable stop) {
        super(context);
        this.signal=signal;
        this.labels=labels;
        d=getResources().getDisplayMetrics().density;
        animate=ValueAnimator.areAnimatorsEnabled();
        setWillNotDraw(false);
        setClickable(true); // Never forward a tap on the bar to a hidden Gboard action.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        label = new TextView(context);
        theme(tone);
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                Math.min(19*d,15*getResources().getDisplayMetrics().scaledDensity));
        label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        label.setIncludeFontPadding(false);
        label.setTextLocale(labels.locale);
        label.setTextDirection(TEXT_DIRECTION_FIRST_STRONG);
        label.setText(labels.start);
        LayoutParams text = new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT);
        text.leftMargin=Math.round(52*d);
        text.rightMargin=Math.round(52*d);
        addView(label,text);
        foldKey = button(labels.hide,Gravity.LEFT,fold);
        stopKey = button(labels.stop,Gravity.RIGHT,stop);
        setFolded(false);
    }

    private View button(String title,int side,Runnable callback) {
        View key=new View(getContext()){
            @Override public CharSequence getAccessibilityClassName() { return "android.widget.Button"; }
            @Override protected void drawableStateChanged() { super.drawableStateChanged(); EchoBar.this.invalidate(); }
        };
        key.setContentDescription(title);
        key.setFocusable(true);
        key.setOnClickListener(v->callback.run());
        addView(key,new LayoutParams(Math.round(48*d),LayoutParams.MATCH_PARENT,side|Gravity.CENTER_VERTICAL));
        return key;
    }

    void setFolded(boolean value) {
        foldKey.setContentDescription(value?labels.show:labels.hide);
        invalidate();
    }
    void theme(EchoPalette next) {
        if(tone!=null && tone.matches(next))return;
        tone=next;
        label.setTextColor(tone.label);
        threads=new LinearGradient(-150,-22,5,24,
                new int[]{tone.tail,tone.thread,tone.crest,tone.thread,tone.tail},
                new float[]{0,.32f,.60f,.80f,1}, Shader.TileMode.CLAMP);
        edge=new LinearGradient(-265,0,0,0,
                new int[]{tone.tail&0xffffff,0x70000000|(tone.tail&0xffffff),tone.thread,tone.crest,tone.crest&0xffffff},
                new float[]{0,.32f,.64f,.87f,1}, Shader.TileMode.CLAMP);
        near=halo(tone.thread);middle=halo(tone.bloom);far=halo(tone.tail);
        invalidate();
    }

    static float smooth(float a,float b,float value) {
        float u=Math.max(0,Math.min(1,(value-a)/(b-a)));
        return u*u*(3-2*u);
    }
    void anchor(float x,float y) { origin=x;centerY=y; }
    float opening() { return opening; }
    void reveal(float amount) {
        opening=amount;
        label.setAlpha(smooth(.67f,.98f,amount));
        label.setTranslationX((1-amount)*22*d);
        invalidate();
    }
    // Clip the status child and the artwork together. The underlying Gboard row
    // is left intact and becomes visible in reverse as the circle contracts.
    @Override public void draw(Canvas c) {
        if(opening>=1) { super.draw(c);return; }
        if(opening<=0)return;
        float w=getWidth(), h=getHeight();
        float x=origin>=0?w*origin:w-24*d;
        x+=(w-24*d-x)*foldProgress;
        float y=h*(centerY+(.5f-centerY)*foldProgress);
        float radius=(float)Math.hypot(Math.max(x,w-x),Math.max(y,h-y));
        iris.rewind();
        iris.addCircle(x,y,18*d+opening*(radius-18*d),Path.Direction.CW);
        c.save();c.clipPath(iris);super.draw(c);c.restore();
    }
    void progress(float value) { foldProgress=value; invalidate(); }
    void listening() { if (state==BOOT) { state=LIVE; update(); } }
    void correction() { if (state==LIVE) { corrected=SystemClock.uptimeMillis(); update(); } }
    void done() {
        state=DONE;removeCallbacks(frame);
        setClickable(false);
        stopKey.setOnClickListener(null);stopKey.setClickable(false);
        foldKey.setOnClickListener(null);foldKey.setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        invalidate();
    }

    private final Runnable frame=this::update;
    private void update() {
        removeCallbacks(frame);
        long now=SystemClock.uptimeMillis();
        level=signal.step(now);
        String s=state==BOOT?labels.start:
                now-corrected<540?labels.refining:signal.speaking(now)?labels.dictating:labels.listening;
        if (!TextUtils.equals(label.getText(),s)) label.setText(s);
        invalidate();
        if (isAttachedToWindow() && state!=DONE)
            postDelayed(frame,animate?(level>.11f || now-corrected<540 || now-born<300 ? 32:66):160);
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        born=SystemClock.uptimeMillis();
        update();
    }
    @Override protected void onDetachedFromWindow() {
        removeCallbacks(frame);
        super.onDetachedFromWindow();
    }
    private static RadialGradient halo(int rgb) {
        return new RadialGradient(0,0,1,rgb,rgb & 0x00ffffff,Shader.TileMode.CLAMP);
    }
    private void glow(Canvas c, Shader shader, float x,float y,float rx,float ry,int alpha) {
        c.save(); c.translate(x,y); c.scale(rx,ry);
        p.setShader(shader); p.setStyle(Paint.Style.FILL); p.setAlpha(alpha);
        c.drawCircle(0,0,1,p);
        c.restore();
    }
    private static float sin(float v) { return (float)Math.sin(v); }
    private void waves(Canvas c,float w,float h,long now) {
        float a=animate?level:.27f;
        float t=animate?(now-born)%600000*.001f:1f;
        float open=animate?Math.min(1,(now-born+14)/210f):1;
        float r=Math.min(1,Math.max(0,(w-149)/184))*(42+23*a)*open;
        if(r<1)return;
        c.save();c.translate(w-24,h/2);
        glow(c,near,-24,0,r*2.95f,h*.95f,36+(int)(36*a));
        glow(c,middle,-38,2,r*1.62f,h*.74f,44+(int)(55*a));
        glow(c,far,-1.6f*r,h/2,1.42f*r,h*.68f,30+(int)(38*a));
        p.setShader(edge); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.35f);p.setAlpha(155);
        path.rewind();
        for(int i=0;i<=40;i++) {
            float u=i/40f,x=-265*(1-u),y=h/2-.6f-(1.3f+1.3f*sin(10*u-t*2.5f))*a*4*u*(1-u);
            if(i==0) path.moveTo(x,y); else path.lineTo(x,y);
        }
        c.drawPath(path,p);
        p.setShader(threads);
        for(int k=0;k<21;k++) {
            float u=k/20f, phase=t*2.65f-u*5.25f;
            path.rewind();
            for(int i=0;i<STEPS;i++){
                float angle=TAU*i/STEPS;
                float f=1+.09f*sin(angle*3+phase)+.071f*sin(angle*4-phase*.9f+TAU/4)
                        +.042f*a*sin(angle*7+t*3+u*8);
                float x=(20+u*r*1.31f)*f*X[i]*(1+.16f*u)-u*r*.82f;
                float y=(18+u*r*.49f)*f*Y[i]-u*r*.06f;
                if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
            }
            path.close();
            p.setStyle(Paint.Style.FILL); p.setAlpha((int)(4+3*a)); c.drawPath(path,p);
            float crest=.5f+.5f*sin(u*17-4.1f*t+TAU/4);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.25f-.68f*u);
            p.setAlpha((int)(255*(.11f+.5f*crest*crest*crest*(1-.62f*u)+.24f*(1-u))));
            c.drawPath(path,p);
        }
        float progress=(now-corrected)/540f;
        if(animate && progress>=0 && progress<1){
            float x=-progress*31,rx=20+progress*97,ry=19+progress*29;
            p.setAlpha((int)(222*sin(progress*TAU/2))); p.setStrokeWidth(1.9f);
            c.drawOval(x-rx,-ry,x+rx,ry,p);
        }
        p.setShader(null);p.setAlpha(255);c.restore();
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        long now=SystemClock.uptimeMillis();
        float w=getWidth()/d,h=getHeight()/d,mid=h/2;
        c.save(); c.scale(d,d);
        if(foldProgress>0) {
            float radius=Math.min(mid,mid*foldProgress+18*sin(foldProgress*TAU/2));
            clip.rewind();clip.addRoundRect(0,0,w,h,radius,radius,Path.Direction.CW);c.clipPath(clip);
        }
        c.drawColor(tone.surface);
        waves(c,w,h,now);
        float appear=smooth(.8f,1,opening);
        p.setStyle(Paint.Style.FILL);p.setColor(tone.key);p.setAlpha(Math.round(255*appear));
        c.drawCircle(24,mid,foldKey.isPressed()?15:17,p);
        p.setColor(tone.icon); p.setStrokeWidth(1.8f);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(Paint.Style.STROKE);
        if (foldProgress>.47f) {
            c.save();c.rotate(-32*(1-foldProgress),24,mid);
            p.setAlpha(Math.round(255*appear*smooth(.47f,.88f,foldProgress)));
            c.drawRoundRect(15,mid-6,33,mid+6,2,2,p);p.setStrokeWidth(1.25f);
            for(int j=0;j<2;j++)for(int i=0;i<5;i++)c.drawPoint(18+i*3,mid-3+j*3,p);
            c.drawLine(21,mid+3,27,mid+3,p);
            c.restore();
        } else {
            p.setAlpha(Math.round(255*appear*(1-smooth(.02f,.44f,foldProgress))));
            for(int j=0;j<2;j++){
                float y=mid-5+j*5+foldProgress*7;
                path.rewind();path.moveTo(19,y);path.lineTo(24,y+4.5f);path.lineTo(29,y);c.drawPath(path,p);
            }
        }
        float shift=(1-opening)*(1-foldProgress);
        float start=origin>=0?w*origin:w-24;
        c.translate(w-24+(start-w+24)*shift,mid+(centerY*h-mid)*shift);
        float scale=1-.25f*sin(opening*TAU/2);
        c.scale(scale,scale);
        p.setStyle(Paint.Style.FILL);
        p.setColor(tone.thread);p.setAlpha((int)(53*opening));
        c.drawCircle(0,0,19+(animate?level*3:0),p);
        p.setColor(EchoPalette.blend(tone.key,tone.action,opening));
        c.drawCircle(0,0,stopKey.isPressed()?15.5f:17.5f,p);
        if(opening<.47f) {
            c.rotate(-90*opening);
            p.setColor(tone.icon);p.setAlpha(Math.round(255*(1-smooth(.05f,.47f,opening))));
            c.drawRoundRect(-2.6f,-9,2.6f,2,2.6f,2.6f,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.9f);
            c.drawArc(-6,-9,6,5,0,180,false,p);c.drawLine(0,5,0,8,p);
        } else {
            c.rotate(135*(1-opening));c.scale(opening,opening);
            p.setColor(tone.symbol);p.setAlpha(Math.round(255*smooth(.45f,.87f,opening)));
            c.drawRoundRect(-6,-6,6,6,1.9f,1.9f,p);
        }
        c.restore();
    }
}
