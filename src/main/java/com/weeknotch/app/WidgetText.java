package com.weeknotch.app;

import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

final class WidgetText {
    final boolean ru, h24; final Locale locale; final DateTimeFormatter formatter;
    WidgetText(boolean ru,boolean h24) {
        this.ru=ru; this.h24=h24; locale=ru?Locale.forLanguageTag("ru"):Locale.ENGLISH;
        formatter=DateTimeFormatter.ofPattern(h24?"HH:mm":"h:mm a",locale);
    }
    String t(String en,String russian) { return ru?russian:en; }
    String time(int minute) { return formatter.format(LocalTime.of(minute/60,minute%60)); }
    String time(ZonedDateTime at) { return formatter.format(at); }
    String day(ZonedDateTime at) {
        String d=at.getDayOfWeek().getDisplayName(TextStyle.FULL,locale);
        return d.substring(0,1).toUpperCase(locale)+d.substring(1);
    }
    static final class Cell {
        final String label, subject, still, note; final long deadline;
        Cell(String l,String s,String v,String n,long d) { label=l;subject=s;still=v;note=n;deadline=d; }
    }
    Cell fixed(String label,String subject,String still,String note) {
        return new Cell(label,subject,still,note,WidgetTiming.NONE);
    }
    Cell timer(String label,String subject,ZonedDateTime until,String note) {
        return new Cell(label,subject,"",note,WidgetTiming.millis(until));
    }
    Cell upcoming(String label,ScheduleEngine.Lesson lesson,ZonedDateTime at,boolean running) {
        if (at==null || lesson==null) return fixed(label,t("No more lessons","Уроков больше нет"),"—","");
        return running ? timer(label,lesson.title,at,t("Starts · ","Начало · ")+time(at))
                       : fixed(label,lesson.title,time(at),day(at));
    }
    Cell[] make(List<ScheduleEngine.Lesson> lessons,ScheduleEngine.State s,boolean wide) {
        Cell left,right;
        if (s.kind==ScheduleEngine.Kind.ACTIVE && s.current!=null && s.currentEndsAt!=null) {
            left=timer(t("In class","Идёт урок"),s.current.title,s.currentEndsAt,t("Bell · ","Звонок · ")+time(s.currentEndsAt));
            right=upcoming(t("Up next","Далее"),s.next,s.nextAt,s.nextSeconds>=0);
        } else if ((s.kind==ScheduleEngine.Kind.BREAK || s.kind==ScheduleEngine.Kind.WAITING) && s.next!=null && s.nextAt!=null) {
            left=timer(s.kind==ScheduleEngine.Kind.BREAK?t("On break","Перемена"):t("Before class","До урока"),
                s.next.title,s.nextAt,t("Starts · ","Начало · ")+time(s.nextAt));
            ScheduleEngine.State then=wide?ScheduleEngine.state(lessons,s.nextAt):null;
            right=then==null?null:upcoming(t("After that","Затем"),then.next,then.nextAt,false);
        } else if (s.kind==ScheduleEngine.Kind.EMPTY) {
            left=fixed("Weeknotch",t("No lessons yet","Пока нет уроков"),"08–16",t("Mon–Fri","Пн–Пт"));
            right=fixed(t("Timetable","Расписание"),t("Add a lesson","Добавь урок"),"＋",t("Tap to open","Открыть"));
        } else {
            Cell upcoming=upcoming(t("Next lesson","Следующий урок"),s.next,s.nextAt,false);
            if (!wide && s.next!=null) return new Cell[]{upcoming,null};
            left=fixed("Weeknotch",s.kind==ScheduleEngine.Kind.FINISHED?t("Day complete","Уроки окончены")
                    :t("Off the clock","Уроков нет"),"08–16",t("Mon–Fri","Пн–Пт"));
            right=upcoming;
        }
        return new Cell[]{left,right};
    }
}
