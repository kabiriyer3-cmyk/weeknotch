package com.weeknotch.app;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import static com.weeknotch.app.ScheduleEngine.Lesson;

/** Reusable subject library. Scheduled lessons are independent recurring snapshots. */
public final class SubjectStore {
    public static final int DEFAULT_DURATION = 45;
    public static final int COLOR_COUNT = 8;
    public static final int MAX_SUBJECTS = ScheduleEngine.MAX_LESSONS;
    public static final int MAX_BACKUP_CHARS = 4 * 1024 * 1024;
    private static final int MAX_CATALOG_CHARS = 2 * 1024 * 1024;
    private static final String KEY = "subject_library_v1";
    private SubjectStore() { }

    public static final class Subject {
        public final String id, title, room;
        /** duration in minutes, color is a stable 0-based palette index, not an ARGB value. */
        public final int duration, color;
        public Subject(String id, String title, String room, int duration, int color) {
            this.id = id == null ? UUID.randomUUID().toString() : id.trim();
            this.title = title == null ? "" : title.trim();
            this.room = room == null ? "" : room.trim();
            this.duration = duration;
            this.color = color;
        }
        public Subject(String id, String title, String room) {
            this(id, title, room, DEFAULT_DURATION, randomColor(null));
        }
    }

    public static final class Backup {
        public final List<Lesson> lessons;
        public final List<Subject> subjects;
        private Backup(List<Lesson> lessons, List<Subject> subjects) {
            this.lessons = Collections.unmodifiableList(new ArrayList<Lesson>(lessons));
            this.subjects = Collections.unmodifiableList(new ArrayList<Subject>(subjects));
        }
    }

    public static String normalizeTitle(String input) {
        if (input == null || input.isEmpty()) return "";
        String s = Normalizer.normalize(input, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder(s.length());
        boolean space = false;
        for (int i = 0; i < s.length();) {
            int cp = s.codePointAt(i); i += Character.charCount(cp);
            if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) space = out.length() > 0;
            else {
                if (space) out.append(' ');
                out.appendCodePoint(cp); space = false;
            }
        }
        return out.toString();
    }

    public static int suggestedColor(String title) { return Math.floorMod(normalizeTitle(title).hashCode(), COLOR_COUNT); }
    /** Choose on creation, never on a render/read. Skip the most recently added subject's
     * color when possible. The chosen value is then persisted like an explicit color choice.
     * Deterministic suggestedColor remains solely for compatibility with legacy imports. */
    public static int randomColor(List<Subject> subjects) {
        int previous=-1;
        if(subjects!=null)for(int i=subjects.size()-1;i>=0;i--){
            Subject s=subjects.get(i);
            if(s!=null && s.color>=0 && s.color<COLOR_COUNT){previous=s.color;break;}
        }
        if(previous<0)return ThreadLocalRandom.current().nextInt(COLOR_COUNT);
        int draw=ThreadLocalRandom.current().nextInt(COLOR_COUNT-1);
        return draw>=previous?draw+1:draw;
    }
    private static String legacyId(String name) {
        return UUID.nameUUIDFromBytes(("weeknotch:subject:v1:" + name).getBytes(StandardCharsets.UTF_8)).toString();
    }
    private static String fields(Subject s) {
        if (s == null || s.title.length() > 120 || normalizeTitle(s.title).isEmpty()) return "title";
        if (s.room.length() > 120) return "room";
        if (s.id.isEmpty() || s.id.length() > 128) return "id";
        if (s.duration < 1 || s.duration > ScheduleEngine.CLOSE - ScheduleEngine.OPEN) return "duration";
        if (s.color < 0 || s.color >= COLOR_COUNT) return "color";
        return null;
    }
    private static void must(String error) { if (error != null) throw new IllegalArgumentException(error); }

    public static String validate(List<Subject> existing, Subject candidate) {
        String error = fields(candidate);
        if (error != null) return error;
        String name = normalizeTitle(candidate.title);
        boolean replacing = false;
        if (existing != null) {
            for (Subject s : existing) if (s != null) {
                if (s.id.equals(candidate.id)) { if (replacing) return "duplicate"; replacing = true; }
                else if (normalizeTitle(s.title).equals(name)) return "duplicate";
            }
            if (!replacing && existing.size() >= MAX_SUBJECTS) return "size";
        }
        return null;
    }

    private static void validateAll(List<Subject> list) {
        if (list == null || list.size() > MAX_SUBJECTS) throw new IllegalArgumentException("size");
        Set<String> ids = new HashSet<String>(), names = new HashSet<String>();
        for (Subject s : list) {
            must(fields(s));
            if (!ids.add(s.id) || !names.add(normalizeTitle(s.title))) throw new IllegalArgumentException("duplicate");
        }
    }

