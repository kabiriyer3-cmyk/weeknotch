package com.weeknotch.app;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static com.weeknotch.app.ScheduleEngine.*;

/** Host JVM; no network, Android emulator, framework or JUnit dependency. */
public final class ScheduleEngineTest {
    private static int checked;
    private static final ZoneId MSK = ZoneId.of("Europe/Moscow");
    private static void check(boolean ok, String what) {
        checked++;
        if (!ok) throw new AssertionError(what);
    }
    private static Lesson row(String id, int day, int start, int end) {
        return new Lesson(id, day, start, end, id, "");
    }
    private static ZonedDateTime wed(int h, int m) {
        return ZonedDateTime.of(2026, 12, 23, h, m, 0, 0, MSK);
    }
    private static State want(List<Lesson> rows, ZonedDateTime now, Kind expected,
                              String current, String next, long bell, long start) {
        State s = state(rows, now);
        check(s.kind == expected, now + " " + s.kind + " not " + expected);
        check(current == null ? s.current == null : current.equals(s.current.id), "current " + now);
        check(next == null ? s.next == null : next.equals(s.next.id), "next " + now);
        check(s.bellSeconds == bell, "bell " + now + " = " + s.bellSeconds);
        check(s.nextSeconds == start, "nextSeconds " + now + " = " + s.nextSeconds);
        check((s.currentStartsAt != null) == (s.current != null), "start presence");
        check((s.currentEndsAt != null) == (s.current != null), "end presence");
        check((s.nextAt != null) == (s.next != null), "future presence");
        if (s.nextAt != null) check(s.nextAt.isAfter(now), "next is truly future");
        return s;
    }
    public static void main(String[] args) {
        Lesson english = row("English", 3, 480, 525), math = row("Mathematics", 3, 540, 585),
                physics = row("Physics", 3, 600, 645), fri = row("Friday", 5, 930, 960),
                mon = row("Monday", 1, 485, 530);
        List<Lesson> rows = Arrays.asList(fri, math, mon, physics, english);
        want(Collections.<Lesson>emptyList(), wed(9,32), Kind.EMPTY, null, null, -1, -1);
        want(rows, wed(7,59).plusSeconds(59), Kind.CLOSED, null, "English", -1, -1);
        want(rows, wed(8,0), Kind.ACTIVE, "English", "Mathematics", 2700, 3600);
        want(rows, wed(8,44).plusSeconds(59).plusNanos(999_999_999),
                Kind.ACTIVE, "English", "Mathematics", 1, 901);
        want(rows, wed(8,45), Kind.BREAK, null, "Mathematics", -1, 900);
        want(rows, wed(9,0), Kind.ACTIVE, "Mathematics", "Physics", 2700, 3600);
        want(rows, wed(9,32), Kind.ACTIVE, "Mathematics", "Physics", 780, 1680);
        want(rows, wed(9,45), Kind.BREAK, null, "Physics", -1, 900);
        want(rows, wed(10,0), Kind.ACTIVE, "Physics", "Friday", 2700, -1);
        want(rows, wed(10,45), Kind.FINISHED, null, "Friday", -1, -1);
        want(rows, wed(16,0), Kind.CLOSED, null, "Friday", -1, -1);
        want(rows, wed(9,0).plusDays(1), Kind.CLOSED, null, "Friday", -1, -1);
        want(rows, wed(8,0).plusDays(2), Kind.WAITING, null, "Friday", -1, 27000);
        want(rows, wed(15,59).plusDays(2).plusSeconds(59), Kind.ACTIVE, "Friday", "Monday", 1, -1);
        State last = want(rows, wed(16,0).plusDays(2), Kind.CLOSED, null, "Monday", -1, -1);
        check(last.nextAt.equals(wed(8,5).plusDays(5)), "Friday -> Monday, not equating Monday to 08:00");
        want(rows, wed(12,0).plusDays(3), Kind.CLOSED, null, "Monday", -1, -1);
        want(rows, wed(12,0).plusDays(4), Kind.CLOSED, null, "Monday", -1, -1);
        List<Lesson> sparse = Arrays.asList(row("Tuesday", 2, 495, 540));
        State s = want(sparse, wed(23,0), Kind.CLOSED, null, "Tuesday", -1, -1);
        check(s.nextAt.equals(wed(8,15).plusDays(6)), "sparse rollover");
        want(sparse, wed(9,0).minusDays(1), Kind.FINISHED, null, "Tuesday", -1, -1);
        List<Lesson> adjacent = Arrays.asList(row("A",3,480,500),row("B",3,500,520));
        want(adjacent, wed(8,20), Kind.ACTIVE, "B", "A", 1200, -1);
        List<Lesson> mutable = new ArrayList<Lesson>(rows);
        check(validate(mutable, row("Mathematics",3,525,585)) == null, "edit self");
        check("overlap".equals(validate(mutable, row("X",3,539,541))), "reject overlap");
        check(validate(mutable, row("X",4,540,585)) == null, "different days ok");
        check("title".equals(validate(mutable, new Lesson("x",3,550,551,"   ",null))), "blank");
        check("time".equals(validate(mutable, row("X",3,479,500))), "before school");
        check("time".equals(validate(mutable, row("X",3,580,961))), "after school");
        check("time".equals(validate(mutable, row("X",3,585,585))), "zero lesson");
        check("day".equals(validate(mutable, row("X",6,480,510))), "weekend");
        check("duplicate".equals(validateAll(Arrays.asList(english, english))), "duplicate ids");
        check("overlap".equals(validateAll(Arrays.asList(math,row("container",3,480,645)))), "nested");
        check(validateAll(adjacent) == null, "touching not overlapping");
        check(forDay(mutable,3).get(0) == english && mutable.get(0) == fri, "sorted copy");
        State paris = state(rows, wed(9,32).withZoneSameInstant(ZoneId.of("Europe/Paris")));
        check(paris.kind == Kind.CLOSED && paris.nextAt.getHour() == 8, "timezone change");
        State spring = state(Arrays.asList(row("Mon",1,480,540)),
                ZonedDateTime.of(2026,3,27,17,0,0,0,ZoneId.of("Europe/Paris")));
        check(spring.nextAt.getHour() == 8 && spring.nextAt.getOffset().getTotalSeconds() == 7200,
                "DST adjusts absolute occurrence but preserves Monday 08:00");
        State reverse = state(Arrays.asList(row("Mon",1,480,540)),
                ZonedDateTime.of(2026,10,23,17,0,0,0,ZoneId.of("Europe/Paris")));
        check(reverse.nextAt.getHour() == 8 && reverse.nextAt.getOffset().getTotalSeconds() == 3600,
                "autumn clocks");
        check(state(sparse, wed(9,32)).nextAt.equals(state(sparse, wed(9,32)).nextAt), "repeatable");
        System.out.println("ScheduleEngineTest: " + checked + " assertions passed.");
    }
}
