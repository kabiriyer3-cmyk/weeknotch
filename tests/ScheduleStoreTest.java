package com.weeknotch.app;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import static com.weeknotch.app.ScheduleEngine.Lesson;

/** Storage contract + Android-compatible JSON parser. Host stubs emulate prefs, not an OS. */
public final class ScheduleStoreTest {
    private static int checked;
    private static void check(boolean ok, String what) {
        checked++;
        if (!ok) throw new AssertionError(what);
    }
    private static final class Memory implements SharedPreferences {
        final Map<String,Object> disk = new HashMap<String,Object>();
        public String getString(String k, String fallback) {
            return disk.containsKey(k) ? (String)disk.get(k) : fallback;
        }
        public boolean getBoolean(String k, boolean fallback) {
            return disk.containsKey(k) ? (Boolean)disk.get(k) : fallback;
        }
        public Editor edit() { return new Editor() {
            final Map<String,Object> pending = new HashMap<String,Object>();
            public Editor putString(String k,String v) { pending.put(k,v);return this; }
            public Editor putBoolean(String k,boolean v) {pending.put(k,v);return this;}
            public void apply() { disk.putAll(pending); }
        }; }
    }
    private static final class Host extends Context {
        final Memory mem;
        int broadcasts;
        Host(Memory mem) { this.mem = mem; }
        public String getPackageName() { return "com.weeknotch.glass"; }
        public SharedPreferences getSharedPreferences(String n,int mode) {
            check(mode == Context.MODE_PRIVATE, "private store");
            return mem;
        }
        public void sendBroadcast(Intent i) {
            broadcasts++;
            check((getPackageName()+".SCHEDULE_CHANGED").equals(i.action), "edition-specific widget action");
            check("com.weeknotch.app.WidgetProvider".equals(i.receiver), "same app receiver");
            check(getPackageName().equals(i.recipientPackage), "broadcast target not original package");
        }
    }
    private static String wrap(String rows) {
        return "{\"format\":\"weeknotch.timetable\",\"version\":1,\"lessons\":["+rows+"]}";
    }
    private static void rejects(String text, String why) {
        try { ScheduleStore.importJson(text); throw new AssertionError("accepted " + why); }
        catch (IllegalArgumentException good) { check(true,why); }
    }
    public static void main(String[] args) {
        Memory disk = new Memory(); Host first = new Host(disk);
        check(ScheduleStore.load(first).isEmpty(), "empty install");
        check("en".equals(ScheduleStore.language(first)), "default English independent of OS");
        check(!ScheduleStore.bellsEnabled(first), "notifications opt in");
        check(ScheduleStore.is24Hour(first), "24h default");
        check("dark".equals(ScheduleStore.theme(first)), "default dark");
        List<Lesson> demo = ScheduleStore.demo();
        check(demo.size() == 26 && ScheduleEngine.validateAll(demo) == null, "demo usable");
        check(ScheduleEngine.forDay(demo,3).get(1).room.equals("204"), "approved preview example");
        Lesson uni = new Lesson("01",3,480,525,"Физика 🧲 {" + (char)34 + "}",
                "Кабинет 7 / east \\");
        Lesson before = new Lesson("02",1,500,550,"A #B","42");
        List<Lesson> unsorted = Arrays.asList(uni,before);
        String s = ScheduleStore.exportJson(unsorted);
        List<Lesson> round = ScheduleStore.importJson(s);
        check(round.size() == 2 && round.get(0).day == 1, "canonical ordering");
        check(round.get(1).title.equals(uni.title) && round.get(1).id.equals("01")
                && round.get(1).room.equals(uni.room), "Unicode quotes slashes backslashes");
        check(s.equals(ScheduleStore.exportJson(round)), "stable round trip");
        check(ScheduleStore.importJson("\ufeff"+s).size() == 2, "UTF-8 BOM accepted");
        check(ScheduleStore.exportJson(demo).equals(
                ScheduleStore.exportJson(ScheduleStore.importJson(ScheduleStore.exportJson(demo)))),
                "full week round trip");
        ScheduleStore.save(first,unsorted);
        Host reopened = new Host(disk);
        check(ScheduleStore.exportJson(ScheduleStore.load(reopened)).equals(s), "reopen same prefs");
        check(first.broadcasts == 1, "save broadcasts exactly once");
        ScheduleStore.save(first,round);
        check(first.broadcasts == 1, "no-op does not reschedule");
        String valid = "{\"id\":\"k\",\"day\":3,\"start\":\"08:00\",\"end\":\"08:45\",\"title\":\"Math\"}";
        check(ScheduleStore.importJson(wrap(valid)).get(0).room.equals(""), "room optional");
        check(ScheduleStore.importJson(wrap(valid.replace("\"id\":\"k\",","")))
                .get(0).id.length() > 0, "missing id imported once");
        check(ScheduleStore.importJson(wrap(valid.replace("\"08:00\"","480"))).get(0).start == 480,
                "alternate numeric import");
        rejects(wrap(valid+","+valid),"duplicate");
        rejects(wrap(valid+","+valid.replace("\"k\"","\"j\"")),"overlap");
        rejects(wrap(valid.replace("\"08:00\"","\"07:59\"")),"too early");
        rejects(wrap(valid.replace("\"08:00\"","\"08:75\"")),"invalid clock");
        rejects(wrap(valid.replace("\"08:45\"","\"08:00\"")),"empty interval");
        rejects(wrap(valid.replace("\"day\":3","\"day\":3.2")),"fractional day");
        rejects(wrap(valid.replace("\"day\":3","\"day\":7")),"weekend");
        rejects(wrap(valid.replace("\"Math\"","null")),"no title");
        rejects(s.replace("\"version\":1","\"version\":2"),"unknown version");
        rejects(wrap(valid)+"{}", "trailing JSON");
        rejects(wrap(valid)+(char)0+"{}", "embedded NUL");
        rejects("[[[[[[[[[[[[[[[[[[]]]]]]]]]]]]]]]]]]", "excessive nesting");
        rejects(new String(new char[ScheduleStore.MAX_JSON_CHARS + 1]), "oversize");
        check(ScheduleStore.exportJson(ScheduleStore.load(reopened)).equals(s), "failed imports nondestructive");
        try {
            ScheduleStore.save(reopened,Arrays.asList(uni,uni));
            throw new AssertionError("invalid save");
        } catch (IllegalArgumentException good) { }
        check(ScheduleStore.exportJson(ScheduleStore.load(reopened)).equals(s), "invalid save nondestructive");
        List<Lesson> edited = new ArrayList<Lesson>(round);
        edited.set(0,new Lesson(before.id,1,510,560,"Changed",""));
        ScheduleStore.save(reopened,edited);
        check(ScheduleStore.load(first).get(0).title.equals("Changed"), "edit survives reload");
        edited.remove(0);ScheduleStore.save(first,edited);
        check(ScheduleStore.load(reopened).size() == 1, "delete survives reload");
        ScheduleStore.setLanguage(first,"ru");ScheduleStore.setBellsEnabled(first,true);
        ScheduleStore.set24Hour(first,false); ScheduleStore.setTheme(first,"light");
        check("ru".equals(ScheduleStore.language(reopened)) && ScheduleStore.bellsEnabled(reopened)
                && !ScheduleStore.is24Hour(reopened) && "light".equals(ScheduleStore.theme(reopened)),
                "settings persist");
        check(ScheduleStore.load(first).size() == 1, "preferences do not replace schedule");
        ScheduleStore.save(first,Collections.<Lesson>emptyList());
        check(ScheduleStore.load(reopened).isEmpty(), "clear persists; no seed on reopen");
        check(!disk.disk.toString().contains("Changed") && !disk.disk.toString().contains("Физика"),
                "no retained deleted rows");
        System.out.println("ScheduleStoreTest: " + checked + " assertions passed (host preference doubles).");
    }
}
