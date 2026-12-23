package com.weeknotch.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import java.util.List;

/** Launcher-owned per-second countdown, with timetable changes handled by BellReceiver. */
public class WidgetProvider extends AppWidgetProvider {
    @Override public void onReceive(Context ctx,Intent i) {
        if (i!=null && (ctx.getPackageName()+".SCHEDULE_CHANGED").equals(i.getAction())) {
            // Applying edits or enabling reminders must not invent a bell.
            BellReceiver.sync(ctx,false);
        } else super.onReceive(ctx,i);
    }
    public static void refresh(Context ctx) { BellReceiver.sync(ctx,true); }
    @Override public void onUpdate(Context ctx,AppWidgetManager m,int[] ids) { refresh(ctx); }
    @Override public void onAppWidgetOptionsChanged(Context ctx,AppWidgetManager m,int id,Bundle options) { refresh(ctx); }
    @Override public void onEnabled(Context ctx) { refresh(ctx); }
    @Override public void onDisabled(Context ctx) { refresh(ctx); }
    @Override public void onDeleted(Context ctx,int[] ids) { refresh(ctx); }
    @Override public void onRestored(Context ctx,int[] oldIds,int[] newIds) { refresh(ctx); }

    static int[] ids(Context c,AppWidgetManager m,Class<?> provider) {
        return m.getAppWidgetIds(new ComponentName(c,provider));
    }
    static PendingIntent open(Context ctx) {
        Intent i=new Intent(Intent.ACTION_MAIN).setClass(ctx,MainActivity.class).addCategory(Intent.CATEGORY_LAUNCHER)
            .putExtra(LaunchFold.DIRECT,true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        return PendingIntent.getActivity(ctx,101,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static void render(Context ctx,AppWidgetManager wm,int[] compact,int[] wide,
                       List<ScheduleEngine.Lesson> lessons,ScheduleEngine.State state,WidgetText text) {
        if (compact.length+wide.length==0) return;
        String theme=ScheduleStore.theme(ctx);
        boolean systemLight=(ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)!=Configuration.UI_MODE_NIGHT_YES;
        boolean light="light".equals(theme)||("system".equals(theme)&&systemLight);
        long now=System.currentTimeMillis(),elapsed=SystemClock.elapsedRealtime();
        if (compact.length>0) wm.updateAppWidget(compact,view(ctx,false,light,text.make(lessons,state,false),now,elapsed));
        if (wide.length>0) wm.updateAppWidget(wide,view(ctx,true,light,text.make(lessons,state,true),now,elapsed));
    }
    private static RemoteViews view(Context ctx,boolean wide,boolean light,WidgetText.Cell[] cells,long wall,long elapsed) {
        RemoteViews v=new RemoteViews(ctx.getPackageName(),wide?R.layout.wn_agenda:R.layout.wn_compact);
        v.setInt(R.id.wn_root,"setBackgroundResource",light?R.drawable.wn_widget_bg_light:R.drawable.wn_widget_bg);
        v.setOnClickPendingIntent(R.id.wn_root,open(ctx));
        cell(v,false,cells[0],light,wall,elapsed);
        if (wide) {
            v.setInt(R.id.wn_divider,"setBackgroundColor",light?0xffd9d7da:0xff303030);
            cell(v,true,cells[1],light,wall,elapsed);
        }
        return v;
    }
    private static void cell(RemoteViews v,boolean right,WidgetText.Cell c,boolean light,long wall,long elapsed) {
        int label=right?R.id.wn_next_status:R.id.wn_status;
        int title=right?R.id.wn_next_title:R.id.wn_title;
        int stat=right?R.id.wn_next_static:R.id.wn_static;
        int timer=right?R.id.wn_next_timer:R.id.wn_timer;
        int note=right?R.id.wn_next_caption:R.id.wn_caption;
        int fg=light?0xff171619:0xfff3f3f3, muted=light?0xff565359:0xffb5b4b6;
        v.setTextViewText(label,c.label); v.setTextColor(label,muted);
        v.setTextViewText(title,c.subject); v.setTextColor(title,fg);
        v.setTextViewText(note,c.note); v.setTextColor(note,muted);
        v.setTextColor(stat,fg); v.setTextColor(timer,fg); v.setTextViewText(stat,c.still);
        v.setTextViewTextSize(stat,TypedValue.COMPLEX_UNIT_SP,c.still.length()>=7?21:right?24:27);
        boolean ticking=c.deadline>0;
        v.setChronometerCountDown(timer,true);
        v.setChronometer(timer,elapsed+(ticking?Math.max(0L,c.deadline-wall):0L),null,ticking);
        v.setViewVisibility(timer,ticking?View.VISIBLE:View.GONE);
        v.setViewVisibility(stat,ticking?View.GONE:View.VISIBLE);
    }
}
