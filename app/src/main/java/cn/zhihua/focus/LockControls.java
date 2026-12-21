package cn.zhihua.focus;

import android.app.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.Arrays;
import static cn.zhihua.focus.Glyph.Type.*;
import static cn.zhihua.focus.Dashboard.*;

/** Every credential check authorizes only the requested operation. */
final class LockControls {
    private static final String EXCLUDE="omitRecentCard";
    private final MainActivity ui;
    private final FocusLock lock;
    private Dashboard.Sheet summary;
    private TextView timeLeft;

    LockControls(MainActivity ui,FocusLock lock) {
        this.ui=ui;this.lock=lock;
    }
    void applyTaskPreference() {
        if(hidden()) applyHidden(true);
    }
    private boolean hidden() {return lock.local.getBoolean(EXCLUDE,false);}
    static boolean enabled(Activity owner) {
        return FocusLock.get(owner).local.getBoolean(EXCLUDE,false);
    }
    // Some launchers still display an excluded task. Finish just our own task
    // when its UI has left the screen. Never stop or restart the bound service.
    static void removeBackgroundCard(Activity owner) {
        if(owner.isFinishing() || owner.isChangingConfigurations() || !enabled(owner)) return;
        if(owner.isTaskRoot()) {
            owner.finishAndRemoveTask();
            return;
        }
        if(!(owner instanceof DemoActivity)) return;
        try {
            for(ActivityManager.AppTask task:owner.getSystemService(ActivityManager.class).getAppTasks()) {
                ActivityManager.RecentTaskInfo info=task.getTaskInfo();
                if(info.id==owner.getTaskId() && info.baseActivity!=null
                        && MainActivity.class.getName().equals(info.baseActivity.getClassName())
                        && info.topActivity!=null && DemoActivity.class.getName().equals(info.topActivity.getClassName())) {
                    task.finishAndRemoveTask();
                    break;
                }
            }
        } catch(RuntimeException alreadyRemoved) { }
    }
    private boolean applyHidden(boolean omit) {
        try {
            for(ActivityManager.AppTask task:ui.getSystemService(ActivityManager.class).getAppTasks()) {
                ActivityManager.RecentTaskInfo info=task.getTaskInfo();
                if(info.id!=ui.getTaskId() || info.baseIntent==null || info.baseIntent.getComponent()==null
                        || !ui.getPackageName().equals(info.baseIntent.getComponent().getPackageName())) continue;
                task.setExcludeFromRecents(omit);
                return true;
            }
        } catch(RuntimeException unavailable) {return false;}
        return false;
    }
    private LinearLayout body() {
        LinearLayout box=ui.box(false);ui.pad(box,20,18);return box;
    }
    private ScrollView scroll(LinearLayout box) {
        ScrollView v=new ScrollView(ui);v.addView(box,MATCH,WRAP);return v;
    }
    private void hint(LinearLayout box,String text) {
        ui.attach(box,ui.text(text,13,MUTED,false),10);
    }
    void tick() {
        if(summary!=null && summary.dialog.isShowing() && timeLeft!=null) {
            if(!lock.timed()) {summary.dismiss();ui.toast("定时结束，已恢复原设置");}
            else timeLeft.setText("剩余  "+FocusWindow.clock(lock.remaining()));
        }
    }
    String status() {
        if(lock.timed()) return "定时中";
        if(lock.hasPin()) return "密码已开启";
        if(hidden()) return "防误划已开";
        return "密码与定时";
    }
    void open() {
        boolean timed=lock.timed();
        summary=ui.new Sheet("专注锁");
        LinearLayout box=summary.body;
        timeLeft=null;
        if(timed) {
            timeLeft=ui.text("剩余  "+FocusWindow.clock(lock.remaining()),26,PRIMARY,true);
            timeLeft.setGravity(Gravity.CENTER);timeLeft.setBackground(ui.pill(PALE,17));
            ui.pad(timeLeft,6,15);ui.attach(box,timeLeft,16);
            hint(box,"到时恢复原设置。密码不能提前解除定时，聊天和其他未拦截的功能照常可用。");
        } else {
            hint(box,"用密码保护拦截设置，或选一段不能提前结束的专注时间。");
        }
        LinearLayout options=ui.box(false);options.setBackground(ui.pill(BG,18));
        ui.attach(box,options,15);
        ui.option(options,KEY,"密码保护",lock.hasPin()?"已开启":"设置",v->{
            summary.dismiss();
            if(!unlocked()) return;
            if(lock.hasPin()) managePin();
            else pinDialog(null,null);
        });
        ui.option(options,TIME,"强制定时",timed?"已锁定":"选择时长",v->{
            if(!unlocked()) return;
            summary.dismiss();
            if(!ready()) return;
            request(this::chooseTime);
        });
        ui.option(options,SWIPE,"防误划",hidden()?"已开启":"未开启",v->{
            summary.dismiss();
            if(hidden()) request(this::changeCard); else changeCard();
        });
        hint(box,"防误划会移除最近任务里的止滑卡片，保留桌面图标。系统强行停止或关闭无障碍服务仍会中断拦截。");
        summary.show();
    }
    private void changeCard() {
        boolean omit=!hidden();
        new AlertDialog.Builder(ui).setTitle(omit?"开启防误划？":"恢复最近任务卡片？")
            .setMessage(omit?"离开时会关闭止滑界面并移除卡片。请先保存文案，之后从桌面图标打开。可在这里关闭防误划。系统仍可停止后台进程。":"止滑将重新显示在最近任务中。")
            .setNegativeButton("取消",null).setPositiveButton(omit?"开启":"恢复",(d,i)->{
                lock.local.edit().putBoolean(EXCLUDE,omit).apply();
                applyHidden(omit);
                ui.render();ui.toast(omit?"防误划已开启":"防误划已关闭");
            }).show();
    }
    private boolean ready() {
        if(Policy.enabled(ui.prefs) && ui.serviceReady()) return true;
        ui.toast("请先开启拦截并连接无障碍服务");return false;
    }
    private boolean unlocked() {
        long left=lock.remaining();
        if(left==0) return true;
        ui.toast("定时中，还剩 "+FocusWindow.clock(left));return false;
    }
    void request(Runnable allowed) {
        if(!unlocked()) return;
        String proof=lock.proof();
        if(proof==null) allowed.run();
        else pinDialog(proof,allowed);
    }
    private void managePin() {
        new AlertDialog.Builder(ui).setTitle("密码保护")
            .setItems(new String[]{"修改密码","关闭密码保护"},(dialog,index)->{
                String proof=lock.proof();
                request(()->{
                    if(index==0) pinDialog(proof,null);
                    else if(lock.replacePin(proof,null)) {ui.render();ui.toast("密码保护已关闭");}
                    else ui.toast("未能修改密码保护");
                });
            }).setNegativeButton("取消",null).show();
    }
    private EditText number(String label,boolean secret) {
        EditText input=new EditText(ui);
        input.setHint(label);input.setContentDescription(label);
        input.setTextColor(INK);input.setHintTextColor(MUTED);
        input.setTextSize(16);input.setSingleLine(true);input.setMinHeight(ui.dp(49));
        android.graphics.drawable.GradientDrawable focus=ui.pill(BG,13);
        focus.setStroke(ui.dp(1.4f),PRIMARY);
        android.graphics.drawable.StateListDrawable shape=new android.graphics.drawable.StateListDrawable();
        shape.addState(new int[]{android.R.attr.state_focused},focus);
        shape.addState(new int[0],ui.pill(BG,13));input.setBackground(shape);ui.pad(input,14,10);
        input.setInputType(InputType.TYPE_CLASS_NUMBER|(secret?InputType.TYPE_NUMBER_VARIATION_PASSWORD:0));
        input.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_EXTRACT_UI|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setSaveEnabled(false);input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(secret?PinProof.MAX:4)});
        if(secret) input.setLongClickable(false);
        return input;
    }
    private char[] readDigits(EditText field) {
        Editable value=field.getText();char[] buf=new char[value.length()];
        value.getChars(0,value.length(),buf,0);return buf;
    }
    private boolean waiting() {
        long value=lock.waitMillis();
        if(value==0) return false;
        ui.toast("尝试次数过多，请等 "+((value+999)/1000)+" 秒");return true;
    }
    // A null callback means setup. No password text is put into a Bundle or log.
    private void pinDialog(String expected,Runnable allowed) {
        boolean setup=allowed==null;
        if(!setup && waiting()) return;
        LinearLayout fields=body();
        ui.attach(fields,ui.text(setup?(expected==null?"设置专注密码":"设置新密码"):"输入专注密码",19,INK,true),0);
        if(setup) hint(fields,"设置 6 到 12 位数字。暂停和更改拦截设置时都要验证。请记好密码，止滑无法找回。");
        EditText first=number(setup?"输入新密码":"输入密码",true),second=number("再次输入新密码",true);
        ui.attach(fields,first,14);
        if(setup) {
            ui.attach(fields,second,10);
            first.setImeOptions(EditorInfo.IME_ACTION_NEXT|EditorInfo.IME_FLAG_NO_EXTRACT_UI|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        }
        TextView error=ui.text("",13,NEGATIVE,false);ui.attach(fields,error,8);
        AlertDialog dialog=new AlertDialog.Builder(ui).setView(scroll(fields))
                .setNegativeButton("取消",null).setPositiveButton(setup?"保存密码":"验证",null).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.setOnDismissListener(d->{first.getText().clear();second.getText().clear();});
        dialog.show();
        Button ok=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        ok.setOnClickListener(v->{
            if(!unlocked() || !setup && waiting()) return;
            char[] input=readDigits(first),again=readDigits(second);
            boolean valid=PinProof.valid(input),same=Arrays.equals(input,again);
            Arrays.fill(again,'\0');
            if(!valid || setup && !same) {
                Arrays.fill(input,'\0');
                error.setText(!valid?"请输入 6 到 12 位数字":"两次输入不一致");
                if(!valid) first.requestFocus();else {second.getText().clear();second.requestFocus();}
                return;
            }
            ok.setEnabled(false);first.setEnabled(false);second.setEnabled(false);error.setText("处理中…");
            FocusLock.crypto.execute(()->{
                String created=null;
                boolean match=false,failed=false;
                try {
                    if(setup) created=PinProof.create(input);
                    else match=PinProof.matches(input,expected);
                } catch(java.security.GeneralSecurityException | RuntimeException e) {failed=true;}
                finally { Arrays.fill(input,'\0'); }
                final boolean validPin=match,unavailable=failed;
                final String proof=created;
                ui.runOnUiThread(()->{
                    if(!setup && !unavailable) lock.recordAttempt(validPin);
                    if(!dialog.isShowing() || ui.isDestroyed() || ui.isFinishing()) return;
                    if(!unlocked() || !java.util.Objects.equals(expected,lock.proof())) {dialog.dismiss();return;}
                    if(unavailable) {dialog.dismiss();ui.toast("暂时无法验证，请稍后再试");return;}
                    if(setup) {
                        dialog.dismiss();
                        if(lock.replacePin(expected,proof)) {ui.render();ui.toast("专注密码已保存");}
                        else ui.toast("密码保存失败");
                    } else if(validPin) {
                        dialog.dismiss();allowed.run();
                    } else if(waiting()) dialog.dismiss();
                    else {
                        ok.setEnabled(true);first.setEnabled(true);first.getText().clear();first.requestFocus();
                        error.setText("密码不正确，请再试一次");
                    }
                });
            });
        });
        (setup?second:first).setOnEditorActionListener((v,id,event)->{
            if(id!=EditorInfo.IME_ACTION_DONE) return false;
            if(ok.isEnabled()) ok.performClick();return true;
        });
        first.requestFocus();
    }

    private void chooseTime() {
        if(!ready()) return;
        Dashboard.Sheet sheet=ui.new Sheet("强制定时");
        LinearLayout box=sheet.body;
        hint(box,"选择时长，或输入 1 到 1440 分钟。");
        EditText minutes=number("分钟",false);minutes.setText("25");minutes.setSelectAllOnFocus(true);
        LinearLayout choices=ui.box(true);
        for(int n:new int[]{15,25,45,60}) {
            if(choices.getChildCount()!=0) ui.space(choices,6);
            TextView preset=ui.button(n+" 分",PRIMARY,PALE,v->{
                minutes.setText(String.valueOf(n));minutes.setSelection(minutes.length());
            });
            preset.setTextSize(13);ui.pad(preset,2,6);ui.flex(choices,preset);
        }
        ui.attach(box,choices,12);
        LinearLayout row=ui.box(true);ui.flex(row,minutes);ui.space(row,12);
        row.addView(ui.text("分钟",15,INK,true));ui.attach(box,row,12);
        hint(box,during());
        ui.attach(box,ui.button("下一步",MILK,BRAND,v->{
            int n;
            try {n=Integer.parseInt(minutes.getText().toString());}
            catch(NumberFormatException e){n=0;}
            if(n<1 || n>FocusWindow.MAX_MINUTES) {minutes.setError("请输入 1 到 1440 分钟");return;}
            sheet.dismiss();confirmTime(n);
        }),18);
        sheet.show();
    }
    private String during() {
        int choice=ui.prefs.getInt(Policy.ACTION,Policy.BACK);
        if(choice==Policy.WARN) return "定时期间临时使用「自动返回」，到时恢复「只提醒」。";
        return "定时期间保持「"+Policy.ACTIONS[choice]+"」，到时仅解除定时限制，拦截继续运行。";
    }
    private void confirmTime(int minutes) {
        new AlertDialog.Builder(ui).setTitle("锁定拦截 "+minutes+" 分钟？")
            .setMessage(during()+"\n\n这段时间内无法在止滑中暂停、更改拦截设置或提前结束，即使有密码也一样。系统关闭无障碍服务后会中断拦截。")
            .setNegativeButton("取消",null).setPositiveButton("开始定时",(d,i)->{
                if(!ready()) return;
                if(lock.begin(minutes)) {ui.render();ui.toast("强制定时已开始");}
                else ui.toast("未能启动定时，请检查服务和剩余时间");
            }).show();
    }
}
