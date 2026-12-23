package com.weeknotch.app;

/** Frame-rate-independent scalar spring evaluated in slot widths, not pixels. */
final class RailSpring {
    float x,v,p,pv,target,pressure; boolean held,direct;
    private static float clamp(float x,float low,float high){return Math.max(low,Math.min(x,high));}
    void snap(float z){target=x=z;v=0;pressure=p=0;pv=0;held=false;direct=false;}
    void follow(float z,float dt){float old=target;target=x=z;held=true;direct=true;pressure=1;
        float velocity=clamp((z-old)/clamp(dt,1f/240,.075f),-22,22);v=v*.22f+velocity*.78f;}
    void aim(float z,boolean pressing){if(!pressing&&direct)v=clamp(v,-4.5f,4.5f);direct=false;target=z;held=pressing;pressure=pressing?1:0;}
    void settle(float z){aim(z,false);}
    void reduced(){x=target;v=0;p=0;pv=0;}
    boolean advance(float elapsed){
        float dt=clamp(elapsed,.0001f,.075f);
        while(dt>0){float h=Math.min(dt,1f/240);dt-=h;
            if(direct){x=target;v*=(float)Math.exp(-16*h);}else{float k=held?4700:470,damp=held?94:34;v+=((target-x)*k-v*damp)*h;x+=v*h;}
            pv+=((pressure-p)*680-pv*40)*h;p+=pv*h;}
        if(Math.abs(x-target)<.0008&&Math.abs(v)<.012){x=target;v=0;}if(Math.abs(p-pressure)<.003&&Math.abs(pv)<.02){p=pressure;pv=0;}
        return v!=0||x!=target||pv!=0||p!=pressure;
    }
    static float soft(float raw,int last){if(raw<0)return -.11f*(float)Math.tanh(-raw/.24f);if(raw>last)return last+.11f*(float)Math.tanh((raw-last)/.24f);return raw;}
    static int pick(float raw,int last){return Math.min(last,Math.max(0,Math.round(raw)));}
}

