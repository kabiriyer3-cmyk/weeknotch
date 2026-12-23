package com.weeknotch.app;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import static com.weeknotch.app.AppearancePrefs.*;

/** Separate preference files, cold-context reads, corrupt values, clamping and reset isolation. */
public final class AppearancePrefsTest {
    private static int checked;
    private static void ok(boolean v,String m){checked++;if(!v)throw new AssertionError(m);}
    private static void is(Config c,Style s,int t,int r,int p,String m) {
        ok(c!=null && c.style==s && c.transparency==t && c.refraction==r && c.prism==p,m+" ("+c+")");
    }
    static final class File implements SharedPreferences {
        final Map<String,Object> data=new HashMap<>();
        int writes,lastKeyCount;
        public String getString(String k,String d){Object x=data.get(k);return x==null?d:(String)x;}
        public boolean getBoolean(String k,boolean d){Object x=data.get(k);return x==null?d:(Boolean)x;}
        public Editor edit(){return new Editor(){
            Map<String,Object> pending=new HashMap<>();
            public Editor putString(String k,String v){pending.put(k,v);return this;}
            public Editor putBoolean(String k,boolean v){pending.put(k,v);return this;}
            public void apply(){data.putAll(pending);lastKeyCount=pending.size();writes++;}
        };}
    }
    static final class Host extends Context {
        final Map<String,File> disk; int broadcasts;
        Host(Map<String,File> disk){this.disk=disk;}
        public String getPackageName(){return "com.weeknotch.glass";}
        public File getSharedPreferences(String name,int mode){
            if(mode!=Context.MODE_PRIVATE)throw new AssertionError("non-private prefs");
            if(!disk.containsKey(name))disk.put(name,new File());
            return disk.get(name);
        }
        public void sendBroadcast(Intent i){broadcasts++;}
    }

