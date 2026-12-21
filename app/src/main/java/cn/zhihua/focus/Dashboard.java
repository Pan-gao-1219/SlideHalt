package cn.zhihua.focus;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;
import static cn.zhihua.focus.Glyph.Type.*;

abstract class Dashboard extends Screen {
    LinearLayout stack;

    boolean compact() { return getResources().getConfiguration().screenHeightDp<795; }
    boolean narrow() { return getResources().getConfiguration().screenWidthDp<360; }
    void pad(View v,int x,int y) { v.setPadding(dp(x),dp(y),dp(x),dp(y)); }
    void surface(View v,int color,int radius) {
        GradientDrawable bg=pill(color,radius);
        bg.setStroke(Math.max(dp(.55f),1),tone(0x10365f47,0x12b4e5c8));
        v.setBackground(bg);v.setClipToOutline(true);shadow(v,2);
    }
    LinearLayout card(int gap) {
        LinearLayout v=box(false);surface(v,SURFACE,21);
        attach(stack,v,gap);
        return v;
    }
    void icon(LinearLayout parent,Glyph.Type type,int color,int size) {
        parent.addView(new Glyph(this,type,color),dp(size),dp(size));
    }
    void space(LinearLayout row,int width) { row.addView(new Space(this),dp(width),1); }
    void divider(LinearLayout parent,int left,int right) {
        View line=new View(this);line.setBackgroundColor(RULE);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(MATCH,Math.max(1,dp(.55f)));
        lp.leftMargin=dp(left);lp.rightMargin=dp(right);
        parent.addView(line,lp);
    }
    void tappable(View v,int color,int radius,View.OnClickListener click) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(tone(0x1f197753,0x2697e5b7)),
                pill(color,radius),null));
        v.setFocusable(true);v.setOnClickListener(click);
        v.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View view,android.view.accessibility.AccessibilityNodeInfo i) {
                super.onInitializeAccessibilityNodeInfo(view,i);i.setClassName(Button.class.getName());
            }
        });
    }
    LinearLayout header(String title,boolean brand) {
        LinearLayout row=box(true);row.setMinimumHeight(dp(compact()?44:48));
        if(brand) {
            ImageView logo=new ImageView(this);
            logo.setImageDrawable(getDrawable(getResources().getIdentifier("mark","drawable",getPackageName())));
            row.addView(logo,dp(35),dp(35));space(row,10);
        }
        TextView heading=text(title,brand?23:25,INK,true);
        heading.setLetterSpacing(brand?.045f:0);heading.setAccessibilityHeading(true);
        flex(row,heading);attach(stack,row,0);
        return row;
    }
    void control(LinearLayout parent,Glyph.Type type,String hint,boolean active,View.OnClickListener click) {
        LinearLayout circle=box(true);circle.setGravity(Gravity.CENTER);
        icon(circle,type,active?INK:FAINT,21);
        circle.setContentDescription(hint);
        if(active) tappable(circle,(type==LEFT||type==RIGHT)?0:SURFACE,24,click);
        else {circle.setAlpha(.45f);circle.setEnabled(false);}
        parent.addView(circle,dp(44),dp(44));
    }
    LinearLayout section(String title,int top) {
        LinearLayout row=box(true);row.setMinimumHeight(dp(compact()?32:36));pad(row,2,0);
        TextView name=text(title,17,INK,true);name.setAccessibilityHeading(true);
        flex(row,name);attach(stack,row,top);
        return row;
    }
    void link(LinearLayout row,String value,View.OnClickListener click) {
        LinearLayout go=box(true);
        go.addView(text(value,13,LINK,true));space(go,3);icon(go,RIGHT,LINK,14);
        pad(go,2,compact()?6:8);tappable(go,0,12,click);row.addView(go);
    }
    int accent(Glyph.Type type) {
        switch(type) {
            case TIME:case CALENDAR: return tone(0xff5f792e,0xffc6e886);
            case SHIELD:case CHECK:case SIGNAL: return tone(0xff087868,0xff78dbbc);
            case LOCK:case SUN: return tone(0xffb96c11,0xffffb956);
            case CLOSE: return NEGATIVE;
            default: return PRIMARY;
        }
    }
    int tint(Glyph.Type type) {
        switch(type) {
            case TIME:case CALENDAR: return tone(0xffeef5dc,0xff344128);
            case SHIELD:case CHECK:case SIGNAL: return tone(0xffdef5ec,0xff163e34);
            case LOCK:case SUN:return HONEY;
            case CLOSE: return tone(0xffffebed,0xff432836);
            default: return PALE;
        }
    }
    void badge(LinearLayout row,Glyph.Type type,int side) {
        LinearLayout chip=box(true);chip.setGravity(Gravity.CENTER);
        chip.setBackground(pill(tint(type),side*.335f));icon(chip,type,accent(type),Math.round(side*.57f));
        row.addView(chip,dp(side),dp(side));
    }
    void option(LinearLayout panel,Glyph.Type type,String name,String value,View.OnClickListener action) {
        int x=narrow()?12:16;
        if(panel.getChildCount()>0) divider(panel,x+47,x);
        LinearLayout row=box(true);pad(row,x,compact()?7:10);row.setMinimumHeight(dp(compact()?48:57));
        badge(row,type,compact()?33:36);space(row,12);
        TextView title=text(name,15,INK,true);flex(row,title);
        if(!value.isEmpty()) {
            TextView detail=text(value,14,MUTED,false);detail.setMaxWidth(dp(narrow()?104:127));
            detail.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);row.addView(detail);space(row,8);
        }
        icon(row,RIGHT,FAINT,16);tappable(row,0,15,action);attach(panel,row,0);
    }
    LinearLayout segment(String[] choices,int selected,IntConsumer change) {
        LinearLayout group=box(true);group.setBackground(pill(SOFT,15));pad(group,4,4);
        for(int i=0;i<choices.length;i++) {
            final int index=i;
            boolean on=i==selected;
            TextView item=text(choices[i],14,on?PRIMARY:MUTED,on);
            item.setMinHeight(dp(40));item.setGravity(Gravity.CENTER);
            tappable(item,on?SURFACE:0,12,v->change.accept(index));
            if(on) shadow(item,2);
            item.setSelected(on);flex(group,item);
        }
        return group;
    }
    void note(String line) {
        TextView note=text(line,13,MUTED,false);pad(note,4,0);attach(stack,note,10);
    }
    void toast(String line) { Toast.makeText(this,line,Toast.LENGTH_SHORT).show(); }

    /** Native bottom panel with an explicit close target and a scrollable body. */
    final class Sheet {
        final LinearLayout body=box(false);
        final AlertDialog dialog;
        private final boolean list;
        Sheet(String title) { this(title,false); }
        Sheet(String title,boolean list) {
            this.list=list;
            dialog=new AlertDialog.Builder(Dashboard.this).create();
            body.setPadding(dp(20),dp(10),dp(20),dp(20));
            if(list) dialog.setView(body);
            else {
                ScrollView scroll=new ScrollView(Dashboard.this);
                scroll.setVerticalScrollBarEnabled(false);
                scroll.addView(body,MATCH,WRAP);dialog.setView(scroll);
            }
            body.setFocusableInTouchMode(true);
            LinearLayout handle=box(true);handle.setGravity(Gravity.CENTER);
            View grip=new View(Dashboard.this);grip.setBackground(pill(tone(0xffd2dfd5,0xff425e50),4));
            handle.addView(grip,dp(36),dp(4));attach(body,handle,0);
            LinearLayout heading=box(true);TextView h=text(title,21,INK,true);h.setAccessibilityHeading(true);
            flex(heading,h);control(heading,CLOSE,getString(R.string.close),true,v->dialog.dismiss());
            attach(body,heading,11);
            handle.setOnTouchListener(new View.OnTouchListener(){
                float y;
                @Override public boolean onTouch(View v,MotionEvent e) {
                    if(e.getAction()==MotionEvent.ACTION_DOWN) y=e.getRawY();
                    if(e.getAction()==MotionEvent.ACTION_UP && e.getRawY()-y>dp(48)) dismiss();
                    return true;
                }
            });
        }
        void show() {
            Window w=dialog.getWindow();
            w.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
            w.setWindowAnimations(android.R.style.Animation_InputMethod);
            w.setBackgroundDrawable(pill(SURFACE,26));
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            dialog.show();int width=getResources().getDisplayMetrics().widthPixels;
            int h=getResources().getDisplayMetrics().heightPixels;
            w.setLayout(Math.min(dp(520),width-dp(20)),list?(int)(h*.83f):WRAP);
            WindowManager.LayoutParams lp=w.getAttributes();lp.y=dp(10);w.setAttributes(lp);
        }
        void dismiss() {dialog.dismiss();}
    }
    void choiceSheet(String title,String[] labels,String[] details,Glyph.Type[] symbols,int index,IntConsumer clicked) {
        Sheet sheet=new Sheet(title);
        for(int i=0;i<labels.length;i++) {
            int position=i;
            boolean selected=i==index;
            LinearLayout row=box(true);pad(row,12,14);
            badge(row,symbols[i],36);space(row,12);
            LinearLayout words=box(false);
            attach(words,text(labels[i],16,selected?PRIMARY:INK,true),0);
            attach(words,text(details[i],13,MUTED,false),4);flex(row,words);
            space(row,8);icon(row,selected?SELECTED:CIRCLE,selected?PRIMARY:FAINT,21);
            row.setSelected(selected);tappable(row,selected?PALE:0,18,v->{sheet.dismiss();clicked.accept(position);});
            attach(sheet.body,row,6);
        }
        sheet.show();
    }
}
