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
    static boolean keepTask() {
        return DeviceProfile.identify(android.os.Build.BRAND,android.os.Build.MANUFACTURER)==DeviceProfile.HONOR;
    }
    private boolean hidden() {return lock.local.getBoolean(EXCLUDE,false);}
    static boolean enabled(Activity owner) {
        return FocusLock.get(owner).local.getBoolean(EXCLUDE,false);
    }
    // Some launchers still display an excluded task. Finish just our own task
    // when its UI has left the screen. Never stop or restart the bound service.
    static void removeBackgroundCard(Activity owner) {
        if(owner.isFinishing() || owner.isChangingConfigurations() || !enabled(owner)) return;
        // On MagicOS keep the task alive. Removing it can also trigger system cleanup.
        if(keepTask()) {
            setExcluded(owner,true);
            return;
        }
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
        return setExcluded(ui,omit);
    }
    private static boolean setExcluded(Activity ui,boolean omit) {
        try {
            for(ActivityManager.AppTask task:ui.getSystemService(ActivityManager.class).getAppTasks()) {
                ActivityManager.RecentTaskInfo info=task.getTaskInfo();
                int id=android.os.Build.VERSION.SDK_INT>=29 ? info.taskId : info.id;
                if(id!=ui.getTaskId() || info.baseIntent==null || info.baseIntent.getComponent()==null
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
            if(!lock.timed()) {summary.dismiss();ui.toast(ui.getString(R.string.timer_done));}
            else timeLeft.setText(ui.getString(R.string.left,FocusWindow.clock(lock.remaining())));
        }
    }
    String status() {
        if(lock.timed()) return ui.getString(R.string.timer_running);
        if(lock.hasPin()) return ui.getString(R.string.pin_on);
        if(hidden()) return ui.getString(R.string.hidden);
        return ui.getString(R.string.pin_timer);
    }
    void open() {
        boolean timed=lock.timed();
        summary=ui.new Sheet(ui.getString(R.string.focus_lock));
        LinearLayout box=summary.body;
        timeLeft=null;
        if(timed) {
            timeLeft=ui.text(ui.getString(R.string.left,FocusWindow.clock(lock.remaining())),26,PRIMARY,true);
            timeLeft.setGravity(Gravity.CENTER);timeLeft.setBackground(ui.pill(PALE,17));
            ui.pad(timeLeft,6,15);ui.attach(box,timeLeft,16);
            hint(box,ui.getString(R.string.timer_note));
        } else {
            hint(box,ui.getString(R.string.focus_note));
        }
        LinearLayout options=ui.box(false);options.setBackground(ui.pill(BG,18));
        ui.attach(box,options,15);
        ui.option(options,KEY,ui.getString(R.string.pin),lock.hasPin()?ui.getString(R.string.on):ui.getString(R.string.set),v->{
            summary.dismiss();
            if(!unlocked()) return;
            if(lock.hasPin()) managePin();
            else pinDialog(null,null);
        });
        ui.option(options,TIME,ui.getString(R.string.timer),timed?ui.getString(R.string.locked):ui.getString(R.string.choose_duration),v->{
            if(!unlocked()) return;
            summary.dismiss();
            if(!ready()) return;
            request(this::chooseTime);
        });
        ui.option(options,SWIPE,ui.getString(R.string.hide_card),hidden()?ui.getString(R.string.on):ui.getString(R.string.off),v->{
            summary.dismiss();
            if(hidden()) request(this::changeCard); else changeCard();
        });
        hint(box,ui.getString(R.string.hide_note));
        summary.show();
    }
    private void changeCard() {
        boolean omit=!hidden();
        new AlertDialog.Builder(ui).setTitle(omit?ui.getString(R.string.hide_question):ui.getString(R.string.show_question))
            .setMessage(!omit?R.string.show_body:keepTask()?R.string.hide_keep_body:R.string.hide_body)
            .setNegativeButton(ui.getString(R.string.cancel),null).setPositiveButton(omit?ui.getString(R.string.turn_on):ui.getString(R.string.restore),(d,i)->{
                if(!applyHidden(omit) && (keepTask() || !omit)) {
                    ui.toast(ui.getString(R.string.card_failed));return;
                }
                lock.local.edit().putBoolean(EXCLUDE,omit).apply();
                ui.render();ui.toast(omit?ui.getString(R.string.hide_success):ui.getString(R.string.show_success));
            }).show();
    }
    private boolean ready() {
        if(Policy.enabled(ui.prefs) && ui.serviceReady()) return true;
        ui.toast(ui.getString(R.string.enable_first));return false;
    }
    private boolean unlocked() {
        long left=lock.remaining();
        if(left==0) return true;
        ui.toast(ui.getString(R.string.locked_for,FocusWindow.clock(left)));return false;
    }
    void request(Runnable allowed) {
        if(!unlocked()) return;
        String proof=lock.proof();
        if(proof==null) allowed.run();
        else pinDialog(proof,allowed);
    }
    private void managePin() {
        new AlertDialog.Builder(ui).setTitle(ui.getString(R.string.pin))
            .setItems(new String[]{ui.getString(R.string.change_pin),ui.getString(R.string.remove_pin)},(dialog,index)->{
                String proof=lock.proof();
                request(()->{
                    if(index==0) pinDialog(proof,null);
                    else if(lock.replacePin(proof,null)) {ui.render();ui.toast(ui.getString(R.string.pin_removed));}
                    else ui.toast(ui.getString(R.string.pin_change_failed));
                });
            }).setNegativeButton(ui.getString(R.string.cancel),null).show();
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
        ui.toast(ui.getString(R.string.too_many,(value+999)/1000));return true;
    }
    // A null callback means setup. No password text is put into a Bundle or log.
    private void pinDialog(String expected,Runnable allowed) {
        boolean setup=allowed==null;
        if(!setup && waiting()) return;
        LinearLayout fields=body();
        ui.attach(fields,ui.text(setup?(expected==null?ui.getString(R.string.set_pin):ui.getString(R.string.new_pin)):ui.getString(R.string.verify_pin),19,INK,true),0);
        if(setup) hint(fields,ui.getString(R.string.pin_note));
        EditText first=number(setup?ui.getString(R.string.enter_new_pin):ui.getString(R.string.enter_pin),true),second=number(ui.getString(R.string.repeat_pin),true);
        ui.attach(fields,first,14);
        if(setup) {
            ui.attach(fields,second,10);
            first.setImeOptions(EditorInfo.IME_ACTION_NEXT|EditorInfo.IME_FLAG_NO_EXTRACT_UI|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        }
        TextView error=ui.text("",13,NEGATIVE,false);ui.attach(fields,error,8);
        AlertDialog dialog=new AlertDialog.Builder(ui).setView(scroll(fields))
                .setNegativeButton(ui.getString(R.string.cancel),null).setPositiveButton(setup?ui.getString(R.string.save_pin):ui.getString(R.string.verify),null).create();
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
                error.setText(!valid?ui.getString(R.string.pin_length):ui.getString(R.string.pin_mismatch));
                if(!valid) first.requestFocus();else {second.getText().clear();second.requestFocus();}
                return;
            }
            ok.setEnabled(false);first.setEnabled(false);second.setEnabled(false);error.setText(ui.getString(R.string.working));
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
                    if(unavailable) {dialog.dismiss();ui.toast(ui.getString(R.string.pin_error));return;}
                    if(setup) {
                        dialog.dismiss();
                        if(lock.replacePin(expected,proof)) {ui.render();ui.toast(ui.getString(R.string.pin_saved));}
                        else ui.toast(ui.getString(R.string.pin_failed));
                    } else if(validPin) {
                        dialog.dismiss();allowed.run();
                    } else if(waiting()) dialog.dismiss();
                    else {
                        ok.setEnabled(true);first.setEnabled(true);first.getText().clear();first.requestFocus();
                        error.setText(ui.getString(R.string.pin_wrong));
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
        Dashboard.Sheet sheet=ui.new Sheet(ui.getString(R.string.timer));
        LinearLayout box=sheet.body;
        hint(box,ui.getString(R.string.choose_minutes));
        EditText minutes=number(ui.getString(R.string.minutes),false);minutes.setText("25");minutes.setSelectAllOnFocus(true);
        LinearLayout choices=ui.box(true);
        for(int n:new int[]{15,25,45,60}) {
            if(choices.getChildCount()!=0) ui.space(choices,6);
            TextView preset=ui.button(ui.getString(R.string.min_short,n),PRIMARY,PALE,v->{
                minutes.setText(String.valueOf(n));minutes.setSelection(minutes.length());
            });
            preset.setTextSize(13);ui.pad(preset,2,6);ui.flex(choices,preset);
        }
        ui.attach(box,choices,12);
        LinearLayout row=ui.box(true);ui.flex(row,minutes);ui.space(row,12);
        row.addView(ui.text(ui.getString(R.string.minutes),15,INK,true));ui.attach(box,row,12);
        hint(box,during());
        ui.attach(box,ui.button(ui.getString(R.string.next),MILK,BRAND,v->{
            int n;
            try {n=Integer.parseInt(minutes.getText().toString());}
            catch(NumberFormatException e){n=0;}
            if(n<1 || n>FocusWindow.MAX_MINUTES) {minutes.setError(ui.getString(R.string.min_error));return;}
            sheet.dismiss();confirmTime(n);
        }),18);
        sheet.show();
    }
    private String during() {
        int choice=ui.prefs.getInt(Policy.ACTION,Policy.BACK);
        if(choice==Policy.WARN) return ui.getString(R.string.timer_warn);
        return ui.getString(R.string.timer_keep,Policy.action(ui,choice));
    }
    private void confirmTime(int minutes) {
        new AlertDialog.Builder(ui).setTitle(ui.getString(R.string.timer_question,minutes))
            .setMessage(during()+"\n\n"+ui.getString(R.string.timer_confirm))
            .setNegativeButton(ui.getString(R.string.cancel),null).setPositiveButton(ui.getString(R.string.start_timer),(d,i)->{
                if(!ready()) return;
                if(lock.begin(minutes)) {ui.render();ui.toast(ui.getString(R.string.timer_started));}
                else ui.toast(ui.getString(R.string.timer_failed));
            }).show();
    }
}
