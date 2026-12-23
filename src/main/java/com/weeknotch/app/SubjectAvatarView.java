package com.weeknotch.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;

import java.text.BreakIterator;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A Telegram-style subject avatar. The stored palette index identifies the hue; there is
 * no random colour selection or storage/network access during binding or painting. */
final class SubjectAvatarView extends View {
    enum Kind {
        // Specific courses before broader topics (English literature, physical education,
        // geometry vs mathematics, and programming languages).
        SPORT(R.drawable.wn_subject_sport,.67f,"physical education|physical training|p e|pe|gym|sports?|athletics|физ ра|физра|физкульт@|физическ@ (?:культур@|воспитан@|подготов@)|спорт@|фк"),
        COMPUTING(R.drawable.wn_subject_computing,.68f,"computer science|computing|informatics|programming|coding|comp sci|cs|ict|it|python|javascript|информат@|инфа|инф|икт|программирован@|кодинг"),
        LITERATURE(R.drawable.wn_subject_literature,.62f,"literature|reading|literacy|литератур@|чтен@|литра|лит ра|лит"),
        GEOMETRY(R.drawable.wn_subject_geometry,.65f,"geometry|геометр@|геом"),
        STATISTICS(R.drawable.wn_subject_statistics,.62f,"statistics|probability|data science|статистик@|вероятност@"),
        MATH(R.drawable.wn_subject_math,.65f,"maths?|mathematic@|algebra|calculus|arithmetic|trigonometr@|математ@|алгебр@|арифмет@|тригонометр@|матан@|алг|мат"),
        PHYSICS(R.drawable.wn_subject_physics,.70f,"physics|mechanics|физик@|физ|механик@"),
        CHEMISTRY(R.drawable.wn_subject_chemistry,.66f,"chemistry|biochemistry|chem|хими@|биохими@|хим"),
        BIOLOGY(R.drawable.wn_subject_biology,.64f,"biology|life science|ecology|ботаник@|биолог@|экологи@|био"),
        GEOGRAPHY(R.drawable.wn_subject_geography,.62f,"geography|geology|earth science|географ@|геолог@|геогр"),
        ASTRONOMY(R.drawable.wn_subject_astronomy,.66f,"astronomy|astrophysics|астроном@|астрофизик@"),
        MEETING(R.drawable.wn_subject_meeting,.65f,"homeroom|form time|class meeting|class hour|ров|разговоры о важном|классн@ час|классн@ часа"),
        HISTORY(R.drawable.wn_subject_history,.63f,"history|истор@|ист"),
        RUSSIAN(R.drawable.wn_subject_russian,.63f,"russian|русск@|рус|ря"),
        ENGLISH(R.drawable.wn_subject_english,.63f,"english|esl|английск@|англ|анг"),
        LANGUAGES(R.drawable.wn_subject_languages,.66f,"languages?|french|spanish|german|italian|chinese|japanese|latin|foreign language|иностранн@|немецк@|французск@|испанск@|итальянск@|китайск@|японск@|латынь|родной язык|ин яз|иняз|нем яз"),
        ART(R.drawable.wn_subject_art,.63f,"art|arts|drawing|painting|изо|изобразительн@|рисован@|живопис@|мхк"),
        MUSIC(R.drawable.wn_subject_music,.64f,"music|choir|музык@|хор"),
        CIVICS(R.drawable.wn_subject_civics,.67f,"civics|social studies|social science|sociology|law|обществознан@|общество|социолог@|правовед@|право"),
        TECHNOLOGY(R.drawable.wn_subject_technology,.64f,"technology|engineering|woodwork|технолог@|труд|черчен@|робототехник@"),
        ECONOMICS(R.drawable.wn_subject_economics,.67f,"economics|finance|economic@|экономик@|финансов@"),
        HEALTH(R.drawable.wn_subject_health,.62f,"health|health education|safety|обж|обзр|безопасност@|первая помощь"),
        MONOGRAM(0,0,"");

        final int drawable;final float scale;final Pattern match;
        Kind(int resource,float size,String words){
            drawable=resource;scale=size;match=words.isEmpty()?null:Pattern.compile("(?:^| )(?:"+words.replace("@","[\\p{L}\\p{M}]*")+")(?= |$)");
        }
    }

    private static final Pattern SEPARATORS=Pattern.compile("[^\\p{L}\\p{M}\\p{N}]+");
    private static final Pattern WORD=Pattern.compile("\\p{L}[\\p{L}\\p{M}\\p{Nd}]*");
    private static final Typeface MONOGRAM_FONT=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    private final Paint disc=new Paint(Paint.ANTI_ALIAS_FLAG),ink=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    private final Rect textBounds=new Rect();
    final Kind kind;
    private final String initials;
    private final Drawable glyph;
    private final int topColor,bottomColor;
    private float cx,cy,radius,baseline;

