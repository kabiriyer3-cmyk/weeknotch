package com.weeknotch.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * The five dock controls have their own original rounded vectors. The generic
 * icons used in forms, menus and pages remain the established Phosphor set
 * (see assets/licenses). All filled navigation details are actual cutouts.
 */
final class WIcon extends View {
    final String name;
    int color;
    final float size;
    private final Drawable normal,selected;
    private final float density;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tick=new Path();
    private boolean filled;
    private int normalInk;

    WIcon(Context c,String name,int color,float size){
        super(c);
        this.name=name;this.color=color;this.size=size;density=getResources().getDisplayMetrics().density;
        int n=0,f=0;boolean small=size<=18;
        // Small inline signs get the bolder optical cut, so they do not
        // collapse to hairlines on a 1x display. Hit targets are owned by rows.
        switch(name){
            // Deliberately separate: changing a tab symbol must not silently
            // restyle a similarly named symbol in another Android surface.
            case "dock-clock":n=R.drawable.wn_dock_clock;f=R.drawable.wn_dock_clock_fill;break;
            case "dock-week":n=R.drawable.wn_dock_week;f=R.drawable.wn_dock_week_fill;break;
            case "dock-book":n=R.drawable.wn_dock_book;f=R.drawable.wn_dock_book_fill;break;
            case "dock-gear":n=R.drawable.wn_dock_gear;f=R.drawable.wn_dock_gear_fill;break;
            case "dock-add":n=R.drawable.wn_dock_add;break;
            case "clock":n=R.drawable.wn_ph_clock;f=R.drawable.wn_ph_clock_fill;break;
            case "cal":n=R.drawable.wn_ph_calendar;f=R.drawable.wn_ph_calendar_fill;break;
            case "list":n=R.drawable.wn_ph_notebook;f=R.drawable.wn_ph_notebook_fill;break;
            case "settings":n=R.drawable.wn_ph_gear;f=R.drawable.wn_ph_gear_fill;break;
            case "addtable":n=R.drawable.wn_ph_calendar_plus;break;
            case "compose":n=R.drawable.wn_ph_edit;break;
            case "plus":n=small?R.drawable.wn_ph_plus_bold:R.drawable.wn_ph_plus;break;
            case "left":n=small?R.drawable.wn_ph_left_bold:R.drawable.wn_ph_left;break;
            case "right":n=small?R.drawable.wn_ph_right_bold:R.drawable.wn_ph_right;break;
            case "both":n=small?R.drawable.wn_ph_both_bold:R.drawable.wn_ph_both;break;
            case "dots":n=size<=22?R.drawable.wn_ph_dots_bold:R.drawable.wn_ph_dots;break;
            case "check":n=small?R.drawable.wn_ph_check_bold:R.drawable.wn_ph_check;break;
            case "mark":n=R.drawable.wn_widget_mark;break;
        }
        normal=art(c,n,color);selected=art(c,f,Color.WHITE);normalInk=color;
        tick.moveTo(7,12);tick.lineTo(10.5f,15.5f);tick.lineTo(17.5f,8.5f);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    private static Drawable art(Context c,int id,int tint){
        if(id==0)return null;Drawable v=c.getDrawable(id).mutate();v.setTint(tint);return v;
    }
    void setFilled(boolean yes){if(filled!=yes){filled=yes;invalidate();}}
    @Override protected void onDraw(Canvas c){
        int side=Math.round(Math.min(Math.min(getWidth(),getHeight()),size*density));if(side<1)return;
        int save=c.save();c.translate((getWidth()-side)*.5f,(getHeight()-side)*.5f);
        Drawable v=filled&&selected!=null?selected:normal;
        if(v!=null){
            if(v==normal&&color!=normalInk){normalInk=color;v.setTint(color);}
            if(v.getBounds().width()!=side||v.getBounds().height()!=side)v.setBounds(0,0,side,side);
            v.draw(c);
        }else{
            // Timetable status markers use their subject's own hue and a
            // separate contour per state, not the navigation's white ink.
            c.scale(side/24f,side/24f);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.75f);
            switch(name){
                case "done":p.setStyle(Paint.Style.FILL);c.drawCircle(12,12,9.3f,p);
                    p.setColor(0xffa4a4a4);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawPath(tick,p);break;
                case "now":p.setStrokeWidth(2);c.drawCircle(12,12,7.5f,p);p.setStyle(Paint.Style.FILL);c.drawCircle(12,12,3.7f,p);break;
                case "pause":c.drawLine(9,6.5f,9,17.5f,p);c.drawLine(15,6.5f,15,17.5f,p);break;
                case "next":c.drawCircle(12,12,7,p);break;
            }
        }
        c.restoreToCount(save);
    }
}
