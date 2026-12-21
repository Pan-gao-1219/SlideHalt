package cn.zhihua.focus;

import android.os.Bundle;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.*;

public final class DemoActivity extends Screen {
    static volatile boolean visible;
    private TextView tip;
    private LinearLayout pager;
    private float start, startX;
    private int page;
    @Override protected void onResume(){ visible=true; super.onResume(); }
    @Override protected void onPause(){ visible=false; super.onPause(); }
    @Override protected void onStop(){super.onStop();LockControls.removeBackgroundCard(this);}
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        pager=box(false);pager.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xff092f28,BRAND,0xff17634e}));
        // Android 9 drops scroll callbacks from containers excluded from the accessibility tree.
        pager.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        pager.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo i){
                super.onInitializeAccessibilityNodeInfo(v,i);
                i.setClassName("androidx.viewpager.widget.ViewPager");
                i.setScrollable(true);
            }
        });
        LinearLayout wrap=box(false);wrap.setPadding(dp(22),dp(18),dp(18),dp(20));
        pager.addView(wrap,MATCH,MATCH);
        LinearLayout bar=box(true); attach(wrap,bar,0);
        bar.addView(button(getString(R.string.leave),MILK,0x24ffffff,v->finish()));
        TextView title=text(getString(R.string.demo),17,MILK,true); title.setGravity(Gravity.CENTER);flex(bar,title);
        bar.addView(text(getString(R.string.demo_only),13,0xffcde9d7,false));
        LinearLayout center=box(true);wrap.addView(center,new LinearLayout.LayoutParams(MATCH,0,1));
        LinearLayout body=box(false);flex(center,body);
        ImageView brand=new ImageView(this);
        brand.setImageDrawable(getDrawable(getResources().getIdentifier("mark","drawable",getPackageName())));
        body.addView(brand,dp(72),dp(72));
        attach(body,text(getString(R.string.demo_title),25,MILK,true),22);
        tip=text(getString(R.string.demo_tip),15,0xffe1f3de,false);
        attach(body,tip,14);
        LinearLayout actions=box(false); center.addView(actions,dp(54),WRAP);
        for(String name:new String[]{getString(R.string.like),getString(R.string.comment),getString(R.string.save_video),getString(R.string.share)}) {
            TextView t=text(name,14,MILK,false); t.setGravity(Gravity.CENTER);t.setBackground(pill(0x22ffffff,22));
            t.setMinHeight(dp(50));attach(actions,t,16);
        }
        TextView footer=text(getString(R.string.practice_help),13,0xffc7e4d3,false);
        footer.setContentDescription(getString(R.string.short_player));
        attach(wrap,footer,20);
        content(pager,true);
    }
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if(focused && pager!=null) announcePage(0);
    }
    private void announcePage(int delta) {
        AccessibilityEvent e=AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_SCROLLED);
        e.setClassName("androidx.viewpager.widget.ViewPager");
        e.setPackageName(getPackageName()); e.setSource(pager);
        e.setItemCount(1000);e.setFromIndex(page);e.setToIndex(page);
        e.setScrollY(page*pager.getHeight());
        e.setMaxScrollY(999*pager.getHeight());
        e.setScrollDeltaX(0);e.setScrollDeltaY(delta);
        pager.getParent().requestSendAccessibilityEvent(pager,e);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if(event.getActionMasked()==MotionEvent.ACTION_DOWN) {start=event.getY(); startX=event.getX();}
        float dy=start-event.getY();
        if(event.getActionMasked()==MotionEvent.ACTION_UP && Math.abs(dy)>dp(58)
                && Math.abs(dy)>Math.abs(event.getX()-startX)) {
            page++;
            tip.setText(getString(R.string.next_page,page+1));
            announcePage(dy>0 ? pager.getHeight() : -pager.getHeight());
        }
        return super.dispatchTouchEvent(event);
    }
}
