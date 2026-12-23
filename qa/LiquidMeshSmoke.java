package com.weeknotch.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import java.util.Arrays;

/** Tests the production forward maps, with optional readback through real Android
 * Canvas.drawBitmapMesh in Robolectric native graphics. See liquid_lens_smoke.py
 * --native-cache. No test code or host library goes in the app. */
public final class LiquidMeshSmoke {
  static final int NX=56,NY=26,W=224,H=104;
  static int i(int x,int y){return 2*(y*(NX+1)+x);}
  static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
  static float[][] mesh(float cx,float cy,float hw,float hh,float p,float vel,float tx,float ty,float strength,float prism) {
    float[][] m=new float[3][(NX+1)*(NY+1)*2];
    LiquidLens.ForwardMesh.fill(m[1],m[0],m[2],NX,NY,0,0,W,H,cx,cy,hw,hh,1,p,vel,tx,ty,strength,prism);
    return m;
  }
  static float[][] standard(float strength,float prism){return mesh(112,52,92,22,1,0,0,0,strength,prism);}
  static float cross(float[] m,int a,int b,int c){
    return (m[b]-m[a])*(m[c+1]-m[a+1])-(m[b+1]-m[a+1])*(m[c]-m[a]);
  }
  static void winding(float[] m) {
    for(float a:m) check(Float.isFinite(a),"nonfinite vertex");
    for(int y=0;y<NY;y++)for(int x=0;x<NX;x++){
      int tl=i(x,y),tr=i(x+1,y),bl=i(x,y+1),br=i(x+1,y+1);
      check(cross(m,tl,tr,bl)>.001f && cross(m,br,bl,tr)>.001f,"inverted mesh triangle");
    }
  }
  static void symmetry(float[] m){
    for(int y=0;y<=NY;y++)for(int x=0;x<=NX;x++){
      int k=i(x,y),mx=i(NX-x,y),my=i(x,NY-y);
      check(Math.abs(m[k+1]-m[mx+1])<.001f&&Math.abs(m[k]+m[mx]-W)<.001f,"x-mirror or column drift");
      check(Math.abs(m[k]-m[my])<.001f&&Math.abs(m[k+1]+m[my+1]-H)<.001f,"y symmetry");
    }
  }
  static float sampleX(float[] forward,float x){
    // Linear forward projection at y=H/2, the middle row of the REAL bitmap mesh.
    int n=(int)(x*NX/W);float u=x*NX/W-n;
    return forward[i(n,NY/2)]*(1-u)+forward[i(n+1,NY/2)]*u;
  }
  public static void main(String[] args) {
    float[][] zero=standard(1,0), def=standard(1,.22f), full=standard(1,1);
    check(Arrays.equals(zero[0],zero[1])&&Arrays.equals(zero[1],zero[2]),"zero-prism meshes split channels");
    check(Arrays.equals(zero[1],def[1])&&Arrays.equals(def[1],full[1]),"prism unexpectedly changes the central ray");
    for(float[] g:full) {winding(g);symmetry(g);}
    for(float[] g:def) symmetry(g);
    float[][] identity=mesh(112,52,92,22,1,-1,.85f,-.7f,0,0);
    for(float[] g:identity)for(int y=0;y<=NY;y++)for(int x=0;x<=NX;x++){
      int k=i(x,y);check(Math.abs(g[k]-W*x/(float)NX)<.0001f&&Math.abs(g[k+1]-H*y/(float)NY)<.0001f,
                         "zero optical depth/prism must be identity even on hold");
    }
    for(float strength:new float[]{0,.65f,1,1.6f})for(float prism:new float[]{0,.12f,.22f,1})
      for(float[] sh:new float[][]{{112,52,92,22},{70,50,12,12},{40,40,5,17},{25,25,.75f,.75f}})
        for(float[] g:mesh(sh[0],sh[1],sh[2],sh[3],1,-1,1,-1,strength,prism))winding(g);
    // A coordinate embedded in a shifted source rectangle must yield the same physical
    // vertex even though a different number of columns precedes it.
    float[][] shifted=new float[3][full[0].length];
    LiquidLens.ForwardMesh.fill(shifted[1],shifted[0],shifted[2],NX,NY,24,0,W,H,112,52,92,22,1,1,0,0,0,1,1);
    for(int c=0;c<3;c++)for(int y=0;y<=NY;y++)for(int x=6;x<=NX;x++){
      int a=i(x,y),b=i(x-6,y);
      check(Math.abs(full[c][a]-shifted[c][b])<.001&&Math.abs(full[c][a+1]-shifted[c][b+1])<.001,"grid origin affects an RGB sample");
    }
    float p=sampleX(full[1],185),norm=sampleX(full[1],132)-112;
    check(p>195 && p<204 && p-(112+73*norm/20)>1.3,"edge became a uniform zoom: "+p);
    float max=sampleX(full[2],185)-sampleX(full[0],185), normal=sampleX(def[2],185)-sampleX(def[0],185);
    check(max>.12 && max<5.5 && normal>0 && Math.abs(normal/max-.22)<.015,"invalid spectral response "+normal+" / "+max);
    check(sampleX(full[2],39)-sampleX(full[0],39)<-.1,"R/B direction should mirror on opposite lip");
    check(Math.abs(sampleX(full[2],116)-sampleX(full[0],116))<.001,"central glyph split");
    float[][] left=mesh(112,52,92,22,1,0,-.8f,-.5f,1,0),right=mesh(112,52,92,22,1,0,.8f,.5f,1,0);
    check(right[1][i(28,13)]-left[1][i(28,13)]>3,"no actual contact parallax");
    System.out.printf("PASS actual legacy forward maps (all 3 channels, cap/tiny/extreme pressures): x185→%.2f; default R/B span %.3fpx, full %.3fpx. Identity, positive winding and mirrored lips passed.%n",p,normal,max);
  }

