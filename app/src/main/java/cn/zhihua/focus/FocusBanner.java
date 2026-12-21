package cn.zhihua.focus;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;

/** A short, touch-through reminder. Lives only while the accessibility service is running. */
final class FocusBanner {
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final AccessibilityService context;
    private final WindowManager wm;
    private View current;
    private final BannerTime timer=new BannerTime();
    private final Runnable dismiss=this::expire;
    volatile String state="idle";
    volatile int drawn;

    FocusBanner(AccessibilityService c) {
        context=c;
        wm=c.getSystemService(WindowManager.class);
    }
    void expire() {
        if(current!=null && timer.remaining(SystemClock.elapsedRealtime())==0) hide();
    }
    void hide() {
        timer.clear();
        detach();
    }
    private void detach() {
        ui.removeCallbacks(dismiss);
        View old=current;
        current=null;
        if(old!=null) {
            try { wm.removeViewImmediate(old); } catch(IllegalArgumentException alreadyGone) { }
        }
        if(old!=null) state=state.equals("attached")?"undrawn":"hidden";
    }

    static class Panel extends LinearLayout {
        private final TextView heading,secondary;
        private int dp(int units){return Math.round(units*getResources().getDisplayMetrics().density);}
        Panel(Context context) {
            super(context);
            setOrientation(LinearLayout.HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(16),dp(14),dp(16),dp(14));
            GradientDrawable panel=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{0xff092e26,Screen.BRAND,0xff15664e});
            panel.setCornerRadius(dp(21));
            panel.setStroke(dp(1),0x32abe6b8);
            setBackground(panel);
            ImageView icon=new ImageView(context);
            icon.setImageDrawable(context.getDrawable(getResources().getIdentifier("mark","drawable",context.getPackageName())));
            addView(icon,dp(40),dp(40));
            LinearLayout words=new LinearLayout(context);
            words.setOrientation(LinearLayout.VERTICAL);
            words.setPadding(dp(13),0,0,0);
            addView(words,new LinearLayout.LayoutParams(0,-2,1));
            heading=new TextView(context);
            heading.setTextColor(Color.WHITE);
            heading.setTextSize(16);heading.setTypeface(Typeface.DEFAULT_BOLD);
            heading.setMaxLines(2);heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
            words.addView(heading);
            secondary=new TextView(context);
            secondary.setTextSize(14);secondary.setTextColor(0xffe1f3de);
            secondary.setPadding(0,dp(3),0,0);
            secondary.setLineSpacing(dp(2),1);
            secondary.setMaxLines(5);secondary.setEllipsize(android.text.TextUtils.TruncateAt.END);
            words.addView(secondary);
        }
        void bind(String title,String detail) {
            heading.setText(getContext().getString(R.string.title)+"  ·  "+title);
            secondary.setText(detail);
        }
    }

    void show(String title,String detail,long issued,boolean success,Runnable onDrawn) {
        expire();
        if(!timer.begin(issued,SystemClock.elapsedRealtime(),onDrawn!=null,success,detail.length())) return;
        detach();
        int screenWidth=context.getResources().getDisplayMetrics().widthPixels;
        float unit=context.getResources().getDisplayMetrics().density;
        int width=Math.min(Math.round(374*unit),screenWidth-Math.round(32*unit));
        if(width<=0) {timer.clear();state="no-space";return;}
        Context localized=AppLanguage.localized(context);
        Panel row=new Panel(localized) {
            boolean reported;
            @Override protected void dispatchDraw(Canvas canvas) {
                super.dispatchDraw(canvas);
                if(!reported && current==this && isShown()) {
                    reported=true;
                    drawn++;
                    state="drawn";
                    if(onDrawn!=null) onDrawn.run();
                }
            }
        };
        row.bind(title,detail);
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(width,-2,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT);
        lp.setTitle("ZhihuaFocusBanner");
        lp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;
        lp.y=Math.round(52*unit);
        current=row;
        state="attaching";
        try {
            wm.addView(row,lp);
            state="attached";
            ui.postDelayed(dismiss,timer.remaining(SystemClock.elapsedRealtime()));
        } catch(RuntimeException unavailable) {
            hide();
            state="overlay-error";
            Toast.makeText(context,localized.getString(R.string.title)+" · "+title+"\n"+detail,Toast.LENGTH_LONG).show();
        }
    }
}
