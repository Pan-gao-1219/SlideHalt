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
        bar.addView(button("退出",MILK,0x24ffffff,v->finish()));
        TextView title=text("试滑练习",17,MILK,true); title.setGravity(Gravity.CENTER);flex(bar,title);
        bar.addView(text("仅演示",13,0xffcde9d7,false));
        LinearLayout center=box(true);wrap.addView(center,new LinearLayout.LayoutParams(MATCH,0,1));
        LinearLayout body=box(false);flex(center,body);
        ImageView brand=new ImageView(this);
        brand.setImageDrawable(getDrawable(getResources().getIdentifier("mark","drawable",getPackageName())));
        body.addView(brand,dp(72),dp(72));
        attach(body,text("滑动一次试试",25,MILK,true),22);
        tip=text("向上或向下滑动整屏。\n识别成功就会自动返回。",15,0xffe1f3de,false);
        attach(body,tip,14);
        LinearLayout actions=box(false); center.addView(actions,dp(54),WRAP);
        for(String name:new String[]{"点赞","评论","收藏","分享"}) {
            TextView t=text(name,14,MILK,false); t.setGravity(Gravity.CENTER);t.setBackground(pill(0x22ffffff,22));
            t.setMinHeight(dp(50));attach(actions,t,16);
        }
        TextView footer=text("练习只会返回，不锁屏，不计入记录。",13,0xffc7e4d3,false);
        footer.setContentDescription("短视频播放器");
        attach(wrap,footer,20);
        content(pager,true);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if(event.getActionMasked()==MotionEvent.ACTION_DOWN) {start=event.getY(); startX=event.getX();}
        float dy=start-event.getY();
        if(event.getActionMasked()==MotionEvent.ACTION_UP && Math.abs(dy)>dp(58)
                && Math.abs(dy)>Math.abs(event.getX()-startX)) {
            page++;
            tip.setText("已翻到第 "+(page+1)+" 页。\n若没有返回，请检查无障碍服务。");
            AccessibilityEvent e=AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_SCROLLED);
            e.setClassName("androidx.viewpager.widget.ViewPager");
            e.setPackageName(getPackageName()); e.setSource(pager);
            e.setItemCount(1000);e.setFromIndex(page);e.setToIndex(page);
            e.setScrollDeltaY(dy>0 ? pager.getHeight() : -pager.getHeight());
            pager.getParent().requestSendAccessibilityEvent(pager,e);
        }
        return super.dispatchTouchEvent(event);
    }
}
