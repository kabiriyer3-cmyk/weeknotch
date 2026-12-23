package com.weeknotch.app;

import android.graphics.*;

/** A bounded, reusable diffuse sample of the actual background. Only recomputed
 * when that cropped background changes, never on a lens animation frame. */
final class GlassDiffusion {
    private final Paint sampler=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect dst=new Rect();
    private Bitmap out;private Canvas canvas;private int[] a,b;
    Bitmap make(Bitmap source,float pixelsPerDp) {
        float block=Math.max(2,2.4f*pixelsPerDp);
        int w=Math.max(1,(int)Math.ceil(source.getWidth()/block)),h=Math.max(1,(int)Math.ceil(source.getHeight()/block));
        if(out==null||out.getWidth()!=w||out.getHeight()!=h) {
            out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);canvas=new Canvas(out);a=new int[w*h];b=new int[w*h];dst.set(0,0,w,h);
        }
        out.eraseColor(0);canvas.drawBitmap(source,null,dst,sampler);out.getPixels(a,0,w,0,0,w,h);
        pass(a,b,w,h,true);pass(b,a,w,h,false);out.setPixels(a,0,w,0,0,w,h);
        return out;
    }
    private static void pass(int[] src,int[] dst,int w,int h,boolean horizontal){
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int aa=0,rr=0,gg=0,bb=0;
            for(int i=-2;i<=2;i++){int j=horizontal?y*w+Math.max(0,Math.min(w-1,x+i)):Math.max(0,Math.min(h-1,y+i))*w+x;
                int c=src[j],alpha=(c>>>24)*(3-Math.abs(i));aa+=alpha;
                rr+=((c>>16)&255)*alpha;gg+=((c>>8)&255)*alpha;bb+=(c&255)*alpha;}
            dst[y*w+x]=aa==0?0:((aa+4)/9<<24)|((rr+aa/2)/aa<<16)|((gg+aa/2)/aa<<8)|(bb+aa/2)/aa;
        }
    }
}
