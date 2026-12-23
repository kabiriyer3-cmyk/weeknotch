package com.weeknotch.app;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Private on-device storage. Import/export includes lessons only, not device settings. */
public final class ScheduleStore {
    /** Legacy action for original package; use changeAction(context) for parallel editions. */
    public static final String ACTION_CHANGED = "com.weeknotch.app.SCHEDULE_CHANGED";
    public static final int MAX_JSON_CHARS = 1048576;
    private static final String FILE = "weeknotch_v1";
    static final String KEY = "schedule";
    private static final String FORMAT = "weeknotch.timetable";

    private ScheduleStore() { }
    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** A fresh installation is empty. Sample lessons are never quietly inserted. */
    public static List<ScheduleEngine.Lesson> load(Context c) {
        SharedPreferences p = prefs(c);
        String s = p.getString(KEY, null);
        if (s != null) {
            try { return importJson(s); } catch (IllegalArgumentException ignored) { }
        }
        return new ArrayList<ScheduleEngine.Lesson>();
    }

    /** Save one validated replacement; editing/import failures cannot clear the old timetable. */
    public static synchronized void save(Context c, List<ScheduleEngine.Lesson> rows) {
        String now = exportJson(rows);
        SharedPreferences p = prefs(c);
        String previous = p.getString(KEY, null);
        if (now.equals(previous)) return;
        // Android commits the preference file atomically. Do not retain our own history
        // containing lessons someone deliberately deleted.
        p.edit().putString(KEY, now).apply();
        changed(c);
    }

    public static String changeAction(Context c) {
        return c.getPackageName() + ".SCHEDULE_CHANGED";
    }

    static void changed(Context c) {
        // Explicit and same-package: no exported actions or private content are sent out.
        Intent intent = new Intent(changeAction(c));
        intent.setClassName(c, "com.weeknotch.app.WidgetProvider");
        c.sendBroadcast(intent);
    }

    public static String language(Context c) {
        return "ru".equals(prefs(c).getString("language", "en")) ? "ru" : "en";
    }

    public static void setLanguage(Context c, String lang) {
        if (!"en".equals(lang) && !"ru".equals(lang)) throw new IllegalArgumentException("language");
        if (lang.equals(language(c))) return;
        prefs(c).edit().putString("language", lang).apply();
        changed(c);
    }

    public static boolean bellsEnabled(Context c) {
        return prefs(c).getBoolean("bells", false);
    }

    public static void setBellsEnabled(Context c, boolean enabled) {
        if (enabled == bellsEnabled(c)) return;
        prefs(c).edit().putBoolean("bells", enabled).apply();
        changed(c);
    }

    public static boolean is24Hour(Context c) { return prefs(c).getBoolean("24h", true); }

    public static void set24Hour(Context c, boolean enabled) {
        if (enabled == is24Hour(c)) return;
        prefs(c).edit().putBoolean("24h", enabled).apply();
        changed(c);
    }

    public static String theme(Context c) {
        String value = prefs(c).getString("theme", "dark");
        return "system".equals(value) || "light".equals(value) ? value : "dark";
    }

    public static void setTheme(Context c, String value) {
        if (!"light".equals(value) && !"dark".equals(value) && !"system".equals(value))
            throw new IllegalArgumentException("theme");
        if (value.equals(theme(c))) return;
        prefs(c).edit().putString("theme", value).apply();
        changed(c);
    }

    /** Portable JSON: ISO weekday 1..5, times HH:mm (24-hour), stable per-lesson ids. */
    public static String exportJson(List<ScheduleEngine.Lesson> rows) {
        String json = scheduleObject(rows).toString();
        if (json == null || json.length() > MAX_JSON_CHARS) throw new IllegalArgumentException("size");
        return json;
    }

    static JSONObject scheduleObject(List<ScheduleEngine.Lesson> rows) {
        String err = ScheduleEngine.validateAll(rows);
        if (err != null) throw new IllegalArgumentException(err);
        try {
            JSONArray entries = new JSONArray();
            for (ScheduleEngine.Lesson l : ScheduleEngine.sorted(rows)) {
                JSONObject entry = new JSONObject();
                entry.put("id", l.id);
                entry.put("day", l.day);
                entry.put("start", ScheduleEngine.formatTime(l.start));
                entry.put("end", ScheduleEngine.formatTime(l.end));
                entry.put("title", l.title);
                entry.put("room", l.room);
                if (!l.subjectId.isEmpty()) entry.put("subjectId", l.subjectId);
                entries.put(entry);
            }
            JSONObject root = new JSONObject();
            root.put("format", FORMAT);
            root.put("version", 1);
            root.put("lessons", entries);
            return root;
        } catch (JSONException e) {
            throw new IllegalArgumentException("json", e);
        }
    }

    /** Parse and validate the whole document without modifying any stored state. */
    public static List<ScheduleEngine.Lesson> importJson(String json) {
        return parseLessons(parseObject(json, MAX_JSON_CHARS));
    }

