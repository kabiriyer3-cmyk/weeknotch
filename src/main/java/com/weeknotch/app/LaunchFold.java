package com.weeknotch.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;

/** Weeknotch Fold. The three original contours unfold over two reusable glass
 * light maps. The page is live underneath and is revealed by the final fade. */
final class LaunchFold extends View {
    static final String DIRECT = "com.weeknotch.glass.DIRECT_OPEN";
    static final int DURATION_MS = FoldMotion.DURATION_MS;
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("weeknotch_launch_v1", Context.MODE_PRIVATE);
    }
    static boolean enabled(Context c) { return prefs(c).getBoolean("animate", true); }
    static boolean setEnabledForLaunch(Context c, boolean value) {
        prefs(c).edit().putBoolean("animate", value).apply();
        return enabled(c);
    }
    static boolean shouldPlay(Context c, Intent intent, Bundle saved) {
        return saved == null && intent != null && Intent.ACTION_MAIN.equals(intent.getAction())
                && intent.hasCategory(Intent.CATEGORY_LAUNCHER)
                && (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0
                && !intent.getBooleanExtra(DIRECT, false) && MainActivity.animations() && enabled(c);
    }

    private static final float K = FoldMotion.SLOPE;
    private static final float PROJECTION = 1f/(1f+K*K);
    private static final float ANGLE = (float)Math.toDegrees(Math.atan(K));
    private final FoldMotion motion = new FoldMotion();
    private final Path[] mark = {new Path(),new Path(),new Path()};
    private final Path transformed = new Path();
    private final Matrix matrix = new Matrix();
    private final float[] affine = {1,0,0,0,1,0,0,0,1};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Shader[] faces = {
        face(0xff88c2ff,0xfff6fcff,0xffcbe9ff),
        face(0xff3d6fff,0xff80baff,0xffe3fcff),
        face(0xff2f40ff,0xff386fff,0xff58d9ff)
    };
    private final Shader highlight = new LinearGradient(-16*PROJECTION,-16*K*PROJECTION,
            16*PROJECTION,16*K*PROJECTION,
            new int[]{0x00ffffff,0x4affffff,0xebffffff,0x4affffff,0x00ffffff},
            new float[]{0,.359375f,.5f,.640625f,1},Shader.TileMode.CLAMP);
    private final Bitmap sky,ice;
    private final RectF bounds = new RectF();
    private final ValueAnimator clock = ValueAnimator.ofFloat(0f,1f);
    private final Runnable onClose;
    private final Runnable start = this::begin;
    private float span, unit;
    private boolean closed, started;

    LaunchFold(MainActivity a, Runnable onClose) {
        super(a);
        this.onClose=onClose;
        setTag("launch-fold");
        setContentDescription(a.tr("Skip intro", "Пропустить заставку"));
        setOnClickListener(v -> dismiss());
        setFocusable(true);
        initPaths();
        sky=BitmapFactory.decodeResource(getResources(),R.drawable.wn_fold_sky);
        ice=BitmapFactory.decodeResource(getResources(),R.drawable.wn_fold_ice);
        if(sky!=null)sky.prepareToDraw();
        if(ice!=null)ice.prepareToDraw();
        motion.sample(0);
        clock.setDuration(DURATION_MS);
        clock.setInterpolator(new LinearInterpolator());
        clock.addUpdateListener(v -> {
            motion.sample(v.getAnimatedFraction()*DURATION_MS);
            setAlpha(motion.opacity);
            invalidate();
        });
        clock.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) { dismiss(); }
        });
    }
    private static Shader face(int a,int b,int c) {
        float d=33*PROJECTION;
        return new LinearGradient(-d,-d*K,d,d*K,new int[]{a,b,c},null,Shader.TileMode.CLAMP);
    }
    private void initPaths() {
        // ic_launcher_foreground.xml: separate the cap and the two folded leaves
        // at their original subpath boundaries, without any new outline.
        Path p;
        p = mark[0];
        p.moveTo(5f,21f);
        p.quadTo(5f,17f,10f,15f);
        p.lineTo(34f,4f);
        p.quadTo(37f,2.5f,40f,4.1f);
        p.lineTo(61f,14f);
        p.lineTo(36f,26.4f);
        p.quadTo(33.5f,27.8f,31f,26.4f);
        p.lineTo(20.5f,21.3f);
        p.lineTo(11f,26f);
        p.lineTo(11f,44f);
        p.lineTo(5f,47.2f);
        p.close();
        p.offset(-33f,-30f);
        p = mark[1];
        p.moveTo(15.5f,30.2f);
        p.lineTo(21f,27.4f);
        p.lineTo(31.7f,32.2f);
        p.quadTo(33.7f,33.2f,35.6f,32.3f);
        p.lineTo(59f,21.4f);
        p.lineTo(59f,29f);
        p.lineTo(35.8f,40.2f);
        p.quadTo(33.8f,41.3f,31.8f,40.3f);
        p.lineTo(22f,35.6f);
        p.lineTo(22f,47.3f);
        p.lineTo(15.5f,50.7f);
        p.close();
        p.offset(-33f,-30f);
        p = mark[2];
        p.moveTo(27f,45f);
        p.lineTo(31.9f,47.4f);
        p.quadTo(34f,48.4f,36.2f,47.3f);
        p.lineTo(59f,36.6f);
        p.lineTo(59f,44f);
        p.lineTo(35.5f,55.8f);
        p.quadTo(33.8f,56.7f,31.8f,55.8f);
        p.lineTo(27f,53.4f);
        p.close();
        p.offset(-33f,-30f);
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh) {
        super.onSizeChanged(w,h,ow,oh);
        float density=getResources().getDisplayMetrics().density;
        span=Math.min(Math.min(w,h),560f*density);
        unit=Math.min(2.18f*density,1.8f*span/390f);
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // A posted frame starts only once the launch layer is actually attached.
        if(!started&&!closed){started=true;postOnAnimation(start);}
    }
    private void begin() {
        if (closed || !isAttachedToWindow()) return;
        if (MainActivity.animations()) clock.start(); else dismiss();
    }
    private void release() {
        if (closed) return;
        closed = true;
        removeCallbacks(start);
        clock.removeAllUpdateListeners();
        clock.removeAllListeners();
        clock.cancel();
        onClose.run();
    }
    void dismiss() {
        if (closed) return;
        release();
        if (getParent() instanceof ViewGroup) ((ViewGroup)getParent()).removeView(this);
    }
    @Override protected void onDetachedFromWindow() { release(); super.onDetachedFromWindow(); }
    private void plane(Canvas c, int i, Bitmap texture,float size) {
        FoldMotion.Plane plane=motion.planes[i];
        if(texture==null || plane.alpha<.002f)return;
        float x=span*plane.x,y=span*plane.y,r=span*size;
        bounds.set(x-r,y-r*.5f,x+r,y+r*.5f);
        paint.setAlpha(Math.round(255*plane.alpha));
        c.drawBitmap(texture,null,bounds,paint);
    }
    private void leaf(Canvas c,int i) {
        FoldMotion.Leaf leaf=motion.leaves[i];
        if(leaf.alpha<.001f)return;
        // Scale perpendicular to the inclined hinge, not the screen. At rest
        // this becomes an exact identity transform, including the narrow gaps.
        affine[0]=leaf.sx;
        affine[2]=leaf.x;
        affine[3]=K*(leaf.sx-leaf.sy);
        affine[4]=leaf.sy;
        affine[5]=leaf.y+K*leaf.x;
        matrix.setValues(affine);
        transformed.rewind();
        mark[i].transform(matrix,transformed);
        paint.setShader(faces[i]);
        paint.setAlpha(Math.round(255*leaf.alpha));
        c.drawPath(transformed,paint);
        if(motion.glint>-53 && motion.glint<53 && leaf.alpha>.05f){
            paint.setShader(highlight);
            c.drawPath(transformed,paint);
        }
    }
    @Override protected void onDraw(Canvas c) {
        c.drawColor(0xff050913);
        if(span<=0)return;
        int save=c.save();
        c.translate(getWidth()*.5f,getHeight()*.5f);
        int room=c.save();
        c.rotate(ANGLE);
        paint.setShader(null);
        plane(c,0,sky,1f);
        plane(c,1,ice,1f);
        plane(c,2,sky,.76f);
        c.restoreToCount(room);
        float zoom=unit*motion.scale;
        c.scale(zoom,zoom);
        float offset=motion.glint*PROJECTION;
        matrix.setTranslate(offset,K*offset);
        highlight.setLocalMatrix(matrix);
        leaf(c,2);leaf(c,1);leaf(c,0);
        c.restoreToCount(save);
    }
}