    public static void main(String[] args) {
        Map<String,File> disk=new HashMap<>();
        Host ctx=new Host(disk);
        // Existing v1.1 user with data and non-default global preferences before adding the feature.
        ScheduleStore.save(ctx,new ArrayList<ScheduleEngine.Lesson>(ScheduleStore.demo()));
        SubjectStore.upsert(ctx,new SubjectStore.Subject(null,"舞蹈 / Dance","Studio 2",36,6));
        ScheduleStore.setTheme(ctx,"light");ScheduleStore.setLanguage(ctx,"ru");
        ScheduleStore.set24Hour(ctx,false);ScheduleStore.setBellsEnabled(ctx,true);
        String backup=SubjectStore.exportBackup(ctx);
        File originalPrefs=disk.get("weeknotch_v1");
        Map<String,Object> original=new HashMap<>(originalPrefs.data);
        int originalWrites=originalPrefs.writes, originalBroadcasts=ctx.broadcasts;
        ok(disk.size()==1,"v1.1 data uses original file only");

        is(load(ctx),Style.LIQUID,84,62,22,"initial upgrade defaults");
        File optics=disk.get("weeknotch_appearance_v1");
        ok(optics!=null && optics.writes==0 && disk.size()==2,"read-only defaults for existing installs");
        is(defaults(),Style.LIQUID,84,62,22,"reset target");
        is(preset(Style.FROSTED),Style.FROSTED,64,40,12,"frosted visibly different");
        is(preset(Style.SOLID),Style.SOLID,0,0,0,"solid has no optics");
        ok(!defaults().equals(preset(Style.FROSTED)),"different presets distinguishable");
        ok(defaults().equals(new Config(Style.LIQUID,84,62,22)),"value equality");
        ok(defaults().hashCode()==new Config(Style.LIQUID,84,62,22).hashCode(),"equal hash");
        is(new Config(null,-5,Integer.MAX_VALUE,100),Style.LIQUID,0,100,100,"null style safe fallback");
        is(new Config(Style.SOLID,100,39,14),Style.SOLID,0,0,0,"solid ignores all sliders");

        Config preview=defaults().withTransparency(17).withRefraction(90).withPrism(5);
        is(defaults(),Style.LIQUID,84,62,22,"config snapshots are immutable");
        is(preview,Style.LIQUID,17,90,5,"independent slider preview");
        is(load(ctx),Style.LIQUID,84,62,22,"preview does not silently persist");
        save(ctx,preview);
        ok(optics.writes==1 && optics.lastKeyCount==1 && optics.data.size()==1,"one value update");
        ok("v1|liquid|17|90|5".equals(optics.data.get("config")),"stable locale-independent wire form");
        save(ctx,new Config(Style.LIQUID,17,90,5));
        ok(optics.writes==1,"same result does not write storage twice");
        Host cold=new Host(disk);is(load(cold),Style.LIQUID,17,90,5,"cold restart restores custom sliders");
        is(selectStyle(cold,Style.FROSTED),Style.FROSTED,64,40,12,"switch applies complete preset");
        save(cold,load(cold).withTransparency(80));is(load(ctx),Style.FROSTED,80,40,12,"only chosen slider changes");
        is(selectStyle(cold,Style.FROSTED),Style.FROSTED,64,40,12,"reapplying preset resets modified values");
        selectStyle(cold,Style.SOLID);is(load(new Host(disk)),Style.SOLID,0,0,0,"solid persists");
        int n=optics.writes;
        save(cold,load(cold).withPrism(100).withRefraction(33).withTransparency(77));
        ok(n==optics.writes,"solid cannot falsely accumulate active effects");
        selectStyle(cold,Style.LIQUID);

        int[] inputs={Integer.MIN_VALUE,-200,-1,0,1,16,50,99,100,101,Integer.MAX_VALUE};
        for(Style s:Style.values())for(int input:inputs){
            int expect=s==Style.SOLID?0:Math.min(100,Math.max(0,input));
            Config base=preset(s);
            is(base.withTransparency(input),s,expect,base.refraction,base.prism,"clamp T "+input);
            is(base.withRefraction(input),s,base.transparency,expect,base.prism,"clamp R "+input);
            is(base.withPrism(input),s,base.transparency,base.refraction,expect,"clamp P "+input);
        }
        optics.data.put("config","v1|frosted|999999999999999999999999999999|-999999999999999|oops");
        is(load(ctx),Style.FROSTED,100,0,12,"saturating overflow and individual fallback");
        optics.data.put("config","v1|frosted||+42|00");
        is(load(ctx),Style.FROSTED,64,42,0,"missing field falls back, valid siblings preserved");
        optics.data.put("config","v1|solid|87|??|98");is(load(ctx),Style.SOLID,0,0,0,"corrupt solid still opaque");
        String[] invalid={"v2|liquid|1|2|3","v1|???|1|2|3","v1|liquid|1|2",
                "v1|liquid|1|2|3|4","",new String(new char[5000])};
        for(String bad:invalid){optics.data.put("config",bad);is(load(ctx),Style.LIQUID,84,62,22,"invalid wire fallback");}
        optics.data.put("config",Boolean.TRUE);is(load(ctx),Style.LIQUID,84,62,22,"wrong storage type fallback");
        is(reset(ctx),Style.LIQUID,84,62,22,"reset recovers invalid persisted type");
        ok("v1|liquid|84|62|22".equals(optics.data.get("config")),"reset repairs corrupt data");
        try{save(ctx,null);throw new AssertionError("null save accepted");}
        catch(IllegalArgumentException expected){ok(true,"invalid write refused");}
        is(load(new Host(disk)),Style.LIQUID,84,62,22,"reset survives next launch");
        ok(originalWrites==originalPrefs.writes && original.equals(originalPrefs.data),"no schedule/settings writes during optical changes");
        ok(ctx.broadcasts==originalBroadcasts && cold.broadcasts==0,"no bell or widget rescheduling side effects");
        ok(backup.equals(SubjectStore.exportBackup(new Host(disk))),"templates/lessons/JSON unchanged");
        ok("ru".equals(ScheduleStore.language(cold)) && "light".equals(ScheduleStore.theme(cold))
                && !ScheduleStore.is24Hour(cold) && ScheduleStore.bellsEnabled(cold),"existing app preferences untouched");
        System.out.println("AppearancePrefsTest: "+checked+" assertions passed (clamps, presets, persistence and isolation).");
    }
}
