package com.weeknotch.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Matrix;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.animation.Transformation;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.time.Duration;
import org.junit.*;
import static org.junit.Assert.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowChoreographer;

/** Real planner window/input and view animator, including cancellation and the no-motion setting. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={32,35},qualifiers="en-w390dp-h844dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PlannerMotionTest {
    SubjectPlannerFlowTest app;
    float oldScale;Method scale;
    @Before public void init() throws Exception {
        oldScale=ValueAnimator.getDurationScale();
        scale=ValueAnimator.class.getDeclaredMethod("setDurationScale",float.class);scale.setAccessible(true);
    }
    void launch(boolean enabled)throws Exception{
        scale.invoke(null,enabled?1f:0f);assertEquals(enabled,MainActivity.animations());
        Context c=RuntimeEnvironment.getApplication();SubjectStore.upsert(c,new SubjectStore.Subject("math","Algebra","204",45,2));
        ArrayList<ScheduleEngine.Lesson> rows=new ArrayList<>();for(int d=1;d<=5;d++)rows.add(new ScheduleEngine.Lesson("l"+d,d,480,525,"Algebra","204","math"));ScheduleStore.save(c,rows);
        app=new SubjectPlannerFlowTest();app.app=c;app.launch();app.go(1);app.tap(app.tag("week-plan"));app.tap(app.tag("planner-day-1"));idle(270);
        ShadowChoreographer.setPaused(true);ShadowChoreographer.setFrameDelay(Duration.ofMillis(16));
    }
    @After public void close()throws Exception{if(app!=null)app.close();scale.invoke(null,oldScale);ShadowChoreographer.setPaused(false);}
    static void idle(int ms){SubjectPlannerFlowTest.idle(ms);}
    View tag(String id){return app.tag(id);}View scene(){return tag("planner-scene");}
    /** Use the real target in the window, but don't wait out a 170ms transition before observing it. */
    void quick(String id){
        View v=tag(id);int[] p=SubjectPlannerFlowTest.loc(v);
        float x=p[0]+v.getWidth()*.5f,y=p[1]+v.getHeight()*.5f;
        app.point(MotionEvent.ACTION_DOWN,x,y);idle(18);app.point(MotionEvent.ACTION_UP,x,y);idle(35); // allow the first native traversal to bind ListView children
    }
    void finalPose(View v){assertEquals(1f,v.getAlpha(),.001f);assertEquals(0f,v.getTranslationX(),.01f);assertEquals(0f,v.getTranslationY(),.01f);}
    void windowTrack(boolean entering,int res,int ms){
        Animation anim=AnimationUtils.loadAnimation(app.a,res);assertEquals(ms,anim.computeDurationHint());
        anim.initialize(390,844,390,844);anim.setStartTime(0L);
        Transformation start=new Transformation(),end=new Transformation();
        anim.getTransformation(0,start);anim.getTransformation(ms,end);
        float[] first=new float[9],last=new float[9];start.getMatrix().getValues(first);end.getMatrix().getValues(last);
        assertEquals(1f,first[Matrix.MSCALE_X],.001f);assertEquals(1f,last[Matrix.MSCALE_Y],.001f);
        assertEquals(entering?844f*.009f:0f,first[Matrix.MTRANS_Y],.02f);assertEquals(entering?0f:844f*.007f,last[Matrix.MTRANS_Y],.02f);
        assertEquals(entering?.45f:1f,start.getAlpha(),.01f);assertEquals(entering?1f:0f,end.getAlpha(),.01f);
    }
    @Test public void actualWindowTransitionsAndRapidNavigation() throws Exception {
        launch(true);
        int theme=app.window().getAttributes().windowAnimations;assertEquals(R.style.WeekPlannerMotion,theme);
        TypedArray windows=app.a.obtainStyledAttributes(theme,new int[]{android.R.attr.windowEnterAnimation,android.R.attr.windowExitAnimation});
        try{windowTrack(true,windows.getResourceId(0,0),180);windowTrack(false,windows.getResourceId(1,0),148);}finally{windows.recycle();}
        View old=scene();quick("planner-day-2");View two=scene();assertNotSame(old,two);
        assertTrue("the new day can be touched from the first frame",tag("planner-day-2").isSelected()&&tag("planner-lesson-l2").isClickable());
        assertNull("old list is not an input/accessibility subtree",app.decor().findViewWithTag("planner-lesson-l1"));
        assertTrue("day enters from the appropriate edge",two.getTranslationX()>0&&two.getTranslationX()<=app.a.dp(8));
        float low=two.getAlpha();assertTrue(low>=.53f&&low<1);idle(48);assertTrue("real animator advances on elapsed frames",two.getAlpha()>low&&two.getAlpha()<=1);
        quick("planner-day-1");View one=scene();assertTrue("reverse direction",one.getTranslationX()<0);
        idle(250);finalPose(one);assertNull("prior day detached after cancellation and settle",two.getParent());
        quick("planner-add");View add=scene();assertTrue("forward enters on y, not a row resize",add.getTranslationY()>0&&add.getTranslationX()==0);
        assertTrue(tag("planner-subject-math").isClickable());idle(260);finalPose(add);
        quick("planner-day-4");assertSame("multiselect changes only the checked state",add,scene());finalPose(add);
        quick("planner-back");View back=scene();assertTrue(back.getTranslationY()<0);idle(260);finalPose(back);
        quick("planner-lesson-l1");View edit=scene();assertTrue(edit.getTranslationY()>0);idle(260);finalPose(edit);
        app.edit("planner-room","215");assertSame("typing never restarts a scene animation",edit,scene());finalPose(edit);
        app.a.planner.refresh();View refreshed=scene();finalPose(refreshed);idle(1050);
        assertSame("timer tick never crossfades a planner page",refreshed,scene());finalPose(refreshed);
        quick("planner-save");View saved=scene();assertTrue("successful commit returns with a back transition",saved.getTranslationY()<0);
        assertEquals("215",ScheduleStore.load(app.a).get(0).room);quick("planner-done");assertNull("compositor exit does not postpone dismissal/input",app.top());
        System.out.println("Planner API "+Build.VERSION.SDK_INT+": window enter/exit, rapid day reversal, stage navigation, live state, ordinary refresh and timer passed");
    }
    @Test public void reducedMotionHasNoIntermediateViews() throws Exception {
        launch(false);assertEquals(0,app.window().getAttributes().windowAnimations);
        View first=scene();quick("planner-day-2");assertNull(first.getParent());finalPose(scene());assertNotNull(tag("planner-lesson-l2"));
        quick("planner-add");finalPose(scene());assertTrue(tag("planner-subject-math").isClickable());
        quick("planner-back");finalPose(scene());quick("planner-lesson-l2");finalPose(scene());
        quick("planner-back");finalPose(scene());quick("planner-done");assertNull(app.top());
    }
}
