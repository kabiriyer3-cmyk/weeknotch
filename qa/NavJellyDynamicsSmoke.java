package com.weeknotch.app;
/** Plain JVM checks for contact gating, opposing motion and damping. Android PixelCopy tests
 * in qa/android/DockCollisionTest.java additionally measure the real silhouette and controls. */
public final class NavJellyDynamicsSmoke {
 private static void ok(boolean v,String s){if(!v)throw new AssertionError(s);}
 private static float[] impulse(int hz,int side,float v){
  NavJelly j=new NavJelly();j.begin(1.5f);j.contact(side<0?.08f:2.92f,side<0?0:3,side*v);
  float min=0,after=0,peak=0;boolean done=false;
  for(int i=1;i<=2*hz;i++){
   // The finger keeps pushing the same wall. No repeated energy should enter.
   if(i%3==0)j.contact(side<0?0:3,side<0?-.2f:3.2f,side*22f);
   boolean active=j.advance(1f/hz,0,true);
   if(j.impact<min){min=j.impact;peak=i/(float)hz;}
   if(i/(float)hz>.17f)after=Math.max(after,j.impact);
   if(!active)done=true;
  }
  ok(done&&j.impact==0&&j.impactV==0&&j.rock==0&&j.loading==0,"perpetual wall oscillator");
  return new float[]{min,after,peak};
 }
 public static void main(String[] args){
  float[] ref=impulse(120,1,16),left=impulse(120,-1,16);
  ok(ref[0]<-.14f&&ref[0]>-.19f && ref[1]>.010f&&ref[1]<.04f,"fast impact and modest rebound");
  ok(ref[2]>=.075f&&ref[2]<=.12f,"squeeze time");
  for(int hz:new int[]{30,60,90,120,144})for(int side:new int[]{-1,1}){
   float[] v=impulse(hz,side,16);ok(Math.abs(v[0]-ref[0])<.006f&&Math.abs(v[1]-ref[1])<.004f,"frame-rate dependent compression");
  }
  ok(left[0]==ref[0]&&left[1]==ref[1],"asymmetric mirrors");ok(impulse(120,-1,.6f)[0]==0,"slow drift triggers a crash");
  ok(impulse(120,1,5)[0]>ref[0]*.6f,"mid-speed more violent than a fast impact");
  NavJelly stalled=new NavJelly(),fresh=new NavJelly();stalled.contact(2.94f,3,16);fresh.contact(2.94f,3,16);
  stalled.advance(.075f,0,true,.002f);fresh.advance(.002f,0,true);
  ok(Math.abs(stalled.impact-fresh.impact)<1e-6f&&Math.abs(stalled.impact)<.006f,"first contact was charged for time before the collision");
  NavJelly j=new NavJelly();j.begin(1);float old=1;
  for(int i=1;i<=24;i++){float pos=1+i*1.999f/24;j.contact(old,pos,16);j.advance(.0083333f,16,false);old=pos;ok(j.impact==0,"anticipatory compression before contact");}
  ok(j.rock>.64f&&j.strain>.05f,"travel mode failed");for(int i=0;i<36;i++)j.advance(1/120f,-16,false);
  ok(j.rock<-.6f,"trailing shoulder failed to reverse");j.clear();ok(j.strain==0&&j.rock==0&&j.impact==0,"reduce motion cleared modes");
  System.out.printf(java.util.Locale.US,"PASS slow/fast, two terminals, no pretrigger/repeated impact, signed rocking, sleep, 30–144Hz: fast peak %.2f%% at %.0fms, rebound %.2f%%.%n",ref[0]*100,ref[2]*1000,ref[1]*100);
 }
}
