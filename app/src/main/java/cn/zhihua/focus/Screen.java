package cn.zhihua.focus;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.*;
import android.widget.*;

abstract class Screen extends Activity {
    // These colors follow the system palette when the activity is recreated.
    static int BG,INK,PRIMARY,MUTED,SURFACE,PALE,SOFT,FAINT,RULE,LINK,HONEY,AMBER,NEGATIVE;
    static final int BRAND=0xff105445, LIME=0xffdaf895, MILK=0xffffffff;
    static final int MATCH=-1, WRAP=-2;
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppLanguage.localized(base));
    }
    boolean english() { return AppLanguage.english(this); }
    String appsCount(int n) { return getResources().getQuantityString(R.plurals.apps,n,n); }
    boolean isNight() {
        return (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                ==android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }
    int tone(int day,int night) { return isNight()?night:day; }
    @Override protected void onCreate(android.os.Bundle state) {
        super.onCreate(state);
        BG=tone(0xfff4f6f0,0xff0c1915);INK=tone(0xff142f29,0xffeff8f1);
        PRIMARY=tone(BRAND,0xffa2e6bd);LINK=PRIMARY;
        MUTED=tone(0xff526861,0xffaec5ba); SURFACE=tone(MILK,0xff182b24);
        PALE=tone(0xffe6f0e9,0xff244638);SOFT=tone(0xffe9efe7,0xff11221c);
        FAINT=tone(0xff81998c,0xff829f91);RULE=tone(0xffe4ece4,0xff2b4037);
        HONEY=tone(0xfffff3de,0xff423223);AMBER=tone(0xffb1650a,0xffffc071);
        NEGATIVE=tone(0xffb23b49,0xffff919b);
    }
    static Typeface weight(int value) {
        return Typeface.create(Typeface.DEFAULT,value,false);
    }
    void shadow(View v,float dp) {
        v.setElevation(dp(dp));
        v.setOutlineSpotShadowColor(0x37214936);
        v.setOutlineAmbientShadowColor(0x2a0c3426);
    }
    int dp(float v){ return Math.round(v*getResources().getDisplayMetrics().density); }
    LinearLayout box(boolean row) {
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        v.setGravity(row ? Gravity.CENTER_VERTICAL : Gravity.START);
        return v;
    }
    GradientDrawable pill(int color,float radius) {
        GradientDrawable d=new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    TextView text(String value, int size, int color, boolean bold) {
        TextView t=new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color); t.setIncludeFontPadding(false);
        t.setLineSpacing(dp(3),1);t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG); t.setGravity(Gravity.CENTER_VERTICAL);
        if(bold) t.setTypeface(weight(size>=20?750:600));
        return t;
    }
    TextView button(String value,int fg,int bg,View.OnClickListener click) {
        TextView b=text(value,15,fg,true);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x243e9165),pill(bg,15),null));
        b.setGravity(Gravity.CENTER); b.setPadding(dp(12),dp(8),dp(12),dp(8));
        b.setMinHeight(dp(48)); b.setOnClickListener(click); b.setFocusable(true);
        b.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo i) {
                super.onInitializeAccessibilityNodeInfo(v,i);
                i.setClassName(Button.class.getName());
            }
        });
        return b;
    }
    void attach(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(MATCH,WRAP);
        lp.topMargin=dp(top);
        parent.addView(child,lp);
    }
    void flex(LinearLayout row,View child) {
        row.addView(child,new LinearLayout.LayoutParams(0,WRAP,1));
    }
    void content(View root, boolean dark) {
        getWindow().setStatusBarColor(dark?BRAND:BG);
        getWindow().setNavigationBarColor(dark?BRAND:SURFACE);
        if(Build.VERSION.SDK_INT>=29) getWindow().setNavigationBarContrastEnforced(false);
        getWindow().getDecorView().setSystemUiVisibility(dark || isNight() ? 0 :
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if(Build.VERSION.SDK_INT>=30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v,i)->{
                Insets in=i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                int bottom=Math.max(in.bottom,i.getInsets(WindowInsets.Type.ime()).bottom);
                v.setPadding(in.left,in.top,in.right,bottom);
                return i;
            });
        }
        setContentView(root);
    }
}