  private static final RectF TYPE_BOUNDS(){return new RectF(20,30,204,74);}
  static Bitmap bitmap(int color) {
    Bitmap b=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888); b.eraseColor(color);return b;
  }
  static int[] raster(Context ctx,Bitmap src,AppearancePrefs.Config config,boolean pre,float tx,float ty,boolean light){
    LiquidLens lens=new LiquidLens(ctx);lens.setPrecomposedBackdrop(pre);lens.setAppearance(config);
    lens.setBackdrop(src,new RectF(0,0,W,H));
    Bitmap dest=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);
    Canvas canvas=new Canvas(dest);
    check(!canvas.isHardwareAccelerated(),"fallback test must not switch to runtime shader");
    lens.draw(canvas,TYPE_BOUNDS(),1,0,light,tx,ty);
    int[] pix=new int[W*H];dest.getPixels(pix,0,W,0,0,W,H);dest.recycle();lens.clearBackdrop();return pix;
  }
  static int rgb(int px,int ch){return (px>>(16-8*ch))&255;}
  static int diff(int[] a,int[] b){
    int max=0;
    for(int y=30;y<74;y++)for(int x=20;x<204;x++){
      int i=y*W+x;if((a[i]>>>24)<252||(b[i]>>>24)<252)continue;
      for(int c=0;c<3;c++)max=Math.max(max,Math.abs(rgb(a[i],c)-rgb(b[i],c)));
    }
    return max;
  }
  static Bitmap bar(int x,int width){
    Bitmap b=bitmap(0xff121212);
    for(int j=0;j<H;j++)for(int k=x;k<x+width;k++)b.setPixel(k,j,0xffeeeeee);
    return b;
  }
  static double[] moment(int[] image,int[] flat,boolean right){
    double[] m=new double[3],sum=new double[3];
    for(int x=right?112:20;x<(right?204:112);x++){
      int i=52*W+x;if((image[i]>>>24)<252)continue;
      for(int c=0;c<3;c++){
        int y=Math.max(0,rgb(image[i],c)-rgb(flat[i],c));m[c]+=x*y;sum[c]+=y;
      }
    }
    for(int c=0;c<3;c++){if(sum[c]<180)return null;m[c]/=sum[c];}
    return m;
  }
  static double luma(int p){
    double[] w={.2126,.7152,.0722};double l=0;
    for(int c=0;c<3;c++){
      double u=rgb(p,c)/255.;l+=w[c]*(u<=.04045?u/12.92:Math.pow((u+.055)/1.055,2.4));
    }
    return l;
  }
  static int modulation(int[] pixels){
    int lo=255,hi=0;for(int x=70;x<154;x++){
      int a=rgb(pixels[52*W+x],1);lo=Math.min(lo,a);hi=Math.max(hi,a);
    }return hi-lo;
  }
  /** Pixel assertions over the actual fallback paint, channel filters, ADD layer, inset
   * structural rim AND production diffusion prepass. Called from a tiny native test wrapper. */
  public static void nativeReadback(Context ctx){
    AppearancePrefs.Config liquid=AppearancePrefs.defaults(),frost=AppearancePrefs.preset(AppearancePrefs.Style.FROSTED),
       solid=AppearancePrefs.preset(AppearancePrefs.Style.SOLID);
    check(liquid.style==AppearancePrefs.Style.LIQUID&&liquid.transparency==84&&liquid.refraction==62&&liquid.prism==22,"default material");
    check(frost.transparency==64&&frost.refraction==40&&frost.prism==12&&solid.transparency==0&&solid.prism==0,"preset contract");
    AppearancePrefs.Config[] o={liquid.withPrism(0),liquid,liquid.withPrism(100)};
    Bitmap base=bitmap(0xff121212);
    int[][] bg=new int[3][];
    for(int k=0;k<3;k++)bg[k]=raster(ctx,base,o[k],true,0,0,false);
    int tiltMax=0,prismMax=0,hotspot=0;
    for(int color:new int[]{0xff121212,0xffe9e9e9,0xff234781})for(boolean light:new boolean[]{false,true}){
      Bitmap b=bitmap(color);
      int[] l=raster(ctx,b,o[2],true,-.85f,-.55f,light),r=raster(ctx,b,o[2],true,.85f,.55f,light);
      tiltMax=Math.max(tiltMax,diff(l,r));prismMax=Math.max(prismMax,diff(r,raster(ctx,b,o[0],true,.85f,.55f,light)));
      for(int y=30;y<38;y++)for(int x=56;x<169;x++)for(int c=0;c<3;c++)
          hotspot=Math.max(hotspot,Math.abs(rgb(r[W*y+x],c)-rgb(r[W*y+55],c)));
      b.recycle();
    }
    check(tiltMax<=3&&prismMax<=3&&hotspot<=4,"nonuniform lighting on uniform real Android fallback: "+tiltMax+"/"+prismMax+"/"+hotspot);
    // Per-channel meshes must not add source alpha three times. Test real
    // half-covered grey, including the high-contrast light base that exposes it.
    for(boolean light:new boolean[]{false,true}){
      Bitmap alpha=bitmap(0x80777777);
      int a=raster(ctx,alpha,o[0],true,0,0,light)[52*W+112];
      int b=raster(ctx,alpha,o[2],true,.8f,-.5f,light)[52*W+112];
      for(int c=0;c<3;c++){
          check(Math.abs(rgb(a,c)-rgb(b,c))<=2,"prism triples partial alpha "+Integer.toHexString(a)+" vs "+Integer.toHexString(b));
          int expected=(int)Math.round((119*.502+(light?242:21)*.498)*(1-7/255.)+(light?61:164)*(7/255.));
          check(Math.abs(rgb(b,c)-expected)<=3,"wrong partial-alpha composition: "+Integer.toHexString(b)+" expected "+expected);
      }
      alpha.recycle();
    }
    double best=0,normal=0,leftBest=0,zmax=0,green=0;int selected=0;
    for(int x=177;x<=193;x++){
      Bitmap right=bar(x,3),left=bar(W-x-3,3);
      double[][] a=new double[3][],b=new double[3][];boolean valid=true;
      for(int k=0;k<3;k++){a[k]=moment(raster(ctx,right,o[k],true,0,0,false),bg[k],true);
                            b[k]=moment(raster(ctx,left,o[k],true,0,0,false),bg[k],false);
                            valid&=a[k]!=null&&b[k]!=null;}
      right.recycle();left.recycle();if(!valid)continue;
      zmax=Math.max(zmax,Math.max(Math.abs(a[0][2]-a[0][0]),Math.abs(b[0][2]-b[0][0])));
      double f=a[2][2]-a[2][0],fl=b[2][2]-b[2][0];
      if(Math.min(Math.abs(f),Math.abs(fl))>Math.abs(best)){
          best=f;leftBest=fl;normal=a[1][2]-a[1][0];green=a[0][1];selected=x;}
    }
    check(zmax<.09 && best*leftBest<0 && Math.min(Math.abs(best),Math.abs(leftBest))>.12 && Math.abs(best)<5.5,"actual ADD/filter channel output isn't spectral "+zmax+" / "+best+" / "+leftBest);
    check(normal*best>0 && Math.abs(normal)>.015 && Math.abs(normal)<Math.abs(best)*.75,"default prism vs max "+normal+" / "+best);
    check(green-selected-1>4,"no refraction of real source pixels: "+selected+"→"+green);
    Bitmap feature=bar(108,8);
    int[] pic=raster(ctx,feature,liquid,true,0,0,false);
    double contrast=(luma(pic[52*W+112])+.05)/(luma(pic[52*W+145])+.05);
    check(contrast>8 && (pic[0]>>>24)==0 && (pic[52*W+112]>>>24)==255,"sampling/legibility "+contrast);
    Bitmap fine=bitmap(0xff121212);
    for(int y=0;y<H;y++)for(int x=0;x<W;x++)if((x/2&1)!=0)fine.setPixel(x,y,0xffeeeeee);
    int ml=modulation(raster(ctx,fine,liquid,false,0,0,false)),mf=modulation(raster(ctx,fine,frost,false,0,0,false)),
        ms=modulation(raster(ctx,fine,solid,false,0,0,false)),glyph=modulation(raster(ctx,fine,frost,true,0,0,false));
    check(ml>80 && mf<ml*.45 && ms==0 && glyph>80,"Frosted must diffuse background, not precomposited glyphs: "+ml+"/"+mf+"/"+ms+"/"+glyph);
    check(diff(raster(ctx,base,solid,false,0,0,false),raster(ctx,feature,solid,false,0,0,false))==0,"solid leaks source");
    base.recycle();fine.recycle();feature.recycle();
    System.out.printf("PASS real Android software Canvas: flat tilt/prism/lateral=%d/%d/%d; x%d→%.2f; zero/default/full R/B=%.3f/%.3f/%.3f px; mirror %.3fpx. Contrast %.2f:1; pattern modulation liquid/frosted/solid/sharp-glyph=%d/%d/%d/%d.%n",tiltMax,prismMax,hotspot,selected,green,zmax,normal,best,leftBest,contrast,ml,mf,ms,glyph);
  }
}