    private static JSONArray toArray(List<Subject> subjects) {
        validateAll(subjects);
        JSONArray out = new JSONArray();
        try {
            for (Subject s : subjects) {
                JSONObject j = new JSONObject();
                j.put("id", s.id); j.put("title", s.title); j.put("room", s.room);
                j.put("duration", s.duration); j.put("color", s.color);
                out.put(j);
            }
        } catch (JSONException e) { throw new IllegalArgumentException("json", e); }
        return out;
    }

    private static String encoded(List<Subject> subjects) {
        try {
            JSONObject box = new JSONObject();
            box.put("subjects", toArray(subjects));
            String s = box.toString();
            if (s == null || s.length() > MAX_CATALOG_CHARS) throw new IllegalArgumentException("size");
            return s;
        } catch (JSONException e) { throw new IllegalArgumentException("json", e); }
    }

    private static List<Subject> subjectsFrom(JSONObject box) {
        Object raw = box.opt("subjects");
        if (!(raw instanceof JSONArray)) throw new IllegalArgumentException("subjects");
        JSONArray items = (JSONArray) raw;
        if (items.length() > MAX_SUBJECTS) throw new IllegalArgumentException("size");
        List<Subject> list = new ArrayList<Subject>(items.length());
        for (int i = 0; i < items.length(); i++) {
            Object item = items.opt(i);
            if (!(item instanceof JSONObject)) throw new IllegalArgumentException("subjects");
            JSONObject j = (JSONObject)item;
            String title = ScheduleStore.string(j.opt("title"), "title");
            String id = j.has("id") ? ScheduleStore.string(j.opt("id"), "id") : legacyId(normalizeTitle(title));
            String room = j.has("room") ? ScheduleStore.string(j.opt("room"), "room") : "";
            int dur = j.has("duration") ? ScheduleStore.number(j.opt("duration"), "duration") : DEFAULT_DURATION;
            int color = j.has("color") ? ScheduleStore.number(j.opt("color"), "color") : suggestedColor(title);
            list.add(new Subject(id,title,room,dur,color));
        }
        validateAll(list);
        return list;
    }

    /** For migrated records with no subjectId, the deterministic id still resolves after a rename. */
    public static Subject lookup(List<Subject> subjects, Lesson l) {
        if (subjects == null || l == null) return null;
        boolean linked = !l.subjectId.isEmpty();
        String name = linked ? "" : normalizeTitle(l.title);
        String id = linked ? l.subjectId : legacyId(name);
        Subject byName = null;
        for (Subject s : subjects) if (s != null) {
            if (s.id.equals(id)) return s;
            if (!linked && byName == null && normalizeTitle(s.title).equals(name)) byName = s;
        }
        return byName;
    }

    private static List<Subject> derive(List<Lesson> rows) {
        Map<String,Subject> byName = new LinkedHashMap<String,Subject>();
        Set<String> ids = new HashSet<String>();
        for (Lesson l : ScheduleEngine.sorted(rows)) {
            String name = normalizeTitle(l.title);
            // Legacy validation allowed a title containing only non-ASCII spaces. Keep its
            // occurrence untouched even when it cannot supply a usable template.
            if (name.isEmpty() || byName.containsKey(name)) continue;
            String id = l.subjectId.isEmpty() || ids.contains(l.subjectId) ? legacyId(name) : l.subjectId;
            int suffix = 1;
            while (!ids.add(id)) id = legacyId(name + ":" + suffix++);
            Subject s = new Subject(id, l.title, l.room, l.end - l.start, suggestedColor(l.title));
            must(fields(s)); byName.put(name,s);
        }
        return new ArrayList<Subject>(byName.values());
    }

    /** Called under the same lock as ScheduleStore.save to avoid racing a backup or placement. */
    private static List<Subject> read(Context c) {
        SharedPreferences p = ScheduleStore.prefs(c);
        String existing = p.getString(KEY,null);
        if (existing != null) return subjectsFrom(ScheduleStore.parseObject(existing,MAX_CATALOG_CHARS));
        List<Subject> migrated = derive(ScheduleStore.load(c));
        // A persisted empty array is the migration marker. No later read resurrects deleted templates.
        p.edit().putString(KEY, encoded(migrated)).apply();
        return migrated;
    }

    public static List<Subject> load(Context c) {
        synchronized (ScheduleStore.class) {
            try { return read(c); }
            catch (IllegalArgumentException corrupt) { return new ArrayList<Subject>(); }
        }
    }

