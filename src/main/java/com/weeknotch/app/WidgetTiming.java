package com.weeknotch.app;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.List;

/** Actual local-time schedule edges; no alarm is scheduled on weekends or outside school hours. */
final class WidgetTiming {
    private WidgetTiming() {}
    static final long NONE = -1L, LATE_LIMIT = 90_000L;
    static long millis(ZonedDateTime t) { return t == null ? NONE : t.toInstant().toEpochMilli(); }
    private static long sooner(long best,long candidate,long now) {
        return candidate > now && (best == NONE || candidate < best) ? candidate : best;
    }
    static long next(ScheduleEngine.State s,ZonedDateTime now,boolean widgets) {
        long wall=millis(now), best=sooner(NONE,millis(s.currentEndsAt),wall);
        best=sooner(best,millis(s.nextAt),wall);
        if (!widgets || s.kind==ScheduleEngine.Kind.EMPTY) return best;
        if (s.nextAt!=null) best=sooner(best,millis(s.nextAt.toLocalDate().atTime(8,0).atZone(now.getZone())),wall);
        if (s.kind==ScheduleEngine.Kind.FINISHED) best=sooner(best,millis(now.with(LocalTime.of(16,0))),wall);
        return best;
    }
    static final class Edge {
        final ScheduleEngine.Lesson lesson; final boolean starts;
        Edge(ScheduleEngine.Lesson l,boolean s) { lesson=l; starts=s; }
    }
    /** Ignore old, deleted or superseded events. An immediate class change yields just one bell. */
    static Edge edgeAt(List<ScheduleEngine.Lesson> lessons,long due,ZonedDateTime actualNow) {
        long actual=millis(actualNow);
        if (due<=0 || due>actual || actual-due>LATE_LIMIT) return null;
        ZonedDateTime when=Instant.ofEpochMilli(due).atZone(actualNow.getZone());
        if (!when.toLocalDate().equals(actualNow.toLocalDate()) || when.getSecond()!=0 || when.getNano()!=0) return null;
        int day=when.getDayOfWeek().getValue(), mark=when.getHour()*60+when.getMinute();
        int minute=actualNow.getHour()*60+actualNow.getMinute();
        if (day>5 || mark<480 || mark>960 || minute>960 || (minute==960 && mark<960)) return null;
        ScheduleEngine.Lesson start=null,end=null;
        for (ScheduleEngine.Lesson l:lessons) {
            if (l.day!=day) continue;
            if ((l.start>mark && l.start<=minute) || (l.end>mark && l.end<=minute)) return null;
            if (l.start==mark) start=l;
            if (l.end==mark) end=l;
        }
        return start!=null ? new Edge(start,true) : end!=null ? new Edge(end,false) : null;
    }
}
