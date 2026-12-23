package com.weeknotch.app;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import com.weeknotch.app.ScheduleEngine.Lesson;
import com.weeknotch.app.SubjectStore.Subject;
import com.weeknotch.app.SubjectStore.Backup;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

public final class SubjectStoreTest {
    private static int checked;
    private static void ok(boolean v,String msg){checked++;if(!v)throw new AssertionError(msg);}
    private static void eq(Object a,Object b,String m){ok(a==null?b==null:a.equals(b),m+" ["+a+" != "+b+"]");}
    private interface Run { void run() throws Exception; }
    private static void rejects(String code,Run f) throws Exception {
        try{f.run();throw new AssertionError("accepted "+code);}
        catch(IllegalArgumentException ex){eq(code,ex.getMessage(),"error code");}
    }

    static class Disk implements SharedPreferences {
        final Map<String,Object> data=new HashMap<>();
        Map<String,Object> lastWrite; int writes;
        public String getString(String k,String d){Object x=data.get(k);return x==null?d:(String)x;}
        public boolean getBoolean(String k,boolean d){Object x=data.get(k);return x==null?d:(Boolean)x;}
        public Editor edit(){return new Editor(){
            Map<String,Object> pending=new HashMap<>();
            public Editor putString(String k,String v){pending.put(k,v);return this;}
            public Editor putBoolean(String k,boolean v){pending.put(k,v);return this;}
            public void apply(){data.putAll(pending);lastWrite=pending;writes++;}
        };}
    }
    static class Host extends Context {
        final Disk disk;int broadcasts;
        Host(Disk d){disk=d;}
        public String getPackageName(){return "com.weeknotch.glass";}
        public SharedPreferences getSharedPreferences(String n,int mode){return disk;}
        public void sendBroadcast(Intent i){broadcasts++;}
    }
    private static JSONObject firstSubject(JSONObject root) throws Exception {
        return root.getJSONArray("subjects").getJSONObject(0);
    }
    private static Subject named(List<Subject> l,String title) {
        for(Subject s:l)if(SubjectStore.normalizeTitle(s.title).equals(SubjectStore.normalizeTitle(title)))return s;
        throw new AssertionError("subject missing: "+title);
    }

