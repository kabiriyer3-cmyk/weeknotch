package com.weeknotch.app;

import android.content.Context;
import android.graphics.*;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import static com.weeknotch.app.MainActivity.*;
import static com.weeknotch.app.AppearancePrefs.Config;
import static com.weeknotch.app.AppearancePrefs.Style;

/** A scrollable native Settings subpage. Its try-out dock is the same GlassPanel and
 * LiquidTabBar that draw the app's navigation, over an actual sharply patterned View.
 * Trying its tabs is local to this sample; the real navigation remains usable below. */
final class AppearanceSettingsView {
    final MainActivity a;
    GlassPanel previewPanel; LiquidTabBar previewNav;private int previewIndex=1;
    private final FrameLayout[] marks=new FrameLayout[3];
    private final LinearLayout[] choices=new LinearLayout[3], sliders=new LinearLayout[3];
    private final TextView[] values=new TextView[3];private final SeekBar[] ranges=new SeekBar[3];
    private final boolean[] tracking=new boolean[3];private TextView disabledNote,reset;
    private boolean syncing;
    AppearanceSettingsView(MainActivity host){a=host;}
    private String tr(String en,String ru){return a.tr(en,ru);}
    static String name(MainActivity a,Style s){switch(s){case FROSTED:return a.tr("Frosted glass","Матовое стекло");case SOLID:return a.tr("Solid","Без стекла");default:return a.tr("Liquid Glass","Жидкое стекло");}}
    private String detail(Style s){switch(s){
        case FROSTED:return tr("Softens details inside the lens.","Размывает детали внутри линзы.");
        case SOLID:return tr("An opaque tab indicator with no distortion.","Непрозрачная капсула вкладки без преломления.");
        default:return tr("A clear lens that bends the background.","Прозрачная линза, которая преломляет фон.");}}
    private void label(String t){a.child(a.body,a.text(t,14,MUTED,true),WRAP,18,3,18,7);}
    void render(){
        // Keep the optic sample visible WHILE the sliders are being adjusted. On a
        // short/landscape or large-text display it scrolls normally, leaving room for controls.
        View old=a.stack.findViewWithTag("appearance-pinned-preview");if(old!=null)a.stack.removeView(old);
        LinearLayout previewHost=a.body;
        if(a.getResources().getConfiguration().screenHeightDp>=550&&a.getResources().getConfiguration().fontScale<=1.55f){
            previewHost=a.column();previewHost.setTag("appearance-pinned-preview");int before=a.stack.indexOfChild(a.scroll);
            a.stack.addView(previewHost,Math.max(1,before),a.lp(-1,WRAP));
        }
        a.child(previewHost,a.text(tr("Live preview","Предпросмотр"),14,MUTED,true),WRAP,18,1,18,6);
        // Sample the same compact rail as the actual dock. The surrounding
        // patterned area remains visible and gives the lifted capsule room.
        final int gx=a.dp(22),gy=a.dp(DockMetrics.GUTTER_Y);
        FrameLayout stage=new FrameLayout(a){
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                if(previewPanel!=null&&View.MeasureSpec.getMode(widthSpec)!=View.MeasureSpec.UNSPECIFIED){
                    int w=View.MeasureSpec.getSize(widthSpec),rail=Math.max(1,Math.min(a.dp(a.barWidth()),w-2*a.dp(24)));
                    previewPanel.getLayoutParams().width=Math.min(w,rail+2*gx);
                    previewPanel.getLayoutParams().height=a.dp(a.dockHeight())+2*gy;
                }
                super.onMeasure(widthSpec,heightSpec);
            }
        };
        stage.setTag("appearance-preview");stage.setBackground(a.shape(0xff151923,18,BR));stage.setClipToOutline(true);
        a.child(previewHost,stage,96,5,0,5,0);
        Pattern source=new Pattern(a);source.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);stage.addView(source,a.f(-1,-1,Gravity.CENTER,0,0,0,0));
        previewPanel=new GlassPanel(a,source,40);previewPanel.enableElasticRail(gx,gy);
        FrameLayout.LayoutParams shell=a.f(-1,a.dockHeight(),Gravity.CENTER,0,0,0,0);shell.height+=2*gy;previewPanel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);stage.addView(previewPanel,shell);
        previewNav=new LiquidTabBar(a,previewPanel,previewIndex,i->previewIndex=i);previewNav.setTag("appearance-preview-nav");previewPanel.front.addView(previewNav,a.f(-1,-1,Gravity.CENTER,0,0,0,0));previewPanel.afterCapture=previewNav::backdropChanged;
        stage.setFocusable(true);stage.setContentDescription(tr("Live preview. Activate to move the lens without changing tabs.","Предпросмотр. Нажми, чтобы передвинуть линзу, не покидая настройки."));stage.setOnClickListener(v->{previewIndex=(previewIndex+1)%4;previewNav.select(previewIndex,true);});
        a.child(previewHost,a.text(tr("Drag the lens. Only the background bends.","Потяни линзу. Преломляется только фон."),12,DIM,false),WRAP,18,6,18,16);
        label(tr("Lens style","Стиль линзы"));LinearLayout styles=a.group();
        for(Style s:Style.values()){
            int ix=index(s);if(ix>0)a.line(styles,14,0);LinearLayout row=a.row();a.pad(row,14,9,13,9);row.setMinimumHeight(a.dp(62));row.setTag("appearance-preset-"+(s==Style.LIQUID?"liquid":s==Style.FROSTED?"frosted":"solid"));choices[ix]=row;styles.addView(row,a.lp(-1,WRAP));
            LinearLayout words=a.column();words.setGravity(Gravity.CENTER_VERTICAL);row.addView(words,new LinearLayout.LayoutParams(0,-2,1));TextView nm=a.text(name(a,s),15.5f,FG,true);words.addView(nm);
            TextView desc=a.text(detail(s),12.5f,DIM,false);a.pad(desc,0,3,8,0);words.addView(desc);
            marks[ix]=new FrameLayout(a);row.addView(marks[ix],a.lp(26,32));
            a.action(row,name(a,s)+". "+detail(s),()->{if(a.appearance.style!=s)a.changeAppearance(AppearancePrefs.preset(s),true);});
            row.setAccessibilityDelegate(new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo n){super.onInitializeAccessibilityNodeInfo(v,n);n.setClassName("android.widget.RadioButton");n.setCheckable(true);n.setChecked(a.appearance.style==s);}});
        }
        label(tr("Lens optics","Оптика линзы"));LinearLayout optics=a.group();
        addSlider(optics,0,tr("Transparency","Прозрачность"),tr("How much detail shows through the selected lens.","Сколько деталей видно сквозь линзу выбранной вкладки."),"transparency");
        addSlider(optics,1,tr("Refraction","Преломление"),tr("How much the lifted edge bends the background.","Как сильно край поднятой линзы искривляет фон."),"refraction");
        addSlider(optics,2,tr("Prism","Призма"),tr("Color fringes along edges inside the lens.","Цветная кайма на контрастных границах внутри линзы."),"prism");
        disabledNote=a.text(tr("The solid lens has no optical effects. Choose a glass style to adjust them.","У сплошной капсулы нет оптических эффектов. Чтобы их настроить, выбери стекло."),13,MUTED,false);
        a.child(a.body,disabledNote,WRAP,18,0,18,12);
        reset=a.center(tr("Reset appearance","Сбросить оформление"),14,ACCENT,true);reset.setTag("appearance-reset");reset.setBackground(a.shape(PANEL,18,BR));a.child(a.body,reset,48,14,0,14,7);
        a.action(reset,reset.getText().toString(),()->{a.changeAppearance(AppearancePrefs.defaults(),true);a.toast(tr("Default appearance restored","Оформление по умолчанию восстановлено"));});
        a.child(a.body,a.text(tr("Only the tab lens is reset. Your timetable stays the same.","Сбрасывается только оформление линзы. Расписание не изменится."),12,DIM,false),WRAP,18,0,18,9);
        label(tr("On launch","При запуске"));
        LinearLayout launch=a.group();
        LiquidSwitch enabled=a.toggleRow(launch,tr("Play intro","Заставка"),LaunchFold.enabled(a),
                value->LaunchFold.setEnabledForLaunch(a,value));
        enabled.setTag("appearance-intro");
        TextView replay=a.setting(launch,tr("Preview intro","Посмотреть заставку"),"","right",a::playIntro);
        ((View)replay.getParent()).setTag("appearance-intro-preview");
        sync(a.appearance);applyMaterial(a.appearance);previewPanel.post(previewPanel::refresh);
    }
    private static int index(Style s){return s==Style.LIQUID?0:s==Style.FROSTED?1:2;}
    private static int value(Config c,int i){return i==0?c.transparency:i==1?c.refraction:c.prism;}
    private void addSlider(LinearLayout group,int ix,String label,String description,String slug){
        if(ix>0)a.line(group,14,0);LinearLayout block=a.column();a.pad(block,14,12,14,2);group.addView(block,a.lp(-1,WRAP));sliders[ix]=block;
        LinearLayout row=a.row();block.addView(row,a.lp(-1,WRAP));TextView nm=a.grow(row,label,15.5f,FG,true);values[ix]=a.text("",13,ACCENT,true);values[ix].setFontFeatureSettings("tnum");values[ix].setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);row.addView(values[ix]);
        TextView info=a.text(description,12.5f,DIM,false);a.pad(info,0,3,0,0);block.addView(info);
        SeekBar range=new IOSSlider(a);ranges[ix]=range;range.setTag("appearance-"+slug);range.setId(View.generateViewId());nm.setLabelFor(range.getId());
        range.setContentDescription(label);block.addView(range,a.lp(-1,48));
        range.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onStartTrackingTouch(SeekBar s){tracking[ix]=true;}
            @Override public void onProgressChanged(SeekBar s,int progress,boolean user){
                if(syncing||!user||a.appearance.style==Style.SOLID)return;Config c=a.appearance;
                c=ix==0?c.withTransparency(progress):ix==1?c.withRefraction(progress):c.withPrism(progress);
                // A pointer drag writes once on release; keyboard/TalkBack adjustments commit immediately.
                a.changeAppearance(c,!tracking[ix]);
            }
            @Override public void onStopTrackingTouch(SeekBar s){tracking[ix]=false;a.persistAppearance();}
        });
    }
    void applyMaterial(Config c){if(previewPanel!=null)previewPanel.setAppearance(c);if(previewNav!=null)previewNav.setAppearance(c);}
    void sync(Config c){
        if(reset==null)return;syncing=true;boolean available=c.style!=Style.SOLID;
        try{
            for(int i=0;i<3;i++){
                boolean chosen=i==index(c.style);if(choices[i].isSelected()!=chosen||marks[i].getChildCount()==0){
                    choices[i].setSelected(chosen);marks[i].removeAllViews();
                    if(chosen){View ck=a.glyph("check",0xff121c28,15);ck.setBackground(a.shape(0xffa8ccff,12,0));ck.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);marks[i].addView(ck,a.f(22,22,Gravity.CENTER,0,0,0,0));}
                    else{View ring=new View(a);ring.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);ring.setBackground(a.shape(Color.TRANSPARENT,11,0xff4e5157));marks[i].addView(ring,a.f(19,19,Gravity.CENTER,0,0,0,0));}
                }
                int n=value(c,i);if(ranges[i].getProgress()!=n)ranges[i].setProgress(n);
                String pct=n+"%";if(!pct.contentEquals(values[i].getText()))values[i].setText(pct);
                if(ranges[i].isEnabled()!=available)ranges[i].setEnabled(available);
                // Dim the explanatory text and track, not the opaque white knob.
                for(int j=0;j<sliders[i].getChildCount()-1;j++)sliders[i].getChildAt(j).setAlpha(available?1f:.64f);
                if(Build.VERSION.SDK_INT>=30)ranges[i].setStateDescription(available?pct:tr("Off in Solid","Недоступно без стекла"));
            }
            disabledNote.setVisibility(available?View.GONE:View.VISIBLE);
            boolean changed=!c.equals(AppearancePrefs.defaults());reset.setEnabled(changed);reset.setAlpha(changed?1f:.48f);
        }finally{syncing=false;}
    }
    /** A real, stationary, high-contrast substrate for judging optical displacement.
     * It is decorative calibration ink, never user timetable data or a pre-rendered bar. */
    private static final class Pattern extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private final Path path=new Path();private final float d;
        private LinearGradient surface;
        Pattern(Context c){super(c);d=getResources().getDisplayMetrics().density;}
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){if(w>0)surface=new LinearGradient(0,0,w,h,new int[]{0xff11151f,0xff24364a,0xff141923},new float[]{0f,.62f,1f},Shader.TileMode.CLAMP);}
        @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight();p.setStyle(Paint.Style.FILL);p.setColor(0xffffffff);p.setShader(surface);c.drawRect(0,0,w,h,p);p.setShader(null);
            p.setColor(0xff33414f);p.setStrokeWidth(Math.max(1,.6f*d));for(float x=11*d;x<w;x+=23*d)c.drawLine(x,0,x,h,p);
            for(float y=12*d;y<h;y+=18*d)c.drawLine(0,y,w,y,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);
            for(int i=0;i<3;i++){float y=h*(.51f+i*.12f);p.setColor(i==0?0xffa0c9f7:i==1?0xff67abca:0xff7c819d);p.setStrokeWidth((i==0?2.45f:1.55f)*d);
                path.rewind();path.moveTo(-2*d,y+.13f*h);path.cubicTo(.17f*w,y+.24f*h,.25f*w,y-.57f*h,.46f*w,y-.17f*h);path.cubicTo(.67f*w,y+.22f*h,.78f*w,y-.03f*h,w+2*d,y-.51f*h);c.drawPath(path,p);}
        }
    }
}
