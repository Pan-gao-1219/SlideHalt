package cn.zhihua.sample;

import android.app.Activity;
import android.os.Bundle;
import android.view.*;
import android.view.accessibility.*;
import android.widget.*;

public class Sample extends Activity {
    private String scenario;
    private FrameLayout page;
    private int index;
    private float startX,startY;

    private void label(String text,int x,int y,int w) {
        float density=getResources().getDisplayMetrics().density;
        TextView t=new TextView(this);t.setText(text);t.setTextSize(15);
        t.setGravity(Gravity.CENTER);t.setBackgroundColor(0xffc1dcda);
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams((int)(w*density),(int)(48*density));
        p.leftMargin=(int)(x*density);p.topMargin=(int)(y*density);
        page.addView(t,p);
    }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        boolean en=getIntent().getBooleanExtra("english",false);
        scenario=getIntent().getStringExtra("case");
        if(scenario==null) scenario="feed";
        page=new FrameLayout(this);
        page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        page.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo i){
                super.onInitializeAccessibilityNodeInfo(v,i);
                i.setScrollable(true);
                i.setClassName(scenario.equals("list")?"android.widget.ListView":"androidx.viewpager.widget.ViewPager");
            }
        });
        if(!scenario.equals("list") && !scenario.equals("chat")) {
            View video=new View(this);
            video.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            video.setAccessibilityDelegate(new View.AccessibilityDelegate(){
                @Override public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo i){
                    super.onInitializeAccessibilityNodeInfo(v,i);
                    i.setClassName("android.view.SurfaceView");
                }
            });
            page.addView(video,-1,-1);
        }
        label(scenario,8,48,108);
        if(!scenario.equals("sparse") && !scenario.equals("list")) {
            label(en?"Like, 123":"点赞 123",278,300,72);label(en?"Comments":"评论",278,369,72);
            label(en?"Save":"收藏",278,438,72);label(en?"Share":"分享",278,507,72);
            label(en?"For you":"推荐",170,48,76);label(en?"Following":"关注",90,48,70);
        }
        if(scenario.equals("course")) label(en?"Course outline":"课程目录",8,540,130);
        if(scenario.equals("chat")) label(en?"Send message":"发送",8,615,72);
        if(scenario.equals("album")) label(en?"View original":"查看原图",8,618,130);
        if(scenario.equals("list")) for(int i=0;i<8;i++) label(en?"Save  Comment  Share":"收藏  评论  分享",18,110+i*65,310);
        setContentView(page);
        if(scenario.equals("race")) page.postDelayed(()->{
            page.removeAllViews();label(en?"Send message":"发送",8,615,72);
            page.sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
        },270);
    }
    @Override public void onBackPressed() {
        if(!scenario.equals("sticky")) finish();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){startY=e.getY();startX=e.getX();}
        if(e.getActionMasked()==MotionEvent.ACTION_UP) {
            AccessibilityEvent ev=AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_SCROLLED);
            boolean list=scenario.equals("list");
            ev.setClassName(list ? "android.widget.ListView" : "androidx.viewpager.widget.ViewPager");
            ev.setPackageName(getPackageName());ev.setSource(page);
            ev.setFromIndex(++index);ev.setToIndex(index+(list?7:0));ev.setItemCount(100);
            boolean horizontal=Math.abs(startX-e.getX())>Math.abs(startY-e.getY());
            ev.setMaxScrollX(horizontal ? page.getWidth()*99 : 0);
            ev.setMaxScrollY(horizontal ? 0 : page.getHeight()*99);
            ev.setScrollY(horizontal ? 0 : index*page.getHeight());
            ev.setScrollDeltaY((int)(startY-e.getY()));ev.setScrollDeltaX((int)(startX-e.getX()));
            page.getParent().requestSendAccessibilityEvent(page,ev);
        }
        return super.dispatchTouchEvent(e);
    }
}