    public static Subject upsert(Context c, Subject s) {
        synchronized (ScheduleStore.class) {
            List<Subject> list = read(c);
            must(validate(list,s));
            int at = -1;
            for (int i=0;i<list.size();i++) if (list.get(i).id.equals(s.id)) {at=i;break;}
            if (at < 0) list.add(s); else list.set(at,s);
            ScheduleStore.prefs(c).edit().putString(KEY,encoded(list)).apply();
            return s;
        }
    }

    /** Deleting a template never edits or removes any placed lessons. */
    public static void delete(Context c, String id) {
        synchronized (ScheduleStore.class) {
            List<Subject> list = read(c);
            for (int i=0;i<list.size();i++) if (list.get(i).id.equals(id)) {
                list.remove(i);
                ScheduleStore.prefs(c).edit().putString(KEY,encoded(list)).apply();
                return;
            }
        }
    }

    private static void slot(int day,int start,int duration) {
        if (day < 1 || day > 5) throw new IllegalArgumentException("day");
        if (duration < 1 || duration > ScheduleEngine.CLOSE-ScheduleEngine.OPEN)
            throw new IllegalArgumentException("duration");
        if (start < ScheduleEngine.OPEN || start > ScheduleEngine.CLOSE-duration)
            throw new IllegalArgumentException("time");
    }

    public static Lesson createOccurrence(List<Lesson> rows, Subject s, int day, int start) {
        must(fields(s)); return createOccurrence(rows,s,day,start,s.duration);
    }
    public static Lesson createOccurrence(List<Lesson> rows, Subject s, int day, int start, int duration) {
        must(fields(s)); slot(day,start,duration);
        if (rows != null && rows.size() >= ScheduleEngine.MAX_LESSONS) throw new IllegalArgumentException("size");
        Set<String> ids = new HashSet<String>();
        if (rows != null) for (Lesson l : rows) if (l != null) ids.add(l.id);
        String id;
        do { id = UUID.randomUUID().toString(); } while (ids.contains(id));
        Lesson placed = new Lesson(id,day,start,start+duration,s.title,s.room,s.id);
        must(ScheduleEngine.validate(rows,placed));
        return placed;
    }
    private static Subject current(Context c,Subject requested) {
        if (requested != null) for (Subject row : read(c)) if (row.id.equals(requested.id)) return row;
        throw new IllegalArgumentException("missing");
    }
    private static Lesson placeNow(Context c,Subject s,int day,int start,int duration) {
        List<Lesson> rows = ScheduleStore.load(c);
        Lesson placed = createOccurrence(rows,s,day,start,duration);
        rows.add(placed); ScheduleStore.save(c,rows);
        return placed;
    }
    public static Lesson place(Context c, Subject s, int day, int start) {
        synchronized (ScheduleStore.class) {
            Subject live = current(c,s); return placeNow(c,live,day,start,live.duration);
        }
    }
    public static Lesson place(Context c, Subject s, int day, int start, int duration) {
        synchronized (ScheduleStore.class) { return placeNow(c,current(c,s),day,start,duration); }
    }
    public static Lesson move(Context c, String id, int day, int start) {
        synchronized (ScheduleStore.class) {
            List<Lesson> rows = ScheduleStore.load(c);
            for (int i=0;i<rows.size();i++) {
                Lesson old = rows.get(i);
                if (!old.id.equals(id)) continue;
                int duration = old.end-old.start;
                slot(day,start,duration);
                Lesson moved = new Lesson(old.id,day,start,start+duration,old.title,old.room,old.subjectId);
                must(ScheduleEngine.validate(rows,moved));
                rows.set(i,moved); ScheduleStore.save(c,rows);
                return moved;
            }
            throw new IllegalArgumentException("missing");
        }
    }

