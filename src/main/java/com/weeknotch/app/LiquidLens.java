package com.weeknotch.app;

import android.annotation.TargetApi;
import android.content.Context;
import android.graphics.*;
import android.os.Build;

/** Optical capsule: real source refraction with wavelength-dependent bending.
 * No baked light source, moving specular stripe, fake reflection or rainbow border.
 * The resting dock has no inked perimeter. On lift only, a delicate contact edge
 * separates the optical surface from the fixed rail. All coordinates are local pixels. */
public final class LiquidLens {
    private final float density;
    private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG), coat=new Paint(1), rim=new Paint(1);
    private final ColorFilter red=new LightingColorFilter(0xffff0000,0),green=new LightingColorFilter(0xff00ff00,0),blue=new LightingColorFilter(0xff0000ff,0);
    private final Xfermode add=new PorterDuffXfermode(PorterDuff.Mode.ADD);
    private final RectF rect=new RectF(),dest=new RectF(),layerBounds=new RectF();
    private final Path clip=new Path();
    private final GlassDiffusion diffusion=new GlassDiffusion();
    private float[] mesh,redMesh,blueMesh;private int meshX,meshY,generation;
    private float strength,prism,transmission,taper,tip;
    private AppearancePrefs.Config config;
    private boolean precomposed,gpuFailed,dockContour;
    private Bitmap original,bitmap,flatSource,flatInput; private Canvas flatCanvas;private int flatGen; private boolean flatLight;
    private final Rect flatBounds=new Rect();
    private Api33 gpu;
    public LiquidLens(Context c){density=Math.max(.25f,c.getResources().getDisplayMetrics().density);rim.setStyle(Paint.Style.STROKE);setAppearance(AppearancePrefs.load(c));}
    void setDockContour(boolean enabled){dockContour=enabled;}
    void setShapeWobble(float taper,float tip){this.taper=taper;this.tip=tip;}
    /** For a nav whose glass underlay was filtered *before* capturing the sharp foreground glyphs. */
    void setPrecomposedBackdrop(boolean pre){if(pre!=precomposed){precomposed=pre;setAppearance(config);}}
    void setAppearance(AppearancePrefs.Config c){
        if(c==null)return;boolean refilter=config==null||config.style!=c.style;config=c;
        strength=Math.min(1.6f,c.refraction/62f);prism=c.prism*.01f;transmission=precomposed?1f:c.transparency*.01f;
        if(original!=null&&(refilter||precomposed))prepareSource();
    }
    public void setBackdrop(Bitmap source,RectF dst){
        if(source==null||source.isRecycled()||!valid(dst)){clearBackdrop();return;}
        dest.set(dst);if(original==source&&generation==source.getGenerationId())return;
        original=source;generation=source.getGenerationId();prepareSource();
    }
    private void prepareSource(){
        bitmap=!precomposed&&config.style==AppearancePrefs.Style.FROSTED?diffusion.make(original,density*original.getWidth()/Math.max(1,dest.width())):original;
        if(gpu!=null)gpu.bound=null;
    }
    public void clearBackdrop(){original=bitmap=flatInput=flatSource=null;flatCanvas=null;generation=flatGen=0;dest.setEmpty();fill.setShader(null);gpu=null;mesh=redMesh=blueMesh=null;}
    public void draw(Canvas c,RectF b,float p,float v,boolean light){draw(c,b,p,v,light,0,0);}
    public void draw(Canvas c,RectF b,float p,float v,boolean light,float tx,float ty){
        if(c==null||!valid(b))return;p=unit(p);v=signed(v);tx=signed(tx);ty=signed(ty);
        float r=Math.min(b.width(),b.height())*.5f;
        if(dockContour)DockStadium.outline(clip,b,taper,tip);else{clip.rewind();clip.addRoundRect(b,r,r,Path.Direction.CW);}
        if(config.style==AppearancePrefs.Style.SOLID||original==null||original.isRecycled()||dest.isEmpty()){
            coat.setColor(light?0xffd3d5d8:0xff33363a);c.drawPath(clip,coat);
        }else{
            if(original.getGenerationId()!=generation){generation=original.getGenerationId();prepareSource();}
            boolean drawn=false;
            if(Build.VERSION.SDK_INT>=33&&c.isHardwareAccelerated()&&!gpuFailed){
                try{if(gpu==null)gpu=new Api33();gpu.draw(c,fill,bitmap,dest,b,r,density,p,v,light,tx,ty,strength,prism,transmission,config.style==AppearancePrefs.Style.FROSTED,dockContour,taper,tip,clip);drawn=true;}
                catch(RuntimeException|LinkageError rejected){gpuFailed=true;gpu=null;fill.setShader(null);}
            }
            if(!drawn)drawMesh(c,b,r,p,v,light,tx,ty);
        }
        // Idle selection is a tonal fill, never an outlined cell. The optical lip
        // appears only as the surface lifts; it is uniform, not a directional fake shine.
        if(dockContour && (p<.01f || config.style==AppearancePrefs.Style.SOLID))return;
        float line=Math.min(.13f*r,dockContour?Math.max(.45f,.48f*density):Math.max(.7f,.73f*density));
        rect.set(b);rect.inset(line*.5f,line*.5f);
        if(!rect.isEmpty()){
            rim.setStrokeWidth(line);
            if(dockContour){rim.setColor(light?0xff434343:0xff9a9a9a);rim.setAlpha(Math.round(31f*p));}
            else rim.setColor(light?0x55353535:0x588f8f8f);
            if(dockContour&&(taper!=0||tip!=0)){DockStadium.outline(clip,rect,taper,tip);c.drawPath(clip,rim);}
            else{float rr=Math.max(0,r-line*.5f);c.drawRoundRect(rect,rr,rr,rim);}
        }
    }
    private void drawMesh(Canvas c,RectF b,float r,float p,float v,boolean light,float tx,float ty){
        final boolean rgb=prism>.0001f;
        final boolean warped=strength>.0001f||rgb;
        final Bitmap splitSource=rgb?opaqueInput(bitmap,light):bitmap;
        if(warped)makeMesh(b,r,p,v,tx,ty,rgb);
        int saved=c.save();c.clipPath(clip);
        coat.setColor(light?0xfff2f2f2:0xff151515);c.drawPath(clip,coat);
        fill.setShader(null);fill.setColor(Color.WHITE);fill.setColorFilter(null);fill.setXfermode(null);
        if(!warped){c.drawBitmap(bitmap,null,dest,fill);}
        else if(!rgb){c.drawBitmapMesh(bitmap,meshX,meshY,mesh,0,null,0,fill);}
        else{
            // The additive passes happen on a capsule-sized isolated target, never on the window.
            // Each channel samples its own displaced source coordinates. Flat gray remains gray.
            layerBounds.set(b);float overscan=Math.abs(tip)+b.height()*.5f*Math.abs(taper)+1f;
            layerBounds.inset(0,-overscan);int optical=c.saveLayer(layerBounds,null);
            fill.setColorFilter(red);c.drawBitmapMesh(splitSource,meshX,meshY,redMesh,0,null,0,fill);
            fill.setXfermode(add);fill.setColorFilter(green);c.drawBitmapMesh(splitSource,meshX,meshY,mesh,0,null,0,fill);
            fill.setColorFilter(blue);c.drawBitmapMesh(splitSource,meshX,meshY,blueMesh,0,null,0,fill);
            fill.setColorFilter(null);fill.setXfermode(null);c.restoreToCount(optical);
        }
        if(transmission<1){coat.setColor(light?0xffeeeeee:0xff2a2a2a);coat.setAlpha(Math.round(255*(1-transmission)));c.drawPath(clip,coat);}
        // Lift makes the face clearer without overriding the user’s transmission:
        // this is only the thin neutral material film, not the physical underlay.
        coat.setColor(light?0xff3d3d3d:0xffa4a4a4);
        coat.setAlpha(Math.round((config.style==AppearancePrefs.Style.FROSTED?13:7)*(dockContour?1f-.62f*p:1f)));
        c.drawPath(clip,coat);
        c.restoreToCount(saved);
    }
    // Prevent additive alpha from being counted three times on a translucent source.
    // The operating system already premultiplies source pixels during this composite.
    // This small local texture is built only when the material, input or input generation changes.
    private Bitmap opaqueInput(Bitmap src,boolean light){
        if(!src.hasAlpha())return src;int gen=src.getGenerationId();
        if(flatSource!=null&&flatInput==src&&flatGen==gen&&flatLight==light)return flatSource;
        if(flatSource==null||flatSource.getWidth()!=src.getWidth()||flatSource.getHeight()!=src.getHeight()){
            flatSource=Bitmap.createBitmap(src.getWidth(),src.getHeight(),Bitmap.Config.ARGB_8888);
            flatSource.setHasAlpha(false);flatCanvas=new Canvas(flatSource);flatBounds.set(0,0,src.getWidth(),src.getHeight());
        }
        flatSource.eraseColor(light?0xfff2f2f2:0xff151515);flatCanvas.drawBitmap(src,null,flatBounds,null);
        flatInput=src;flatGen=gen;flatLight=light;return flatSource;
    }
    private void makeMesh(RectF b,float r,float p,float v,float tx,float ty,boolean rgb){
        float spacing=Math.max(1f,Math.min(3.2f*density,r*.19f));
        meshX=Math.max(6,Math.min(120,(int)Math.ceil(dest.width()/spacing)));meshY=Math.max(6,Math.min(48,(int)Math.ceil(dest.height()/spacing)));
        if(mesh==null)mesh=new float[121*49*2];
        if(rgb&&redMesh==null){redMesh=new float[mesh.length];blueMesh=new float[mesh.length];}
        ForwardMesh.fill(mesh,rgb?redMesh:null,rgb?blueMesh:null,meshX,meshY,dest.left,dest.top,dest.width(),dest.height(),b.centerX(),b.centerY(),b.width()*.5f,b.height()*.5f,density,p,v,tx,ty,strength,prism,taper,tip);
    }
    /** The forward map is applied to source texture vertices. Channel offsets have
     * the opposite sign from the inverse ray sampling in AGSL. */
    static final class ForwardMesh{
        static void fill(float[] m,int nx,int ny,float left,float top,float w,float h,float cx,float cy,float hw,float hh,float d,float p,float v,float tx,float ty){
            fill(m,null,null,nx,ny,left,top,w,h,cx,cy,hw,hh,d,p,v,tx,ty,1,0);
        }
        static void fill(float[] m,float[] red,float[] blue,int nx,int ny,float left,float top,float w,float h,float cx,float cy,float hw,float hh,float d,float p,float v,float tx,float ty,float strength,float prism){
            fill(m,red,blue,nx,ny,left,top,w,h,cx,cy,hw,hh,d,p,v,tx,ty,strength,prism,0,0);
        }
        static void fill(float[] m,float[] red,float[] blue,int nx,int ny,float left,float top,float w,float h,float cx,float cy,float hw,float hh,float d,float p,float v,float tx,float ty,float strength,float prism,float taper,float tip){
            float r=Math.min(hw,hh),sx=Math.max(0,hw-r),sy=Math.max(0,hh-r);
            float bevel=Math.max(.15f,Math.min(r*.76f,d*(9.5f+2.8f*p))),thickness=Math.min(r*.74f,d*(10.3f+3.8f*p));
            float inv=1/(1-(.045f+.079f*p)*strength),band=Math.max(0,r-bevel);
            float dx=(tx*(.65f+1.72f*p)+v*(.42f+.83f*p))*d*inv*strength,dy=ty*(.65f+1.72f*p)*d*inv*strength;
            float fringe=Math.min(r*.13f,d*(1.9f+.50f*p))*prism;
            boolean wobble=taper!=0||tip!=0;float ih=1/Math.max(1,hw);int k=0;
            for(int j=0;j<=ny;j++){float y=top+h*j/ny,rowY=(y-cy)*inv+dy;
                for(int i=0;i<=nx;i++){
                    float x=left+w*i/nx,qx=(x-cx)*inv+dx,qy=rowY;
                    float u0=wobble?Math.max(-1,Math.min(1,qx*ih)):0,ay=1+taper*u0,y0=wobble?(qy-tip*u0)/ay:qy;
                    float vx=qx-Math.max(-sx,Math.min(sx,qx)),vy=y0-Math.max(-sy,Math.min(sy,y0)),rr=vx*vx+vy*vy,rx=0,ry=0;
                    if(rr>band*band){float len=(float)Math.sqrt(rr),normalX=vx/len,normalY=vy/len,depth=r-len;
                        if(wobble){normalY/=ay;normalX-=normalY*(tip+y0*taper)*ih;
                            float gl=(float)Math.sqrt(normalX*normalX+normalY*normalY);
                            normalX/=gl;normalY/=gl;depth/=gl;}
                        float u=Math.max(0,Math.min(1,1-depth/bevel)),smooth=u*u*(3-2*u),bend=.52f*thickness*strength*smooth;
                        qx+=normalX*bend;qy+=normalY*bend;rx=normalX*(fringe*smooth);ry=normalY*(fringe*smooth);}
                    float xx=cx+qx,yy=cy+qy;m[k]=xx;m[k+1]=yy;
                    if(red!=null){red[k]=xx-rx;red[k+1]=yy-ry;}if(blue!=null){blue[k]=xx+rx;blue[k+1]=yy+ry;}k+=2;
                }
            }
        }
    }
    private static boolean valid(RectF r){return r!=null&&!r.isEmpty()&&Float.isFinite(r.left)&&Float.isFinite(r.top)&&Float.isFinite(r.right)&&Float.isFinite(r.bottom);}
    private static float unit(float x){return x>=0?Math.min(x,1f):0f;}
    private static float signed(float x){return Float.isNaN(x)?0:Math.max(-1f,Math.min(1f,x));}
    @TargetApi(33) private static final class Api33{
        private static final String OPTICS =
            "uniform shader under;\n"+
            "uniform float4 capture;\n"+
            "uniform float4 shape;\n"+
            "uniform float4 material;\n"+
            "uniform float2 tilt;\n"+
            "uniform float4 optics;\n"+
            "uniform float dock;\n"+
            "uniform float2 wobble;\n"+
            "half4 scene(float2 p){return under.eval((p-capture.xy)*capture.zw);}\n"+
            "half4 main(float2 p){\n"+
            "float dp=max(.1,material.x), down=material.y, vel=material.z, light=material.w;\n"+
            "float2 q=p-shape.xy;float r=max(.01,min(shape.z,shape.w));float2 spine=max(shape.zw-float2(r),float2(0));\n"+
            "float ih=1.0/max(1.0,shape.z),u=clamp(q.x*ih,-1.0,1.0),ay=1.0+wobble.x*u;\n"+
            "float2 local=float2(q.x,(q.y-wobble.y*u)/ay);float2 v=local-clamp(local,-spine,spine);float d=length(v);float2 n=v/max(d,.001);\n"+
            "n.y/=ay;n.x-=n.y*(wobble.y+local.y*wobble.x)*ih;float gl=length(n);float depth=(r-d)/(gl>.001?gl:1.0);n/=max(gl,.001);\n"+
            "float bevel=min(r*.74,dp*(9.5+2.8*down));float t=clamp(depth/max(.1,bevel),0.0,1.0);\n"+
            "float edge=1.0-smoothstep(0.0,1.0,t);float si=edge*.94;float ci=sqrt(max(.01,1.0-si*si));\n"+
            "float st=si*.671,ct=sqrt(max(.01,1.0-st*st));float slope=(si*ct-ci*st)/max(.1,ci*ct+si*st);\n"+
            "float thick=min(r*.74,dp*(10.3+3.8*down));float lip=.45+.55*smoothstep(0.0,.19,t);\n"+
            "float bend=thick*slope*lip/(1.0+.9*slope);float2 pan=tilt*(.65+1.72*down)+float2(vel*(.42+.83*down),0);\n"+
            "float2 ray=p-(q*(.045+.079*down)+pan*dp+n*bend)*optics.x;\n"+
            "float2 split=n*edge*min(r*.13,dp*(1.9+.5*down))*optics.y;half4 s=scene(ray);\n"+
            "float base=mix(.08235,.95,light);float3 c=float3(s.rgb)+base*(1.0-float(s.a));\n"+
            "if(optics.y>.0001){half4 rr=scene(ray+split),bb=scene(ray-split);c.r=float(rr.r)+base*(1.0-float(rr.a));c.b=float(bb.b)+base*(1.0-float(bb.a));}\n"+
            "c=mix(float3(mix(.1647,.9333,light)),c,optics.z);\n"+
            "c=mix(c,float3(mix(.643,.239,light)),mix(.02745,.05098,optics.w)*(1.0-.62*down*dock));\n"+
            "return half4(half3(clamp(c,float3(0),float3(1))),1);}";
        private final android.graphics.RuntimeShader surface=new android.graphics.RuntimeShader(OPTICS);
        private Bitmap bound;
        void draw(Canvas c,Paint p,Bitmap src,RectF dst,RectF b,float r,float dp,float press,float vel,boolean light,float tx,float ty,float strength,float prism,float transparency,boolean frosted,boolean dock,float taper,float tip,Path face){
            if(bound!=src){BitmapShader input=new BitmapShader(src,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);input.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);surface.setInputShader("under",input);bound=src;}
            surface.setFloatUniform("capture",dst.left,dst.top,src.getWidth()/dst.width(),src.getHeight()/dst.height());
            surface.setFloatUniform("shape",b.centerX(),b.centerY(),b.width()*.5f,b.height()*.5f);
            surface.setFloatUniform("material",dp,press,vel,light?1f:0f);surface.setFloatUniform("tilt",tx,ty);
            surface.setFloatUniform("optics",strength,prism,transparency,frosted?1f:0f);surface.setFloatUniform("dock",dock?1f:0f);surface.setFloatUniform("wobble",taper,tip);
            p.setColorFilter(null);p.setXfermode(null);p.setShader(surface);p.setAlpha(255);c.drawPath(face,p);
        }
    }
}