    public static void main(String[] args) throws Exception {
        // Literal on-disk fixture from the pre-library schema (no optional subjectId or subjects).
        String old="{\"format\":\"weeknotch.timetable\",\"version\":1,\"lessons\":["
                +"{\"id\":\"m2\",\"day\":2,\"start\":\"09:00\",\"end\":\"09:35\",\"title\":\"ＡＲＴ  history\",\"room\":\"B\"},"
                +"{\"id\":\"m1\",\"day\":1,\"start\":\"08:00\",\"end\":\"08:45\",\"title\":\"Art History\",\"room\":\"A\"},"
                +"{\"id\":\"bio\",\"day\":3,\"start\":\"10:00\",\"end\":\"10:50\",\"title\":\"Biology\",\"room\":\"Lab\"}]}";
        Disk d=new Disk();Host app=new Host(d);
        d.data.put(ScheduleStore.KEY,old);
        int writes=d.writes;
        List<Subject> start=SubjectStore.load(app);
        eq(2,start.size(),"migration deduplicates titles");eq(old,d.data.get(ScheduleStore.KEY),"migration byte-for-byte non-destructive");
        eq(writes+1,d.writes,"one migration write");eq(0,app.broadcasts,"no fake lesson change on upgrade");
        Subject art=named(start,"ART\tHISTORY"),bio=named(start,"biology");
        eq("A",art.room,"chronologically first room");eq(45,art.duration,"first duration");eq(50,bio.duration,"nonstandard duration");
        eq("art history",SubjectStore.normalizeTitle("　ＡＲＴ\t HiSTory　"),"NFKC and Unicode whitespace");
        eq(SubjectStore.normalizeTitle("caf\u00e9"),SubjectStore.normalizeTitle("cafe\u0301"),"canonical composition");
        Host reopened=new Host(d);
        eq(writes+1,d.writes,"before reopen");
        eq(art.id,named(SubjectStore.load(reopened),"Art History").id,"stable id after fresh context");
        eq(writes+1,d.writes,"migration does not rerun");
        eq(art.id,named(SubjectStore.parseBackup(old).subjects,"art history").id,"same old file, deterministic ids");
        List<Lesson> untouched=ScheduleStore.load(reopened);
        eq("",untouched.get(0).subjectId,"no added links on old occurrences");
        eq(art.id,SubjectStore.lookup(start,untouched.get(0)).id,"legacy lookup");
        rejects("duplicate",()->SubjectStore.upsert(app,new Subject(null,"  ART  hIstoRy ","X",45,2)));
        rejects("title",()->SubjectStore.upsert(app,new Subject(null,"\u00a0","")));
        rejects("duration",()->SubjectStore.upsert(app,new Subject(null,"Bad","",0,0)));
        rejects("duration",()->SubjectStore.upsert(app,new Subject(null,"Bad","",481,0)));
        rejects("color",()->SubjectStore.upsert(app,new Subject(null,"Bad","",45,8)));
        eq(2,SubjectStore.load(app).size(),"invalid catalog writes are not applied");
        Subject renamed=SubjectStore.upsert(app,new Subject(art.id,"Visual culture","204",30,3));
        eq(old,d.data.get(ScheduleStore.KEY),"template edit does not touch schedule bytes");
        eq(renamed.id,SubjectStore.lookup(SubjectStore.load(app),untouched.get(0)).id,"legacy association after rename");
        eq("Art History",untouched.get(0).title,"old snapshots are unchanged");
        SubjectStore.delete(app,bio.id);
        eq(1,SubjectStore.load(new Host(d)).size(),"deleted migrated template stays deleted across restart");
        eq(old,d.data.get(ScheduleStore.KEY),"delete does not cascade or rewrite schedule");

        Subject robotics=SubjectStore.upsert(app,new Subject(null,"Robotics","Workshop"));
        eq(45,robotics.duration,"default duration");
        Lesson placed=SubjectStore.place(app,robotics,4,480);
        eq(525,placed.end,"default duration applied");eq(robotics.id,placed.subjectId,"assigned stable subject id");
        Lesson twice=SubjectStore.place(app,robotics,5,915,45);
        eq(960,twice.end,"can finish exactly 16:00");ok(!placed.id.equals(twice.id),"new occurrence id every placement");
        String before=SubjectStore.exportBackup(app);
        rejects("overlap",()->SubjectStore.place(app,robotics,4,510));
        rejects("time",()->SubjectStore.place(app,robotics,4,959));
        rejects("time",()->SubjectStore.place(app,robotics,4,Integer.MAX_VALUE,45));
        rejects("time",()->SubjectStore.place(app,robotics,4,479,1));
        rejects("duration",()->SubjectStore.place(app,robotics,5,480,0));
        rejects("day",()->SubjectStore.place(app,robotics,6,480));
        rejects("missing",()->SubjectStore.place(app,bio,5,480));
        eq(before,SubjectStore.exportBackup(app),"failed placement atomic");
        Lesson moved=SubjectStore.move(app,placed.id,4,490);
        eq(placed.id,moved.id,"move retains occurrence id");eq(placed.subjectId,moved.subjectId,"move retains template id");
        eq(535,moved.end,"move shifts end");eq(placed.room,moved.room,"move retains snapshot");
        String beforeMove=SubjectStore.exportBackup(app);
        rejects("overlap",()->SubjectStore.move(app,placed.id,5,920-5));
        rejects("missing",()->SubjectStore.move(app,"nonexistent",1,500));
        eq(beforeMove,SubjectStore.exportBackup(app),"failed moves atomic");
        Subject robotics2=SubjectStore.upsert(app,new Subject(robotics.id,"Robotics II","New lab",25,7));
        Lesson newRow=SubjectStore.place(app,robotics,4,535);
        eq(robotics2.title,newRow.title,"placement re-reads current template");eq(560,newRow.end,"latest default duration");
        eq("New lab",newRow.room,"latest room");eq("Workshop",moved.room,"old occurrence remains a snapshot");
        eq(robotics2.id,SubjectStore.lookup(SubjectStore.load(app),moved).id,"stable link across rename");
        SubjectStore.delete(app,robotics2.id);eq(null,SubjectStore.lookup(SubjectStore.load(app),moved),"deleted link stays unresolved");
        List<Lesson> afterDelete=ScheduleStore.load(app);eq(6,afterDelete.size(),"all assigned lessons survive deletion");
        ScheduleStore.save(app,afterDelete);
        eq(1,SubjectStore.load(new Host(d)).size(),"deletion persists across arbitrary schedule saves");
        Subject robotics3=SubjectStore.upsert(app,new Subject(null,"Robotics","Manual"));
        ok(!robotics3.id.equals(robotics.id),"explicitly recreated subject is a distinct entity");
        eq(null,SubjectStore.lookup(SubjectStore.load(app),moved),"old linked occurrences do not rebind by title");

        String json=SubjectStore.exportBackup(app);
        Backup complete=SubjectStore.parseBackup(json);
        eq(6,complete.lessons.size(),"new export contains all rows");eq(2,complete.subjects.size(),"includes unplaced templates");
        eq(6,ScheduleStore.importJson(json).size(),"legacy lesson-only reader accepts new extension");
        eq(placed.subjectId,complete.lessons.get(3).subjectId,"optional subject id round trip");
        try { complete.lessons.clear();throw new AssertionError("mutable import");}catch(UnsupportedOperationException ok){}
        Disk fresh=new Disk();Host dst=new Host(fresh);ScheduleStore.setLanguage(dst,"ru");
        writes=fresh.writes;SubjectStore.restore(dst,complete);
        eq(writes+1,fresh.writes,"single atomic dataset write");
        eq(2,fresh.lastWrite.size(),"both components in single editor");eq("ru",ScheduleStore.language(dst),"settings preserved");
        eq(json,SubjectStore.exportBackup(new Host(fresh)),"round-trip including detached snapshots, settings independent");
        JSONObject bad=new JSONObject(json);
        firstSubject(bad).put("duration",0); final String badDur=bad.toString();
        rejects("duration",()->SubjectStore.importBackup(dst,badDur));
        eq(json,SubjectStore.exportBackup(dst),"bad template did not commit otherwise-valid schedule");
        bad=new JSONObject(json);firstSubject(bad).put("color",12);
        final String badColor=bad.toString();rejects("color",()->SubjectStore.importBackup(dst,badColor));
        bad=new JSONObject(json);bad.getJSONArray("subjects").getJSONObject(1).put("title",firstSubject(bad).getString("title").toUpperCase(java.util.Locale.ROOT));
        final String dupTitle=bad.toString();rejects("duplicate",()->SubjectStore.importBackup(dst,dupTitle));
        bad=new JSONObject(json);bad.getJSONArray("subjects").getJSONObject(1).put("id",firstSubject(bad).getString("id"));
        final String dupId=bad.toString();rejects("duplicate",()->SubjectStore.importBackup(dst,dupId));
        bad=new JSONObject(json);bad.getJSONArray("lessons").getJSONObject(0).put("subjectId",17);
        final String badRef=bad.toString();rejects("id",()->SubjectStore.importBackup(dst,badRef));
        bad=new JSONObject(json);bad.put("subjects",JSONObject.NULL);
        final String badSet=bad.toString();rejects("subjects",()->SubjectStore.importBackup(dst,badSet));
        bad=new JSONObject(json);bad.getJSONArray("subjects").put("invalid");
        final String badEntry=bad.toString();rejects("subjects",()->SubjectStore.importBackup(dst,badEntry));
        eq(json,SubjectStore.exportBackup(dst),"all bad imports nondestructive");
        JSONObject explicitEmpty=new JSONObject(old);explicitEmpty.put("subjects",new JSONArray());
        SubjectStore.importBackup(dst,explicitEmpty.toString());
        eq(0,SubjectStore.load(new Host(fresh)).size(),"explicit empty catalog honored");
        eq(3,ScheduleStore.load(dst).size(),"empty catalog still retains schedule");
        SubjectStore.importBackup(dst,old);
        eq(2,SubjectStore.load(dst).size(),"explicit import of old backup derives fresh templates");
        eq(3,ScheduleStore.load(dst).size(),"old file timetable restored");eq("ru",ScheduleStore.language(dst),"import not settings");

        Subject mine=SubjectStore.upsert(dst,new Subject(null,"Mathematics","My lab",17,4));
        Subject custom=SubjectStore.upsert(dst,new Subject(null,"Digital design","",50,6));
        SubjectStore.applySample(dst);
        List<Subject> combined=SubjectStore.load(dst);
        eq(custom.id,named(combined,"digital design").id,"existing unplaced subject survives sample");
        eq(mine.id,named(combined,"Mathematics").id,"sample uses existing normalized name");
        eq("My lab",named(combined,"Mathematics").room,"sample does not override existing template settings");
        List<Lesson> demo=ScheduleStore.load(dst);eq(26,demo.size(),"complete optical demo created");
        for (Lesson l:demo) {
            ok(!l.subjectId.isEmpty() && SubjectStore.lookup(combined,l)!=null,"every sample row linked");
            if(l.title.equals("Mathematics"))eq(mine.id,l.subjectId,"links existing subject id");
        }
        String sample=SubjectStore.exportBackup(dst);SubjectStore.applySample(dst);
        eq(sample,SubjectStore.exportBackup(dst),"repeat sample load is idempotent");

        Disk edisk=new Disk();Host edit=new Host(edisk);
        Subject t1=SubjectStore.upsert(edit,new Subject(null,"Music","M",45,2));
        Subject t2=SubjectStore.upsert(edit,new Subject(null,"Dance","D",30,3));
        Lesson placedEdit=SubjectStore.place(edit,t1,1,480);
        SubjectStore.delete(edit,t1.id);
        Lesson roomChange=SubjectStore.saveEdited(edit,placedEdit.id,new Lesson("ignored",1,500,532," MUSIC ","N"),false);
        eq(t1.id,roomChange.subjectId,"room/time edit retains removed template link");
        eq(placedEdit.id,roomChange.id,"detail editor never replaces occurrence id");
        eq(1,SubjectStore.load(edit).size(),"non-name edits do not recreate missing subject");
        Lesson matches=SubjectStore.saveEdited(edit,placedEdit.id,new Lesson(null,1,500,535,"DANCE","D2"),false);
        eq(t2.id,matches.subjectId,"new name links existing normalized template");
        eq("D",named(SubjectStore.load(edit),"Dance").room,"editing occurrence does not change template");
        Lesson unrelated=SubjectStore.place(edit,t2,1,600);
        String oldEdits=SubjectStore.exportBackup(edit);
        rejects("overlap",()->SubjectStore.saveEdited(edit,placedEdit.id,new Lesson(null,1,605,631,"New subject","3"),true));
        eq(oldEdits,SubjectStore.exportBackup(edit),"invalid explicit creation has no side effects");
        Lesson candidate=new Lesson(null,1,500,536,"New subject","3");
        rejects("newSubject",()->SubjectStore.saveEdited(edit,placedEdit.id,candidate,false));
        eq(oldEdits,SubjectStore.exportBackup(edit),"canceled/unconfirmed name edit non-destructive");
        int editWrites=edisk.writes;
        Lesson renamedRow=SubjectStore.saveEdited(edit,placedEdit.id,candidate,true);
        eq(editWrites+1,edisk.writes,"create subject and save lesson with one preferences write");
        Subject created=named(SubjectStore.load(edit),"New subject");
        eq(created.id,renamedRow.subjectId,"explicit create links new template");
        eq(36,created.duration,"created template uses edited time span");eq("3",created.room,"created template uses room");
        eq(2,ScheduleStore.load(edit).size(),"only edited occurrence replaced");
        rejects("missing",()->SubjectStore.saveEdited(edit,"deleted",candidate,true));
        rejects("duplicate",()->SubjectStore.saveEdited(edit,null,new Lesson(unrelated.id,3,480,500,"Dance",""),true));
        Lesson manual=SubjectStore.saveEdited(edit,null,new Lesson(null,5,480,525,"Dance","New"),false);
        eq(t2.id,manual.subjectId,"brand new manual lesson links existing template");
        // A random value is chosen ONCE when creating a template. Existing colors, overrides,
        // persisted backups and all occurrences of that same subject stay consistent.
        List<Subject> palette=SubjectStore.load(edit);
        int last=palette.get(palette.size()-1).color;
        boolean noRepeat=true;for(int i=0;i<80;i++){int v=SubjectStore.randomColor(palette);noRepeat&= v>=0&&v<8&&v!=last;}
        ok(noRepeat,"new random colors bounded and avoid the last subject's color");
        Lesson freshColor=SubjectStore.saveEdited(edit,null,new Lesson(null,5,615,660,"Color sample",""),true);
        Subject sampled=SubjectStore.lookup(SubjectStore.load(edit),freshColor);
        ok(sampled.color>=0&&sampled.color<8&&sampled.color!=last,"new manual lesson uses random non-repeated palette entry");
        Lesson another=SubjectStore.place(edit,sampled,2,655);
        eq(sampled.color,SubjectStore.lookup(SubjectStore.load(new Host(edisk)),another).color,"same color across days/reopen");
        eq(t2.color,named(SubjectStore.load(edit),"Dance").color,"existing custom color unchanged");
        System.out.println("SubjectStoreTest: "+checked+" assertions passed (templates, planner, migration, backups).");
    }
}
