package com.weeknotch.app;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Weekly local-time recurrence, independent of Android, storage and UI. */
public final class ScheduleEngine {
    public static final int OPEN = 8 * 60, CLOSE = 16 * 60;
    public static final int MAX_LESSONS = 5 * (CLOSE - OPEN);
    private ScheduleEngine() { }

    public static final class Lesson {
        public final String id, title, room, subjectId;
        /** ISO weekday (Monday=1); start inclusive, end exclusive, minutes from midnight. */
        public final int day, start, end;
        public Lesson(String id, int day, int start, int end, String title, String room) {
            this(id, day, start, end, title, room, "");
        }
        /** Title/room/duration remain occurrence snapshots even if the template is removed. */
        public Lesson(String id, int day, int start, int end, String title, String room, String subjectId) {
            this.id = id == null ? UUID.randomUUID().toString() : id.trim();
            this.day = day;
            this.start = start;
            this.end = end;
            this.title = title == null ? "" : title.trim();
            this.room = room == null ? "" : room.trim();
            this.subjectId = subjectId == null ? "" : subjectId.trim();
        }
    }

    public enum Kind { ACTIVE, BREAK, WAITING, FINISHED, CLOSED, EMPTY }

    public static final class State {
        public final Kind kind;
        public final Lesson current, next;
        public final ZonedDateTime currentStartsAt, currentEndsAt, nextAt;
        /** -1 means no live countdown. nextAt can still point to another day. */
        public final long bellSeconds, nextSeconds;
        private State(Kind kind, Lesson current, ZonedDateTime currentStartsAt,
                ZonedDateTime currentEndsAt, Lesson next, ZonedDateTime nextAt, long bellSeconds,
                long nextSeconds) {
            this.kind = kind;
            this.current = current;
            this.currentStartsAt = currentStartsAt;
            this.currentEndsAt = currentEndsAt;
            this.next = next;
            this.nextAt = nextAt;
            this.bellSeconds = bellSeconds;
            this.nextSeconds = nextSeconds;
        }
    }

    private static String fields(Lesson l) {
        if (l == null || l.title.isEmpty() || l.title.length() > 120) return "title";
        if (l.room.length() > 120) return "room";
        if (l.id.isEmpty() || l.id.length() > 128 || l.subjectId.length() > 128) return "id";
        if (l.day < 1 || l.day > 5) return "day";
        if (l.start < OPEN || l.end > CLOSE || l.start >= l.end) return "time";
        return null;
    }

    /** Validates an addition/edit; one matching id is its old row, not an overlap. */
    public static String validate(List<Lesson> existing, Lesson candidate) {
        String error = fields(candidate);
        if (error != null) return error;
        boolean matches = false;
        if (existing != null) for (Lesson row : existing) {
            if (row == null) continue;
            if (row.id.equals(candidate.id)) {
                if (matches) return "duplicate";
                matches = true;
            } else if (row.day == candidate.day && candidate.start < row.end
                    && row.start < candidate.end) return "overlap";
        }
        return null;
    }

    private static final Comparator<Lesson> ORDER = new Comparator<Lesson>() {
        public int compare(Lesson a, Lesson b) {
            if (a.day != b.day) return Integer.compare(a.day, b.day);
            if (a.start != b.start) return Integer.compare(a.start, b.start);
            return a.id.compareTo(b.id);
        }
    };

    /** Checks an entire replacement/import. Does not mutate the supplied list. */
    public static String validateAll(List<Lesson> lessons) {
        if (lessons == null || lessons.size() > MAX_LESSONS) return "size";
        Set<String> ids = new HashSet<String>();
        for (Lesson l : lessons) {
            String error = fields(l);
            if (error != null) return error;
            if (!ids.add(l.id)) return "duplicate";
        }
        List<Lesson> ordered = sorted(lessons);
        for (int i = 1; i < ordered.size(); i++) {
            Lesson a = ordered.get(i - 1), b = ordered.get(i);
            if (a.day == b.day && a.end > b.start) return "overlap";
        }
        return null;
    }

    public static List<Lesson> sorted(List<Lesson> lessons) {
        List<Lesson> copy = lessons == null ? new ArrayList<Lesson>()
                : new ArrayList<Lesson>(lessons);
        Collections.sort(copy, ORDER);
        return copy;
    }

    public static List<Lesson> forDay(List<Lesson> lessons, int day) {
        List<Lesson> copy = new ArrayList<Lesson>();
        if (lessons != null) for (Lesson l : lessons) if (l != null && l.day == day) copy.add(l);
        Collections.sort(copy, ORDER);
        return copy;
    }

    public static String formatTime(int minutes) {
        return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    private static ZonedDateTime at(LocalDate date, int minutes, ZoneId zone) {
        return date.atTime(minutes / 60, minutes % 60).atZone(zone);
    }

    /** Round up so there is no misleading 00:00 during the final fractional second. */
    private static long remaining(ZonedDateTime now, ZonedDateTime target) {
        Duration d = Duration.between(now.toInstant(), target.toInstant());
        return Math.max(0, d.getSeconds() + (d.getNano() == 0 ? 0 : 1));
    }

    /**
     * Only the supplied wall clock is authoritative. Recalculation, including after sleep
     * or timezone changes, never depends on a stale decremented counter.
     */
    public static State state(List<Lesson> lessons, ZonedDateTime now) {
        if (now == null) throw new IllegalArgumentException("clock");
        final LocalDate today = now.toLocalDate();
        final int day = today.getDayOfWeek().getValue();
        final int minute = now.getHour() * 60 + now.getMinute();
        final ZoneId zone = now.getZone();
        boolean any = false, hasToday = false, hasEndedToday = false;
        Lesson current = null, next = null;
        ZonedDateTime begins = null, ends = null, nextAt = null;
        if (lessons != null) for (Lesson l : lessons) {
            if (fields(l) != null) continue;
            any = true;
            int ahead = (l.day - day + 7) % 7;
            LocalDate occurrence = today.plusDays(ahead);
            ZonedDateTime starts = at(occurrence, l.start, zone);
            if (ahead == 0) {
                hasToday = true;
                ZonedDateTime e = at(occurrence, l.end, zone);
                if (!now.isBefore(starts) && now.isBefore(e)) {
                    current = l;
                    begins = starts;
                    ends = e;
                }
                if (!now.isBefore(e)) hasEndedToday = true;
            }
            if (!starts.isAfter(now)) starts = at(occurrence.plusWeeks(1), l.start, zone);
            if (nextAt == null || starts.isBefore(nextAt)) {
                next = l;
                nextAt = starts;
            }
        }
        boolean nextToday = nextAt != null && nextAt.toLocalDate().equals(today);
        Kind kind;
        if (!any) kind = Kind.EMPTY;
        else if (!hasToday || day > 5 || minute < OPEN || minute >= CLOSE) kind = Kind.CLOSED;
        else if (current != null) kind = Kind.ACTIVE;
        else if (nextToday) kind = hasEndedToday ? Kind.BREAK : Kind.WAITING;
        else kind = Kind.FINISHED;
        boolean live = kind == Kind.ACTIVE || kind == Kind.WAITING || kind == Kind.BREAK;
        return new State(kind, current, begins, ends, next, nextAt,
                kind == Kind.ACTIVE ? remaining(now, ends) : -1,
                live && nextToday ? remaining(now, nextAt) : -1);
    }
}
