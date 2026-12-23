package com.weeknotch.app;

/** Bounded, event-driven modes of the moving optical body; values are independent of frame rate.
 * Travel tension is nonnegative. Only an observed collision can inject compression energy. */
final class NavJelly {
    float strain,travelV,rock,rockV,impact,impactV,loading;
    int wall,latched;
    private static float clamp(float x,float a,float b){return Math.max(a,Math.min(b,x));}
    void clear(){strain=travelV=rock=rockV=impact=impactV=loading=0;wall=latched=0;}
    void begin(float x){latched=x<=0?-1:x>=3?1:0;}
    void kick(float distance){travelV=Math.min(2f,travelV+.45f+.32f*Math.min(2.5f,Math.abs(distance)));}
    /** A boundary is a physical stop, not the nearest tab/half-slot. A small re-arming
     * distance rejects fingertip jitter at a held stop. Outward pressure cannot re-fire it. */
    boolean contact(float before,float after,float signedSpeed){
        if(latched<0&&after>.073f || latched>0&&after<2.927f)latched=0;
        int side=after<=0&&before>0?-1:after>=3&&before<3?1:0;
        if(side==0||side==latched)return false;
        latched=side;float incoming=side*signedSpeed;
        float energy=clamp((incoming-1.10f)/9.3f,0,1);
        if(energy<=0)return false;
        // Transfer measured incoming velocity into an underdamped width mode.
        // On a very quick reversal leftover compression must not amplify a new wall.
        if(wall!=0&&side!=wall){impact*=.22f;impactV*=.12f;loading=0;}
        // Some momentum arrives at the leading contact immediately; the trailing
        // mass transfers the rest over ~48ms. A fast stop therefore has a measurable
        // 85–100ms squeeze and a single small recovery, rather than a sharp scale pulse.
        float impulse=8.25f*energy;wall=side;
        impactV=clamp(Math.min(0,impactV)-.17f*impulse,-6.8f,0);
        loading=Math.min(7.5f,loading+.83f*impulse);
        travelV=Math.min(0,travelV);
        rockV=clamp(rockV+side*(1.9f*energy),-14f,14f);return true;
    }
    boolean advance(float elapsed,float velocity,boolean parkedAtWall){return advance(elapsed,velocity,parkedAtWall,elapsed);}
    boolean advance(float elapsed,float velocity,boolean parkedAtWall,float postContactElapsed){
        float drive=parkedAtWall?0:clamp(velocity*.12f,-1,1);
        float material=.095f*Math.abs(drive),time=clamp(elapsed,.0001f,.075f);
        while(time>0){float h=Math.min(time,1f/240);time-=h;
            travelV+=((material-strain)*670f-travelV*22f)*h;strain+=travelV*h;
            if(strain>.115f){strain=.115f;travelV=Math.min(0,travelV);}
            if(strain<0){strain=0;travelV=Math.max(0,travelV);}
            rockV+=((drive-rock)*495f-rockV*17f)*h;rock+=rockV*h;
            if(rock<-1.08f){rock=-1.08f;rockV=Math.max(0,rockV);}else if(rock>1.08f){rock=1.08f;rockV=Math.min(0,rockV);}
        }
        // Never charge a new contact mode for time BEFORE that physical event. On
        // a missed display frame its first sample must still start at the incoming shape.
        time=clamp(postContactElapsed,0,.075f);
        while(time>0&&(impactV!=0||impact!=0||loading!=0)){
            float h=Math.min(time,1f/240);time-=h;
            float transfer=loading*(1-(float)Math.exp(-h/.048f));loading-=transfer;impactV-=transfer;
            impactV+=(-impact*390f-impactV*18.75f)*h;impact+=impactV*h;
            if(impact<-.18f){impact=-.18f;impactV=Math.max(0,impactV);}else if(impact>.058f){impact=.058f;impactV=Math.min(0,impactV);}
        }
        if(material<.00015f&&strain<.00025f&&Math.abs(travelV)<.007f)strain=travelV=0;
        if(Math.abs(drive)<.002f&&Math.abs(rock)<.001f&&Math.abs(rockV)<.018f)rock=rockV=0;
        if(loading<.001f&&Math.abs(impact)<.00025f&&Math.abs(impactV)<.007f){impact=impactV=loading=0;wall=0;}
        return strain!=0||travelV!=0||rock!=0||rockV!=0||impact!=0||impactV!=0||loading!=0;
    }
}
