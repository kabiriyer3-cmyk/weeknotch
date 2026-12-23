package com.weeknotch.app;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.time.ZonedDateTime;
import java.util.List;

/** No network, foreground service, or wake lock. Exact timing is an optional system grant. */
public final class BellReceiver extends BroadcastReceiver {
    private static final String EDGE=".TIMETABLE_EDGE",VISUAL=".WIDGET_EDGE",INSURANCE=".BELL_BACKUP";
    private static final String PREF="weeknotch_widget_clock", ARMED="armed", LAST="notified";
    static final String CHANNEL="school_bells_v1";
    private static final int NOTICE=806;
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static Runnable whileAlive;
    private static BroadcastReceiver screenWake;

    @Override public void onReceive(Context ctx,Intent i) {
        String action=i==null?"":i.getAction(), owner=ctx.getPackageName();
        // Reboot/time-zone/locale/access changes must never replay old notifications.
        sync(ctx,(owner+EDGE).equals(action)||(owner+VISUAL).equals(action)||(owner+INSURANCE).equals(action));
    }
    static void sync(Context original,boolean mayRing) {
        final Context ctx=original.getApplicationContext();
        if (Looper.myLooper()!=Looper.getMainLooper()) { MAIN.post(()->sync(ctx,mayRing));return; }
        AppWidgetManager wm=AppWidgetManager.getInstance(ctx);
        int[] small=WidgetProvider.ids(ctx,wm,WidgetProvider.class), wide=WidgetProvider.ids(ctx,wm,AgendaWidgetProvider.class);
        boolean widgets=small.length+wide.length>0;
        SharedPreferences p=ctx.getSharedPreferences(PREF,Context.MODE_PRIVATE);
        boolean on=ScheduleStore.bellsEnabled(ctx);
        WidgetText text=new WidgetText("ru".equals(ScheduleStore.language(ctx)),ScheduleStore.is24Hour(ctx));
        NotificationManager nm=ctx.getSystemService(NotificationManager.class);
        boolean bells=on&&usableNotifications(ctx,nm,text);
        if (!on&&nm!=null) nm.cancel(NOTICE);
        if (!widgets&&!bells) { plan(ctx,p,WidgetTiming.NONE,WidgetTiming.NONE);return; }
        ZonedDateTime now=ZonedDateTime.now();
        List<ScheduleEngine.Lesson> lessons=ScheduleStore.load(ctx);
        ScheduleEngine.State state=ScheduleEngine.state(lessons,now);
        long due=p.getLong(ARMED,WidgetTiming.NONE);
        if (mayRing && bells && due!=p.getLong(LAST,WidgetTiming.NONE)) {
            WidgetTiming.Edge edge=WidgetTiming.edgeAt(lessons,due,now);
            if (edge!=null && postBell(ctx,nm,text,edge,state,now,due)) p.edit().putLong(LAST,due).apply();
        }
        WidgetProvider.render(ctx,wm,small,wide,lessons,state,text);
        long next=WidgetTiming.next(state,now,widgets);
        long nextBell=bells?WidgetTiming.next(state,now,false):WidgetTiming.NONE;
        plan(ctx,p,next,nextBell);
    }
    private static boolean usableNotifications(Context ctx,NotificationManager nm,WidgetText text) {
        if (nm==null||!nm.areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT>=33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) return false;
        NotificationChannel c=new NotificationChannel(CHANNEL,text.t("School bells","Школьные звонки"),NotificationManager.IMPORTANCE_DEFAULT);
        c.setDescription(text.t("Start and end of your scheduled lessons.","Начало и конец уроков в твоём расписании."));
        nm.createNotificationChannel(c); // Keeps existing system-selected channel settings.
        c=nm.getNotificationChannel(CHANNEL);
        return c!=null&&c.getImportance()!=NotificationManager.IMPORTANCE_NONE;
    }
    private static boolean postBell(Context ctx,NotificationManager nm,WidgetText text,WidgetTiming.Edge edge,
                                    ScheduleEngine.State state,ZonedDateTime now,long due) {
        String title=(edge.starts?text.t("Class starts: ","Начало урока: "):text.t("Class finished: ","Урок окончен: "))+edge.lesson.title;
        String body;
        if (edge.starts) {
            body=text.time(edge.lesson.start)+"–"+text.time(edge.lesson.end);
            if (edge.lesson.room!=null&&!edge.lesson.room.isEmpty()) body+=" · "+edge.lesson.room;
        } else if (state.nextAt!=null && state.next!=null && state.nextAt.toLocalDate().equals(now.toLocalDate())) {
            body=text.t("Next: ","Далее: ")+state.next.title+" · "+text.time(state.nextAt);
        } else body=text.t("No more lessons today.","На сегодня уроки закончились.");
        Notification n=new Notification.Builder(ctx,CHANNEL).setSmallIcon(R.drawable.wn_bell_icon).setColor(0xff70a8ff)
            .setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body))
            .setCategory(Notification.CATEGORY_EVENT).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(WidgetProvider.open(ctx)).setAutoCancel(true).setWhen(due).setShowWhen(true)
            .setTimeoutAfter(5*60_000L).build();
        try { nm.notify(NOTICE,n);return true; } catch(SecurityException ignored) {return false;}
    }
    private static PendingIntent operation(Context ctx,boolean bell,int flags) {
        return PendingIntent.getBroadcast(ctx,bell?807:808,new Intent(ctx,BellReceiver.class)
                .setAction(ctx.getPackageName()+(bell?EDGE:VISUAL)),flags|PendingIntent.FLAG_IMMUTABLE);
    }
    private static void plan(Context ctx,SharedPreferences p,long next,long nextBell) {
        AlarmManager am=ctx.getSystemService(AlarmManager.class);
        if (whileAlive!=null) {MAIN.removeCallbacks(whileAlive);whileAlive=null;}
        if (p.getLong(ARMED,WidgetTiming.NONE)!=nextBell) p.edit().putLong(ARMED,nextBell).apply();
        keepScreenRefresh(ctx,next>0);
        // Keep real bell independent of any earlier non-waking decorative 08:00/16:00 edge.
        arm(ctx,am,nextBell,true);
        arm(ctx,am,next==nextBell?WidgetTiming.NONE:next,false);
        armBackup(ctx,am,nextBell);
        if (next<=0) return;
        // A cheap precise boundary while our app process is still alive and awake.
        whileAlive=()->sync(ctx,true);
        MAIN.postDelayed(whileAlive,Math.max(1L,next-System.currentTimeMillis()+30L));
    }
    private static void arm(Context ctx,AlarmManager am,long due,boolean wakeForBell) {
        if (due<=0) {
            PendingIntent old=operation(ctx,wakeForBell,PendingIntent.FLAG_NO_CREATE);
            if (old!=null) {if(am!=null) am.cancel(old);old.cancel();}return;
        }
        if (am==null) return;
        PendingIntent op=operation(ctx,wakeForBell,PendingIntent.FLAG_UPDATE_CURRENT);
        int type=wakeForBell?AlarmManager.RTC_WAKEUP:AlarmManager.RTC;
        if (Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms()) {
            try {
                if(wakeForBell) am.setExactAndAllowWhileIdle(type,due,op); else am.setExact(type,due,op);return;
            } catch(SecurityException ignored) { /* revoked or OEM restricted; use regular alarm */ }
        }
        if(wakeForBell) am.setAndAllowWhileIdle(type,due,op); else am.set(type,due,op);
    }
    private static void armBackup(Context ctx,AlarmManager am,long due) {
        if (am==null||Build.VERSION.SDK_INT<31) return;
        Intent intent=new Intent(ctx,BellReceiver.class).setAction(ctx.getPackageName()+INSURANCE);
        boolean needed=due>0&&am.canScheduleExactAlarms();
        int flags=PendingIntent.FLAG_IMMUTABLE|(needed?PendingIntent.FLAG_UPDATE_CURRENT:PendingIntent.FLAG_NO_CREATE);
        PendingIntent op=PendingIntent.getBroadcast(ctx,809,intent,flags);
        if (needed) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due+2_000L,op);
        else if(op!=null){am.cancel(op);op.cancel();}
    }
    private static void keepScreenRefresh(Context ctx,boolean wanted) {
        if(wanted&&screenWake==null) {
            screenWake=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){sync(c,true);}};
            IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_USER_PRESENT);
            if(Build.VERSION.SDK_INT>=33) ctx.registerReceiver(screenWake,f,Context.RECEIVER_NOT_EXPORTED);
            else ctx.registerReceiver(screenWake,f);
        } else if(!wanted&&screenWake!=null) {ctx.unregisterReceiver(screenWake);screenWake=null;}
    }
}
