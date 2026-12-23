package com.weeknotch.app;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.*;
import android.widget.*;

/** Opaque dock hardware plus a cropped scene for the floating optical capsule.
 * The page is a sibling, so a recording never captures the lens recursively. */
final class GlassPanel extends FrameLayout {
    final FrameLayout front;
    private final View source, under, edge;
    // Only the four-tab dock uses this membrane. There is no scaling of the content,
    // underlying page, view bounds or touch targets. The plus and popup are opaque.
    private final Path shell=new Path();private final RectF fixedFace=new RectF();private final Paint faceInk=new Paint(Paint.ANTI_ALIAS_FLAG);
    final DockStadium stadium=new DockStadium();
    private int gutterX,gutterY; private boolean elastic;
    private AppearancePrefs.Config config;
    private final float density;
    private final int radius; private final boolean dense;
    private static final int EMPTY=0xff0d0d0d;
    private static final int PLATE=0xff1b1b1b, POPUP=0xff19191b, LENS_TINT_RGB=0x494949;
    private final Rect widePart=new Rect(),local=new Rect();
    private final GlassDiffusion lensFrost=new GlassDiffusion();
    private final int[] loc=new int[2];
    private SharedBand band;
    Runnable afterCapture;
    GlassPanel(Context c,View source,int radiusDp){this(c,source,radiusDp,false);}
    GlassPanel(Context c,View source,int radiusDp,boolean dense){super(c);this.source=source;this.dense=dense;
        float d=getResources().getDisplayMetrics().density;density=d;radius=Math.round(radiusDp*d);
        // The fixed hardware has one honest opaque material in every glass preset.
        config=AppearancePrefs.load(c);
        if(dense)setBackground(shape(POPUP));else setOutlineProvider(new ViewOutlineProvider(){@Override public void getOutline(View v,android.graphics.Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),Math.min(v.getWidth(),v.getHeight())*.5f);}});
        setClipToOutline(true);faceInk.setColor(PLATE);
        under=new View(c){@Override protected void onDraw(Canvas canvas){
            if(elastic){int sc=canvas.save();canvas.translate(front.getLeft(),front.getTop());paintDockFace(canvas,stadium.outer);canvas.restoreToCount(sc);}
            else if(!dense){fixedFace.set(0,0,getWidth(),getHeight());paintDockFace(canvas,fixedFace);}
            else canvas.drawColor(POPUP);}};
        under.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);addView(under,new LayoutParams(-1,-1));

        edge=new View(c);GradientDrawable border=shape(Color.TRANSPARENT);border.setStroke(Math.max(1,Math.round(d*(dense?.7f:.85f))),dense?0xff393c40:0x5d8291a3);edge.setBackground(border);if(!dense)edge.setVisibility(GONE);edge.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);addView(edge,new LayoutParams(-1,-1));
        front=new FrameLayout(c);addView(front,new LayoutParams(-1,-1));band=new SharedBand(source,this);
    }
    void enableElasticRail(int gx,int gy){
        if(elastic&&gutterX==gx&&gutterY==gy)return;
        elastic=true;gutterX=gx;gutterY=gy;setClipToOutline(false);setClipChildren(false);setClipToPadding(false);front.setClipChildren(false);front.setClipToPadding(false);setBackground(null);edge.setVisibility(GONE);under.setVisibility(INVISIBLE);
        FrameLayout.LayoutParams f=new FrameLayout.LayoutParams(-1,-1);f.setMargins(gx,gy,gx,gy);front.setLayoutParams(f);
        under.invalidate();
    }
    // Source pixels extend past the draw gutter as well: at maximum prism a
    // red or blue ray may reach past the visible lip, even with zero base bend.
    private int rayPadding(){return elastic?(int)Math.ceil(3.2f*density):0;}
    int drawGutterX(){return elastic?gutterX:0;}
    int drawGutterY(){return elastic?gutterY:0;}
    int opticalGutter(){return elastic?gutterX+rayPadding():0;}
    int opticalGutterY(){return elastic?gutterY+rayPadding():0;}
    void setAppearance(AppearancePrefs.Config c){
        if(c==null)return;config=c;if(elastic){front.invalidate();invalidate();refresh();}
    }
    /** The rail face and lens are drawn back-to-back by the same nav render pass from
     * the same pose. Neither a stale sibling display list nor a second clock can open a
     * transient seam on rapid reversal or release. The plus uses exactly this painter too. */
    void paintRail(Canvas c){paintDockFace(c,stadium.outer);}
    private void paintDockFace(Canvas c,RectF envelope){
        if(envelope.isEmpty())return;
        float r=DockStadium.radius(envelope);
        if(elastic)DockStadium.outline(shell,envelope);
        else{shell.rewind();shell.addRoundRect(envelope,r,r,Path.Direction.CW);}
        c.drawPath(shell,faceInk);
        // A single antialiased plate, not two nested graphics. The dark enclosure and
        // the independent Add button have no border, hairline, glaze or backdrop bleed.
    }
    private GradientDrawable shape(int color){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(radius);return g;}
    static void join(GlassPanel left,GlassPanel right){left.band.cancel();right.band.cancel();SharedBand band=new SharedBand(left.source,left,right);left.band=band;right.band=band;band.request();}
    @Override protected void onSizeChanged(int x,int y,int ox,int oy){super.onSizeChanged(x,y,ox,oy);refresh();}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();refresh();}
    @Override protected void onDetachedFromWindow(){if(band!=null&&band.panels.length==1)band.cancel();super.onDetachedFromWindow();}
    void refresh(){if(band!=null)band.request();}
    // The framebuffer gets the opaque plate in paintRail(). The lens must not:
    // painting that same plate here would erase every sample under the selection.
    // Keep a little under 1/3 of the page contrast inside the rail, so even a
    // white page behind the label leaves the foreground readable. The broad
    // tonal falloff gives the refracted edge depth on otherwise empty pages.
    private final Paint lensSubstrate = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private int substrateHeight;

    void paintBackdrop(Canvas c, int w, int h, Paint sampler) {
        c.drawColor(EMPTY);
        Bitmap frame = band == null ? null : band.sourceFrame;
        if (elastic && frame != null && !widePart.isEmpty()) {
            int pad = rayPadding(), x = -front.getLeft(), y = -front.getTop();
            local.set(x-pad, y-pad, x+getWidth()+pad, y+getHeight()+pad);
            c.drawBitmap(frame, widePart, local, sampler);
        }
        if (w <= 0 || h <= 0) return;
        if (substrateHeight != h) {
            lensSubstrate.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{0xb4535353, 0xb43b3b3b, 0xb4272727, 0xb4292929, 0xb4464646},
                    new float[]{0f, .23f, .57f, .77f, 1f}, Shader.TileMode.CLAMP));
            substrateHeight = h;
        }
        // Don't attenuate the outer sampling gutter: a lifted lens crosses the rail.
        float radius = Math.min(w, h) * .5f;
        c.drawRoundRect(0f, 0f, w, h, radius, radius, lensSubstrate);
    }

    /** This texture is shared by the AGSL and mesh paths. Frost only the scene,
     * then apply transmission once. Nav glyphs are drawn later, in dispatchDraw. */
    void finishLensInput(Canvas c,Bitmap base,Paint p){
        if(config.style==AppearancePrefs.Style.FROSTED){
            Bitmap soft=lensFrost.make(base,density);local.set(0,0,base.getWidth(),base.getHeight());
            c.drawBitmap(soft,null,local,p);
        }
        if(config.transparency<100)c.drawColor((Math.round(255f*(100-config.transparency)/100f)<<24)|LENS_TINT_RGB);
    }
    private static final class SharedBand implements Runnable{
        final View source;final GlassPanel[] panels; final int[] origin=new int[2];boolean pending;
        Bitmap sourceFrame;Canvas cc;
        SharedBand(View source,GlassPanel... panels){this.source=source;this.panels=panels;}
        boolean needs(GlassPanel g){return g.elastic&&g.isShown()&&g.config.style!=AppearancePrefs.Style.SOLID;}
        void request(){if(source==null||pending)return;boolean needed=false;for(GlassPanel g:panels)needed|=needs(g);if(needed){pending=true;source.postOnAnimation(this);}}
        void cancel(){if(source!=null)source.removeCallbacks(this);pending=false;}
        @Override public void run(){pending=false;if(!source.isAttachedToWindow()||source.getWidth()<1||source.getHeight()<1)return;
            int x0=Integer.MAX_VALUE,y0=Integer.MAX_VALUE,x1=Integer.MIN_VALUE,y1=Integer.MIN_VALUE;
            for(GlassPanel g:panels){if(!needs(g)||g.getWidth()<1||g.getHeight()<1||!g.isAttachedToWindow())continue;g.getLocationInWindow(g.loc);
                int extra=g.rayPadding();
                x0=Math.min(x0,g.loc[0]-extra);y0=Math.min(y0,g.loc[1]-extra);x1=Math.max(x1,g.loc[0]+g.getWidth()+extra);y1=Math.max(y1,g.loc[1]+g.getHeight()+extra);}
            if(x1<=x0||y1<=y0)return;
            // Keep individual text strokes resolvable even on a 1440p phone; compact bitmap, never a full screen.
            float scale=Math.min(1f,1440f/(x1-x0));int w=Math.max(1,Math.round((x1-x0)*scale)),h=Math.max(1,Math.round((y1-y0)*scale));
            if(sourceFrame==null||sourceFrame.getWidth()!=w||sourceFrame.getHeight()!=h){sourceFrame=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);cc=new Canvas(sourceFrame);}
            sourceFrame.eraseColor(EMPTY);source.getLocationInWindow(origin);int save=cc.save();cc.scale(w/(float)(x1-x0),h/(float)(y1-y0));cc.translate(origin[0]-x0,origin[1]-y0);source.draw(cc);cc.restoreToCount(save);
            for(GlassPanel g:panels){if(!needs(g)||g.getWidth()==0||g.getHeight()==0||!g.isAttachedToWindow())continue;
                int dx=g.loc[0]-x0,dy=g.loc[1]-y0;float sx=w/(float)(x1-x0),sy=h/(float)(y1-y0);
                crop(g.widePart,dx,dy,g.getWidth(),g.getHeight(),g.rayPadding(),sx,sy,w,h);
                if(g.afterCapture!=null)g.afterCapture.run();}
        }
        static void crop(Rect out,int x,int y,int width,int height,int padding,float sx,float sy,int sw,int sh){
            out.set(Math.max(0,Math.round((x-padding)*sx)),Math.max(0,Math.round((y-padding)*sy)),
                    Math.min(sw,Math.round((x+width+padding)*sx)),Math.min(sh,Math.round((y+height+padding)*sy)));
        }
    }
    static class Effects{static void blur(View v,float px){v.setRenderEffect(px>0?android.graphics.RenderEffect.createBlurEffect(px,px,Shader.TileMode.CLAMP):null);}}
}

/** Motion is driven only by finger/scroll events; no looping idle shimmer or sensor. */
final class LensTilt {
    float x,y,scroll;
    static float limit(float v){return Math.max(-1f,Math.min(1f,v));}
    void nudge(float amount){scroll=limit(scroll*.43f+amount);}
    boolean advance(float dt,boolean enabled,boolean touched,float contactX,float contactY,float velocity){
        if(!enabled){x=y=scroll=0;return false;}
        dt=Math.max(.0005f,Math.min(.075f,dt));
        float wx=limit((touched?contactX:0)+velocity*(touched?.32f:.22f));
        float wy=limit(touched?contactY:scroll);
        float k=1f-(float)Math.exp(-dt*(touched?30:14));x+=(wx-x)*k;y+=(wy-y)*k;scroll*=(float)Math.exp(-dt*9f);
        if(Math.abs(x-wx)<.003f)x=wx;if(Math.abs(y-wy)<.003f)y=wy;if(Math.abs(scroll)<.003f)scroll=0;
        return Math.abs(x-wx)>.002f||Math.abs(y-wy)>.002f||scroll!=0;
    }
}