    static JSONObject parseObject(String json, int limit) {
        if (json == null) throw new IllegalArgumentException("json");
        if (json.length() > limit) throw new IllegalArgumentException("size");
        if (json.trim().isEmpty()) throw new IllegalArgumentException("json");
        if (json.charAt(0) == 0xfeff) json = json.substring(1);
        try {
            // Android's lenient JSONTokener is recursive. Bound nesting before it sees external
            // input, so an otherwise small, deeply nested import cannot exhaust the stack.
            checkDepth(json);
            JSONTokener parser = new JSONTokener(json);
            Object value = parser.nextValue();
            if (!(value instanceof JSONObject) || parser.nextClean() != 0)
                throw new IllegalArgumentException("json");
            return (JSONObject) value;
        } catch (JSONException e) {
            throw new IllegalArgumentException("json", e);
        }
    }

    static List<ScheduleEngine.Lesson> parseLessons(JSONObject root) {
            if (!FORMAT.equals(root.opt("format")) || number(root.opt("version"), "version") != 1)
                throw new IllegalArgumentException("version");
            Object raw = root.opt("lessons");
            if (!(raw instanceof JSONArray)) throw new IllegalArgumentException("json");
            JSONArray array = (JSONArray) raw;
            if (array.length() > ScheduleEngine.MAX_LESSONS) throw new IllegalArgumentException("size");
            List<ScheduleEngine.Lesson> rows = new ArrayList<ScheduleEngine.Lesson>(array.length());
            for (int i = 0; i < array.length(); i++) {
                Object elem = array.opt(i);
                if (!(elem instanceof JSONObject)) throw new IllegalArgumentException("json");
                JSONObject row = (JSONObject) elem;
                String id = row.has("id") ? string(row.opt("id"), "id") : UUID.randomUUID().toString();
                String title = string(row.opt("title"), "title");
                String room = row.has("room") ? string(row.opt("room"), "room") : "";
                String subjectId = row.has("subjectId") ? string(row.opt("subjectId"), "id") : "";
                int day = number(row.opt("day"), "day");
                rows.add(new ScheduleEngine.Lesson(id, day, minute(row.opt("start")),
                        minute(row.opt("end")), title, room, subjectId));
            }
            String err = ScheduleEngine.validateAll(rows);
            if (err != null) throw new IllegalArgumentException(err);
            return ScheduleEngine.sorted(rows);
    }

    private static void checkDepth(String json) {
        int depth = 0;
        boolean string = false, escaped = false;
        for (int i = 0; i < json.length(); i++) {
            char ch = json.charAt(i);
            if (ch < 32 && (string || (ch != 9 && ch != 10 && ch != 13)))
                throw new IllegalArgumentException("json");
            if (string) {
                if (escaped) escaped = false;
                else if (ch == '\\') escaped = true;
                else if (ch == '"') string = false;
            } else if (ch == '"') string = true;
            else if (ch == 39 || ch == '/' || ch == '#') {
                // Disallow non-JSON quote/comments accepted by Android's permissive tokener.
                throw new IllegalArgumentException("json");
            } else if (ch == '{' || ch == '[') {
                if (++depth > 12) throw new IllegalArgumentException("size");
            } else if (ch == '}' || ch == ']') {
                if (--depth < 0) throw new IllegalArgumentException("json");
            }
        }
        if (depth != 0 || string) throw new IllegalArgumentException("json");
    }

    static String string(Object value, String field) {
        if (!(value instanceof String)) throw new IllegalArgumentException(field);
        return (String) value;
    }

    static int number(Object value, String field) {
        if (!(value instanceof Number)) throw new IllegalArgumentException(field);
        double d = ((Number) value).doubleValue();
        int n = ((Number) value).intValue();
        if (d != n) throw new IllegalArgumentException(field);
        return n;
    }

    private static int minute(Object value) {
        if (value instanceof Number) return number(value, "time");
        String s = string(value, "time");
        if (s.length() != 5 || s.charAt(2) != ':') throw new IllegalArgumentException("time");
        int a = digit(s, 0), b = digit(s, 1), c = digit(s, 3), d = digit(s, 4);
        int hours = a * 10 + b, minutes = c * 10 + d;
        if (hours > 23 || minutes > 59) throw new IllegalArgumentException("time");
        return hours * 60 + minutes;
    }

    private static int digit(String s, int index) {
        int d = s.charAt(index) - '0';
        if (d < 0 || d > 9) throw new IllegalArgumentException("time");
        return d;
    }

    /** Explicitly opt-in, editable example week matching the approved Today design. */
    public static List<ScheduleEngine.Lesson> demo() {
        String[][] subjects = {
            {"Mathematics", "English", "Biology", "History", "Art"},
            {"Physics", "English", "Geography", "Mathematics", "Literature", "Chemistry"},
            {"English", "Mathematics", "Physics", "History", "Informatics"},
            {"History", "Biology", "English", "Mathematics", "Literature"},
            {"Geography", "Mathematics", "Physics", "English", "Art"}
        };
        int[] starts = {480, 540, 600, 660, 755, 810};
        String[] rooms = {"102", "204", "208", "105", "302", "209"};
        List<ScheduleEngine.Lesson> rows = new ArrayList<ScheduleEngine.Lesson>();
        for (int d = 0; d < subjects.length; d++) for (int n = 0; n < subjects[d].length; n++)
            rows.add(new ScheduleEngine.Lesson("sample-" + (d + 1) + "-" + (n + 1), d + 1,
                    starts[n], starts[n] + 45, subjects[d][n], rooms[n]));
        return rows;
    }
}
