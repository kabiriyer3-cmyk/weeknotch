package com.weeknotch.app;

import java.time.*;
import java.util.*;

public final class WidgetChecks {
    static int checks;
    static final ZoneId zone=ZoneId.of("Europe/Paris");
    static ZonedDateTime dt(int day,int hour,int minute) {
        return ZonedDateTime.of(2026,12,day,hour,minute,0,0,zone);
    }
    static void same(Object a,Object b){++checks;if(!Objects.equals(a,b))throw new AssertionError(a+" != "+b);}
    static void time(long t,ZonedDateTime expect){same(t,WidgetTiming.millis(expect));}
    static ScheduleEngine.Lesson l(String title,int day,int start,int end){return new ScheduleEngine.Lesson("id_"+title,day,start,end,title,"201");}
    static WidgetTiming.Edge edge(List<ScheduleEngine.Lesson> l,ZonedDateTime due,ZonedDateTime seen){
        return WidgetTiming.edgeAt(l,WidgetTiming.millis(due),seen);
    }
    public static void main(String[] args) {
        ScheduleEngine.Lesson math=l("Mathematics",1,540,585),physics=l("Physics",1,600,645),
                music=l("Music",1,645,675),art=l("Art",5,940,960);
        List<ScheduleEngine.Lesson> lessons=Arrays.asList(math,physics,music,art),empty=Collections.emptyList();
        ZonedDateTime mon=dt(21,8,0),fri=dt(25,15,59),sat=dt(26,12,0);
        ScheduleEngine.State s=ScheduleEngine.state(lessons,mon.minusMinutes(15));
        time(WidgetTiming.next(s,mon.minusMinutes(15),true),mon);
        time(WidgetTiming.next(s,mon.minusMinutes(15),false),dt(21,9,0));
        s=ScheduleEngine.state(lessons,dt(21,9,44).plusSeconds(59));
        time(WidgetTiming.next(s,dt(21,9,44).plusSeconds(59),true),dt(21,9,45));
        s=ScheduleEngine.state(lessons,dt(21,11,15));
        time(WidgetTiming.next(s,dt(21,11,15),true),dt(21,16,0));
        time(WidgetTiming.next(s,dt(21,11,15),false),dt(25,15,40));
        s=ScheduleEngine.state(lessons,sat);
        time(WidgetTiming.next(s,sat,true),dt(28,8,0));
        time(WidgetTiming.next(s,sat,false),dt(28,9,0));
        time(WidgetTiming.next(ScheduleEngine.state(lessons,fri),fri,true),dt(25,16,0));
        same(WidgetTiming.next(ScheduleEngine.state(empty,sat),sat,true),-1L);
        same(edge(lessons,dt(21,9,45),dt(21,9,46).plusSeconds(30)).starts,false);
        same(edge(lessons,dt(21,9,45),dt(21,9,46).plusSeconds(31)),null);
        same(edge(lessons,dt(21,9,45),dt(21,9,44)),null);
        same(edge(lessons,dt(21,10,45),dt(21,10,45)).lesson,music);
        same(edge(lessons,dt(21,10,45),dt(21,10,45)).starts,true);
        same(edge(lessons,dt(25,16,0),dt(25,16,0).plusSeconds(59)).lesson,art);
        same(edge(lessons,dt(25,16,0),dt(25,16,1)),null);
        same(edge(empty,dt(21,9,0),dt(21,9,0)),null);
        same(edge(lessons,dt(21,9,0).plusNanos(1000000),dt(21,9,0).plusSeconds(2)),null);
        same(edge(lessons,sat,sat),null);

        WidgetText en=new WidgetText(false,true),ru=new WidgetText(true,true),am=new WidgetText(false,false);
        same(ru.time(480),"08:00");same(am.time(940),"3:40 PM");
        s=ScheduleEngine.state(lessons,dt(21,9,32));
        WidgetText.Cell[] w=en.make(lessons,s,true);
        same(w[0].subject,"Mathematics");same(w[1].subject,"Physics");
        time(w[0].deadline,dt(21,9,45));time(w[1].deadline,dt(21,10,0));
        same(w[0].note,"Bell · 09:45");same(w[1].note,"Starts · 10:00");
        w=ru.make(lessons,ScheduleEngine.state(lessons,dt(21,9,45)),true);
        same(w[0].label,"Перемена");same(w[0].subject,"Physics");same(w[1].subject,"Music");
        time(w[0].deadline,dt(21,10,0));
        w=en.make(lessons,ScheduleEngine.state(lessons,sat),false);
        same(w[0].subject,"Mathematics");same(w[0].still,"09:00");same(w[0].note,"Monday");same(w[0].deadline,-1L);
        w=en.make(empty,ScheduleEngine.state(empty,mon),true);same(w[0].subject,"No lessons yet");
        same(w[0].deadline,-1L);same(w[1].deadline,-1L);
        List<ScheduleEngine.Lesson> shortDay=Arrays.asList(l("A",1,540,541),l("B",1,542,543));
        same(edge(shortDay,dt(21,9,0),dt(21,9,1).plusSeconds(1)),null);
        same(edge(shortDay,dt(21,9,1),dt(21,9,1).plusSeconds(1)).starts,false);
        System.out.println("WidgetChecks passed: "+checks+" checks");
    }
}
