package com.weeknotch.app;

/** Compare frame rates and key poses on a host JVM, independently of rendering. */
public final class FoldMotionTest {
    private static void require(boolean ok) {
        if(!ok) throw new AssertionError("Unexpected Fold timing or geometry");
    }
    private static void near(float a, float b) { require(Math.abs(a-b)<.0001f); }
    public static void main(String[] args) {
        FoldMotion f=new FoldMotion();
        f.sample(0);near(f.leaves[0].sy,.056f);near(f.leaves[1].alpha,0);near(f.leaves[2].alpha,0);
        f.sample(285);require(f.leaves[1].alpha>0 && f.leaves[2].alpha==0);
        f.sample(490);require(f.leaves[1].x>0 && f.leaves[2].x<0);
        for(int ms=0;ms<=FoldMotion.DURATION_MS;ms++){
            f.sample(ms);
            require(f.opacity>=0 && f.opacity<=1 && f.scale>0);
            for(int i=0;i<3;i++){
                FoldMotion.Leaf l=f.leaves[i];FoldMotion.Plane p=f.planes[i];
                require(l.alpha>=0 && l.alpha<=1 && l.sy>0 && l.sx>0 && p.alpha>=0 && p.alpha<=1);
                if(ms>=860){near(l.x,0);near(l.y,0);near(l.sx,1);near(l.sy,1);near(l.alpha,1);}
            }
            if(ms<=1040){
                near(f.opacity,1);
                near(f.planes[0].y,.02f-.18f*(f.leaves[0].sy-.056f)/.944f);
                near(f.planes[1].y,.29f-.138f*(1-f.leaves[1].x/27));
                near(f.planes[2].y,.43f-.154f*(1+f.leaves[2].x/18));
            }
        }
        near(f.opacity,0);
        for(int hz:new int[]{30,60,90,120,144}){
            for(int i=0;i<hz;i++)f.sample(i*1000f/hz);
            f.sample(710);near(f.glint,3);near(f.leaves[0].sx,1);
        }
        System.out.println("Fold motion OK");
    }
}
