package com.weeknotch.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Optical appearance only: independent of the timetable, subjects, day/night theme,
 * language, bell reminders and the portable timetable JSON.
 */
public final class AppearancePrefs {
    private static final String FILE = "weeknotch_appearance_v1";
    private static final String KEY = "config";
    public static final int MIN = 0, MAX = 100;
    private AppearancePrefs() {}

    public enum Style {
        LIQUID("liquid"), FROSTED("frosted"), SOLID("solid");
        private final String wire;
        Style(String wire) { this.wire = wire; }
        private static Style read(String wire) {
            for (Style s : values()) if (s.wire.equals(wire)) return s;
            return null;
        }
    }

    public static final class Config {
        public final Style style;
        /** 0 = opaque; higher values show more of the backdrop. Not an Android alpha. */
        public final int transparency;
        /** Strength of backdrop distortion and of subtle RGB separation, respectively. */
        public final int refraction, prism;

        public Config(Style style, int transparency, int refraction, int prism) {
            this.style = style == null ? Style.LIQUID : style;
            boolean solid = this.style == Style.SOLID;
            this.transparency = solid ? 0 : clamp(transparency);
            this.refraction = solid ? 0 : clamp(refraction);
            this.prism = solid ? 0 : clamp(prism);
        }
        public Config withTransparency(int n) { return new Config(style,n,refraction,prism); }
        public Config withRefraction(int n) { return new Config(style,transparency,n,prism); }
        public Config withPrism(int n) { return new Config(style,transparency,refraction,n); }
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Config)) return false;
            Config o = (Config) other;
            return style == o.style && transparency == o.transparency && refraction == o.refraction && prism == o.prism;
        }
        public int hashCode() {
            return ((style.ordinal()*101 + transparency)*101 + refraction)*101 + prism;
        }
        @Override public String toString() { return style.wire + "/" + transparency + "/" + refraction + "/" + prism; }
    }

    private static final Config LIQUID = new Config(Style.LIQUID,84,62,22);
    private static final Config FROSTED = new Config(Style.FROSTED,64,40,12);
    private static final Config SOLID = new Config(Style.SOLID,0,0,0);

    private static int clamp(int x) { return Math.max(MIN,Math.min(MAX,x)); }
    public static Config defaults() { return LIQUID; }
    public static Config preset(Style style) {
        return style == Style.SOLID ? SOLID : style == Style.FROSTED ? FROSTED : LIQUID;
    }

    private static String encode(Config c) {
        return "v1|" + c.style.wire + "|" + c.transparency + "|" + c.refraction + "|" + c.prism;
    }
    /** Saturating parse: untrusted old values can't overflow or leak invalid shader inputs. */
    private static int number(String s,int fallback) {
        if (s.isEmpty()) return fallback;
        char first=s.charAt(0);
        boolean negative=first=='-';
        int i=(negative || first=='+')?1:0, v=0;
        if (i==s.length()) return fallback;
        for (;i<s.length();i++) {
            int digit=s.charAt(i)-'0';
            if (digit<0 || digit>9) return fallback;
            if (v<MAX) v=Math.min(MAX,v*10+digit);
        }
        return negative ? MIN : v;
    }
    private static Config decode(String raw) {
        if (raw==null || raw.length()>160) return defaults();
        String[] parts=raw.split("\\|",-1);
        if (parts.length!=5 || !"v1".equals(parts[0])) return defaults();
        Style type=Style.read(parts[1]);
        if (type==null) return defaults();
        Config d=preset(type);
        return new Config(type,number(parts[2],d.transparency),number(parts[3],d.refraction),number(parts[4],d.prism));
    }
    private static SharedPreferences prefs(Context context) {
        if (context==null) throw new IllegalArgumentException("context");
        return context.getSharedPreferences(FILE,Context.MODE_PRIVATE);
    }
    private static String read(SharedPreferences p) {
        try { return p.getString(KEY,null); }
        catch (ClassCastException corrupt) { return null; }
    }
    public static Config load(Context context) { return decode(read(prefs(context))); }

    /** One atomic preference value, not one write per slider. Call after a gesture commits. */
    public static synchronized Config save(Context context,Config config) {
        if (config==null) throw new IllegalArgumentException("appearance");
        SharedPreferences p=prefs(context);
        String canonical=encode(config);
        if (!canonical.equals(read(p))) p.edit().putString(KEY,canonical).apply();
        return config;
    }
    /** Selecting a named preset intentionally sets all three sliders to its defaults. */
    public static Config selectStyle(Context context,Style style) { return save(context,preset(style)); }
    /** Appearance only. Reset cannot remove schedules, subjects, reminders or locale choices. */
    public static Config reset(Context context) { return save(context,defaults()); }
}