    SubjectAvatarView(MainActivity host,SubjectStore.Subject subject){
        this(host,subject==null?"":subject.title,subject==null?0:subject.color);
    }
    SubjectAvatarView(Context ctx,String title,int paletteIndex){
        super(ctx);setTag("subject-avatar");setFocusable(false);setClickable(false);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        kind=kindFor(title);initials=kind==Kind.MONOGRAM?initialsFor(title):"";
        // An emoji-/symbol-only name also gets a real pictogram, not a tofu box or emoji avatar.
        int res=kind.drawable!=0?kind.drawable:initials.isEmpty()?R.drawable.wn_ph_notebook_fill:0;
        glyph=res==0?null:ctx.getDrawable(res).mutate();
        if(glyph!=null)glyph.setTint(Color.WHITE);
        int color=SubjectLibraryView.color(paletteIndex);
        float[] hsv=new float[3];Color.colorToHSV(color,hsv);
        float sat=clamp(hsv[1]+.28f,.61f,.88f);
        topColor=shade(hsv[0],sat,.177f);
        bottomColor=shade(hsv[0],Math.min(.94f,sat+.06f),.100f);
        ink.setColor(Color.WHITE);ink.setTextAlign(Paint.Align.CENTER);ink.setTypeface(MONOGRAM_FONT);
    }
    static Kind kindFor(String title){
        if(title==null||title.isEmpty())return Kind.MONOGRAM;
        String raw=Normalizer.normalize(title,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replace('ё','е').trim();
        if(raw.equals("c++")||raw.equals("c#"))return Kind.COMPUTING;
        String norm=SEPARATORS.matcher(raw).replaceAll(" ").trim();
        if(norm.isEmpty())return Kind.MONOGRAM;
        for(Kind v:Kind.values())if(v.match!=null&&v.match.matcher(norm).find())return v;
        return Kind.MONOGRAM;
    }
    static String initialsFor(String source){
        if(source==null||source.isEmpty())return "";
        Matcher m=WORD.matcher(Normalizer.normalize(source,Normalizer.Form.NFC));
        String first=null,last=null;
        while(m.find()){if(first==null)first=m.group();else last=m.group();}
        if(first==null)return "";
        // Take whole Unicode graphemes, not UTF-16 code units; skip punctuation/emoji.
        return initial(first)+(last==null?"":initial(last));
    }
    private static String initial(String word){
        BreakIterator chars=BreakIterator.getCharacterInstance(Locale.ROOT);
        chars.setText(word);int end=chars.next();
        String upper=(end==BreakIterator.DONE?word:word.substring(0,end)).toUpperCase(Locale.ROOT);
        // Some uppercase mappings expand (ß → SS); keep one letter per word.
        chars.setText(upper);int lim=chars.next();return lim==BreakIterator.DONE?upper:upper.substring(0,lim);
    }
    private static float clamp(float v,float lo,float hi){return Math.max(lo,Math.min(hi,v));}
    /** Preserve each hue and raise its chroma without making a pale disc that loses a white glyph.
     * With white, both endpoints and their RGB interpolation exceed 4.5:1 contrast. */
    private static int shade(float hue,float saturation,float maxLuminance){
        float low=0f,high=.96f;
        float[] hsv={hue,saturation,0f};
        for(int i=0;i<11;i++){hsv[2]=(low+high)*.5f;if(Color.luminance(Color.HSVToColor(hsv))<=maxLuminance)low=hsv[2];else high=hsv[2];}
        hsv[2]=low;return Color.HSVToColor(hsv);
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);float size=Math.min(w-getPaddingLeft()-getPaddingRight(),h-getPaddingTop()-getPaddingBottom());
        if(size<=0){radius=0;return;}
        radius=size*.5f;cx=(w+getPaddingLeft()-getPaddingRight())*.5f;cy=(h+getPaddingTop()-getPaddingBottom())*.5f;
        disc.setShader(new LinearGradient(cx-size*.30f,cy-size*.48f,cx+size*.28f,cy+size*.48f,topColor,bottomColor,Shader.TileMode.CLAMP));
        if(glyph!=null){
            float g=size*(kind==Kind.MONOGRAM?.60f:kind.scale)*.5f;
            glyph.setBounds(Math.round(cx-g),Math.round(cy-g),Math.round(cx+g),Math.round(cy+g));
        }else{
            ink.setTextSize(size*(initials.codePointCount(0,initials.length())==1?.43f:.365f));
            float width=ink.measureText(initials);if(width>size*.69f)ink.setTextSize(ink.getTextSize()*size*.69f/width);
            ink.getTextBounds(initials,0,initials.length(),textBounds);baseline=cy-(textBounds.top+textBounds.bottom)*.5f;
        }
    }
    @Override protected void onDraw(Canvas c){
        if(radius<=0)return;c.drawCircle(cx,cy,radius,disc);if(glyph!=null)glyph.draw(c);else c.drawText(initials,cx,baseline,ink);
    }
}