    /**
     * Save an occurrence edited in the legacy/detail editor. A name-only normalization
     * difference preserves its previous link, even when that template was removed. A new
     * name may link another template, never changes an existing template, and creates a
     * reusable subject only after the caller has explicitly obtained confirmation.
     */
    public static Lesson saveEdited(Context c, String originalId, Lesson candidate, boolean allowCreate) {
        synchronized (ScheduleStore.class) {
            if (candidate == null || normalizeTitle(candidate.title).isEmpty()) throw new IllegalArgumentException("title");
            List<Lesson> rows = ScheduleStore.load(c);
            int idx = -1;
            for (int i=0;i<rows.size();i++) {
                if (originalId != null && originalId.equals(rows.get(i).id)) {idx=i;break;}
                if (originalId == null && candidate.id.equals(rows.get(i).id)) throw new IllegalArgumentException("duplicate");
            }
            if (originalId != null && idx < 0) throw new IllegalArgumentException("missing");
            Lesson old = idx < 0 ? null : rows.get(idx);
            String id = old == null ? candidate.id : old.id;
            String link = old == null ? "" : old.subjectId;
            Lesson proposed = new Lesson(id,candidate.day,candidate.start,candidate.end,candidate.title,candidate.room,link);
            must(ScheduleEngine.validate(rows,proposed));
            if (old == null && rows.size() >= ScheduleEngine.MAX_LESSONS) throw new IllegalArgumentException("size");
            String name = normalizeTitle(proposed.title);
            if (old != null && name.equals(normalizeTitle(old.title))) {
                rows.set(idx,proposed); ScheduleStore.save(c,rows);
                return proposed;
            }
            List<Subject> library = read(c);
            Subject match = null;
            for (Subject s : library) if (name.equals(normalizeTitle(s.title))) {match=s;break;}
            if (match == null) {
                if (!allowCreate) throw new IllegalArgumentException("newSubject");
                Set<String> ids = new HashSet<String>();
                for (Subject s : library) ids.add(s.id);
                do {
                    match = new Subject(null,proposed.title,proposed.room,proposed.end-proposed.start,randomColor(library));
                } while (ids.contains(match.id));
                must(validate(library,match)); library.add(match);
            }
            Lesson saved = new Lesson(id,proposed.day,proposed.start,proposed.end,proposed.title,proposed.room,match.id);
            if (idx < 0) rows.add(saved); else rows.set(idx,saved);
            restore(c,new Backup(rows,library));
            return saved;
        }
    }

    public static String exportBackup(Context c) {
        synchronized (ScheduleStore.class) {
            JSONObject root = ScheduleStore.scheduleObject(ScheduleStore.load(c));
            try { root.put("subjects",toArray(read(c))); }
            catch (JSONException error) { throw new IllegalArgumentException("json",error); }
            String text=root.toString();
            if (text == null || text.length() > MAX_BACKUP_CHARS) throw new IllegalArgumentException("size");
            return text;
        }
    }

    public static Backup parseBackup(String json) {
        JSONObject root=ScheduleStore.parseObject(json,MAX_BACKUP_CHARS);
        List<Lesson> rows=ScheduleStore.parseLessons(root);
        List<Subject> library=root.has("subjects") ? subjectsFrom(root) : derive(rows);
        // Confirm both serialized parts fit before asking the user to replace their current data.
        ScheduleStore.exportJson(rows); encoded(library);
        return new Backup(rows,library);
    }

    /** Commit both parts with one prefs editor. Failed imports cannot partially replace user data. */
    public static void restore(Context c,Backup backup) {
        if (backup == null) throw new IllegalArgumentException("json");
        synchronized (ScheduleStore.class) {
            String rows=ScheduleStore.exportJson(backup.lessons), library=encoded(backup.subjects);
            SharedPreferences p=ScheduleStore.prefs(c);
            boolean scheduleChanged=!rows.equals(p.getString(ScheduleStore.KEY,null));
            p.edit().putString(ScheduleStore.KEY,rows).putString(KEY,library).apply();
            if (scheduleChanged) ScheduleStore.changed(c);
        }
    }
    public static void importBackup(Context c,String json) { restore(c,parseBackup(json)); }

    /** Opt-in only. Merge, not erase, the user's reusable templates while installing demo rows. */
    public static void applySample(Context c) {
        synchronized (ScheduleStore.class) {
            List<Subject> library=read(c);
            List<Lesson> example=ScheduleStore.demo();
            Map<String,Subject> byName=new LinkedHashMap<String,Subject>();
            Set<String> ids=new HashSet<String>();
            for (Subject s : library) {byName.put(normalizeTitle(s.title),s);ids.add(s.id);}
            for (Subject s : derive(example)) {
                String key=normalizeTitle(s.title);
                if (byName.containsKey(key)) continue;
                Subject add=s;
                while (!ids.add(add.id)) add=new Subject(null,s.title,s.room,s.duration,s.color);
                library.add(add); byName.put(key,add);
            }
            List<Lesson> linked=new ArrayList<Lesson>(example.size());
            for (Lesson l : example) {
                Subject template=byName.get(normalizeTitle(l.title));
                linked.add(new Lesson(l.id,l.day,l.start,l.end,l.title,l.room,template.id));
            }
            restore(c,new Backup(linked,library));
        }
    }
}
