package cn.zhihua.focus;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.text.*;
import android.text.style.ForegroundColorSpan;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import static cn.zhihua.focus.Glyph.Type.*;
import static cn.zhihua.focus.Dashboard.*;
import static cn.zhihua.focus.ReminderText.*;

final class ReminderEditor {
    private static final int TITLE_MAX=20, BODY_MAX=64;
    private final MainActivity ui;
    private final boolean compact;
    private String title,body;
    private int seconds;
    private String undoTitle,undoBody;
    private int undoSeconds;
    private boolean filling;
    private EditText heading,message,lastField;
    private TextView save,titleCount,bodyCount,description,restore;
    private FocusBanner.Panel preview;
    private LinearLayout intervals;
    private final String defaultTitle,defaultBody;
    private final String[] types,titles,bodies,intervalLabels;
    private final TextView[] styles;

    ReminderEditor(MainActivity host,Bundle b) {
        ui=host;compact=ui.compact();
        defaultTitle=ui.getString(R.string.default_title);defaultBody=ui.getString(R.string.default_body);
        types=ui.getResources().getStringArray(R.array.styles);
        titles=ui.getResources().getStringArray(R.array.template_titles);
        bodies=ui.getResources().getStringArray(R.array.template_messages);
        intervalLabels=ui.getResources().getStringArray(R.array.intervals);
        styles=new TextView[types.length];
        title=ui.prefs.getString(Policy.WARN_TITLE,defaultTitle);
        body=ui.prefs.getString(Policy.WARN_BODY,defaultBody);
        seconds=Policy.seconds(ui.prefs);
        if(b!=null) {
            title=b.getString("draftTitle",title);
            body=b.getString("draftBody",body);
            seconds=b.getInt("draftInterval",seconds);
            undoTitle=b.getString("undoTitle");
            undoBody=b.getString("undoBody");
            undoSeconds=b.getInt("undoInterval",seconds);
        }
    }
    void saveDraft(Bundle b) {
        if(!dirty() && undoTitle==null) return;
        b.putString("draftTitle",title);b.putString("draftBody",body);
        b.putInt("draftInterval",seconds);
        b.putString("undoTitle",undoTitle);b.putString("undoBody",undoBody);
        b.putInt("undoInterval",undoSeconds);
    }
    void show() {
        LinearLayout header=ui.header(ui.getString(R.string.editor),false);
        restore=ui.text("",13,LINK,true);
        restore.setGravity(Gravity.CENTER);ui.pad(restore,10,6);
        restore.setMinHeight(ui.dp(38));
        ui.tappable(restore,PALE,19,v->resetOrUndo());
        header.addView(restore);

        LinearLayout label=ui.section(ui.getString(R.string.preview),compact?4:6);
        label.addView(ui.text(ui.getString(R.string.preview_note),12,MUTED,false));
        preview=new FocusBanner.Panel(ui);
        ui.attach(ui.stack,preview,compact?3:4);

        LinearLayout panel=ui.card(12);
        ui.pad(panel,compact?13:16,compact?11:13);
        LinearLayout templates=ui.box(true);
        // Keep all three choices legible when the system text size is enlarged.
        boolean withIcons=ui.getResources().getConfiguration().screenWidthDp
                /ui.getResources().getConfiguration().fontScale>=(ui.english()?370:306);
        for(int i=0;i<types.length;i++) {
            int type=i;
            if(i!=0) ui.space(templates,7);
            LinearLayout choice=ui.box(true);choice.setGravity(Gravity.CENTER);
            choice.setMinimumHeight(ui.dp(compact?40:44));
            if(withIcons) {
                choice.addView(new StyleIcon(type),ui.dp(19),ui.dp(19));
                ui.space(choice,ui.english()?3:5);
            }
            styles[i]=ui.text(types[i],ui.english()?13:14,INK,true);
            styles[i].setGravity(Gravity.CENTER);
            choice.addView(styles[i],WRAP,WRAP);
            choice.setContentDescription(ui.getString(R.string.apply_style,types[i]));
            ui.tappable(choice,SOFT,13,v->applyTemplate(type));
            ui.flex(templates,choice);
        }
        ui.attach(panel,templates,0);

        lastField=null;
        heading=input(title,defaultTitle,TITLE_MAX,true);
        message=input(body,defaultBody,BODY_MAX,false);
        titleCount=addField(panel,ui.getString(R.string.message_title),heading);
        bodyCount=addField(panel,ui.getString(R.string.message_body),message);
        LinearLayout insert=ui.box(true);
        ui.flex(insert,ui.text(ui.getString(R.string.insert_variable),13,MUTED,false));
        insert.addView(chip(ui.getString(R.string.app_name),ui.english()?APP_EN:APP));
        ui.space(insert,7);insert.addView(chip(ui.getString(R.string.today_count),ui.english()?NUMBER_EN:NUMBER));
        ui.attach(panel,insert,compact?7:8);

        LinearLayout frequency=ui.card(12);
        ui.pad(frequency,compact?13:16,12);
        LinearLayout row=ui.box(true);
        ui.badge(row,TIME,27);ui.space(row,9);
        ui.flex(row,ui.text(ui.getString(R.string.interval),15,INK,true));
        row.addView(ui.text(ui.getString(R.string.warn_only),12,MUTED,false));
        ui.attach(frequency,row,0);
        intervals=ui.box(false);ui.attach(frequency,intervals,9);
        intervals();

        save=ui.button(ui.getString(R.string.save_reminder),Color.WHITE,BRAND,v->save());
        save.setMinHeight(ui.dp(compact?48:50));
        ui.attach(ui.stack,save,12);
        description=ui.text("",12,MUTED,false);
        ui.pad(description,3,0);ui.attach(ui.stack,description,8);

        TextWatcher watcher=new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) { }
            public void onTextChanged(CharSequence s,int start,int before,int count) { }
            public void afterTextChanged(Editable s) {
                if(filling) return;
                title=heading.getText().toString();body=message.getText().toString();
                // An undo of a preset must never erase subsequent manual changes.
                undoTitle=undoBody=null;
                tintVariables(s);
                updatePreview();
            }
        };
        heading.addTextChangedListener(watcher);message.addTextChangedListener(watcher);
        updatePreview();
    }
    private TextView addField(LinearLayout panel,String caption,EditText field) {
        LinearLayout row=ui.box(true);
        TextView label=ui.text(caption,14,INK,true);
        field.setId(View.generateViewId());label.setLabelFor(field.getId());
        ui.flex(row,label);
        TextView count=ui.text("",12,MUTED,false);
        count.setFontFeatureSettings("tnum");row.addView(count);
        ui.attach(panel,row,compact?10:12);
        ui.attach(panel,field,6);
        return count;
    }
    private TextView chip(String label,String variable) {
        TextView chip=ui.text("＋ "+label,13,LINK,true);
        chip.setContentDescription(ui.getString(R.string.insert,label));
        chip.setGravity(Gravity.CENTER);
        chip.setMinHeight(ui.dp(compact?36:39));ui.pad(chip,9,6);
        ui.tappable(chip,PALE,12,v->insert(variable));
        return chip;
    }
    private EditText input(String value,String fallback,int limit,boolean single) {
        EditText field=new EditText(ui);
        GradientDrawable active=ui.pill(SURFACE,13);
        active.setStroke(ui.dp(1.5f),LINK);
        StateListDrawable border=new StateListDrawable();
        border.addState(new int[]{android.R.attr.state_focused},active);
        GradientDrawable resting=ui.pill(ui.tone(0xfff6f8f3,SOFT),13);
        resting.setStroke(Math.max(1,ui.dp(0.75f)),RULE);
        border.addState(new int[0],resting);
        field.setBackground(border);
        ui.pad(field,12,compact?9:11);
        field.setTextColor(INK);field.setHintTextColor(MUTED);
        field.setTextSize(15);field.setHint(fallback);
        field.setSingleLine(single);
        field.setGravity((single?Gravity.CENTER_VERTICAL:Gravity.TOP)|Gravity.START);
        field.setMinHeight(ui.dp(single?(compact?44:47):(compact?67:74)));
        if(!single) field.setLineSpacing(ui.dp(3),1);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        field.setText(value);
        tintVariables(field.getText());
        field.setOnFocusChangeListener((v,focused)->{if(focused) lastField=field;});
        field.setImeOptions((single?EditorInfo.IME_ACTION_NEXT:EditorInfo.IME_ACTION_DONE)
                |EditorInfo.IME_FLAG_NO_EXTRACT_UI|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        field.setOnEditorActionListener((v,action,event)->{
            if(action==EditorInfo.IME_ACTION_NEXT) {message.requestFocus();return true;}
            if(action==EditorInfo.IME_ACTION_DONE) {ui.hideKeyboard();return true;}
            return false;
        });
        return field;
    }

    // Color only our own spans, preserving composing text and the IME cursor.
    private static final class Variable extends ForegroundColorSpan {
        Variable() {super(LINK);}
    }
    private void tintVariables(Editable text) {
        for(Variable old:text.getSpans(0,text.length(),Variable.class)) text.removeSpan(old);
        String raw=text.toString();
        for(String token:new String[]{APP,NUMBER,APP_EN,NUMBER_EN}) {
            for(int pos=raw.indexOf(token);pos>=0;pos=raw.indexOf(token,pos+token.length()))
                text.setSpan(new Variable(),pos,pos+token.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }
    private void intervals() {
        intervals.removeAllViews();
        ui.attach(intervals,ui.segment(intervalLabels,interval(seconds),index->{
            seconds=SECONDS[index];undoTitle=undoBody=null;
            intervals();updatePreview();
        }),0);
    }
    private void fill(String head,String detail) {
        filling=true;
        try {
            heading.setText(head);message.setText(detail);
            heading.setSelection(heading.length());message.setSelection(message.length());
            title=heading.getText().toString();body=message.getText().toString();
            tintVariables(heading.getText());tintVariables(message.getText());
        } finally {filling=false;}
        updatePreview();
    }
    private void remember() {
        if(undoTitle!=null) return;
        undoTitle=title;undoBody=body;undoSeconds=seconds;
    }
    private void applyTemplate(int index) {
        if(title.equals(titles[index]) && body.equals(bodies[index])) return;
        remember();ui.hideKeyboard();
        fill(titles[index],bodies[index]);
    }
    private void resetOrUndo() {
        ui.hideKeyboard();
        if(undoTitle!=null) {
            String originalTitle=undoTitle,originalBody=undoBody;
            seconds=undoSeconds;undoTitle=undoBody=null;
            fill(originalTitle,originalBody);
        } else {
            if(title.equals(defaultTitle) && body.equals(defaultBody) && seconds==SECONDS[0]) {
                ui.toast(ui.getString(R.string.already_default));return;
            }
            remember();seconds=SECONDS[0];fill(defaultTitle,defaultBody);
        }
        intervals();
    }
    private void insert(String variable) {
        EditText field=lastField==heading?heading:message;
        int a=field.getSelectionStart(),b=field.getSelectionEnd();
        if(lastField==null || a<0 || b<0) a=b=field.length();
        int limit=field==heading?TITLE_MAX:BODY_MAX;
        if(field.length()-Math.abs(a-b)+variable.length()>limit) {
            ui.toast(ui.getString(R.string.too_long));return;
        }
        field.requestFocus();
        int start=Math.min(a,b);
        field.getText().replace(start,Math.max(a,b),variable);
        field.setSelection(Math.min(field.length(),start+variable.length()));
    }
    private boolean dirty() {
        return !title.equals(ui.prefs.getString(Policy.WARN_TITLE,defaultTitle))
                || !body.equals(ui.prefs.getString(Policy.WARN_BODY,defaultBody))
                || seconds!=Policy.seconds(ui.prefs);
    }
    void updatePreview() {
        if(preview==null) return;
        int action=ui.lock.action();
        int kind=action==Policy.WARN?RecordBook.REMINDER:RecordBook.EXIT;
        int next=ui.validData()?ui.book.day(ui.today).counts[kind]+1:0;
        String head=clean(title,defaultTitle),detail=clean(body,defaultBody);
        preview.bind(expand(head,ui.getString(R.string.wechat),next),expand(detail,ui.getString(R.string.wechat),next));
        String hint=ui.getString(R.string.shared_message);
        if(action==Policy.LOCK) hint+=" "+ui.getString(R.string.no_lock_banner);
        if(usesCount(head) || usesCount(detail))
            hint+="\n"+ui.getString(R.string.count_help,ui.getString(kind==RecordBook.REMINDER?R.string.count_warn:R.string.count_exits));
        if(clean(title,"").isEmpty() || clean(body,"").isEmpty()) hint+=" "+ui.getString(R.string.fallback);
        description.setText(hint);
        titleCount.setText(title.length()+" / "+TITLE_MAX);
        bodyCount.setText(body.length()+" / "+BODY_MAX);
        titleCount.setTextColor(title.length()==TITLE_MAX?AMBER:MUTED);
        bodyCount.setTextColor(body.length()==BODY_MAX?AMBER:MUTED);
        restore.setText(undoTitle==null?ui.getString(R.string.reset):ui.getString(R.string.undo));
        for(int i=0;i<types.length;i++) {
            LinearLayout choice=(LinearLayout)styles[i].getParent();
            boolean active=title.equals(titles[i]) && body.equals(bodies[i]);
            if(choice.isSelected()==active) continue;
            final int index=i;
            choice.setSelected(active);
            styles[i].setTextColor(active?Color.WHITE:INK);
            ui.tappable(choice,active?BRAND:SOFT,13,v->applyTemplate(index));
        }
        boolean changed=dirty();
        if(save.isEnabled()!=changed) {
            save.setEnabled(changed);save.setText(changed?ui.getString(R.string.save_reminder):ui.getString(R.string.saved));
            save.setTextColor(changed?Color.WHITE:LINK);
            ui.tappable(save,changed?BRAND:PALE,15,v->save());
        }
    }
    private void save() {
        String head=clean(title,defaultTitle),detail=clean(body,defaultBody);
        android.content.SharedPreferences.Editor edit=ui.prefs.edit();
        if(head.equals(defaultTitle)) edit.remove(Policy.WARN_TITLE); else edit.putString(Policy.WARN_TITLE,head);
        if(detail.equals(defaultBody)) edit.remove(Policy.WARN_BODY); else edit.putString(Policy.WARN_BODY,detail);
        edit.putInt(Policy.INTERVAL,seconds).apply();
        undoTitle=undoBody=null;
        fill(head,detail);ui.hideKeyboard();
        ui.toast(ui.getString(R.string.saved_detail));
    }

    /** The three preset illustrations share the 24-unit grid of the app icons. */
    private final class StyleIcon extends View {
        private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path=new Path();
        StyleIcon(int index) {
            super(ui);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(1.8f);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
            if(index==0) {
                path.moveTo(3,21);path.lineTo(15,9);
                path.moveTo(6,18);path.lineTo(6,12);path.lineTo(13.7f,4.3f);
                path.cubicTo(17.8f,0.2f,24,6.4f,19.7f,10.7f);
                path.lineTo(17,13.4f);path.lineTo(13,13.4f);
                path.moveTo(14.2f,16.2f);path.lineTo(12.4f,18);path.lineTo(6,18);
            } else if(index==1) {
                path.moveTo(12,6);path.quadTo(7.8f,3,2,4.6f);
                path.lineTo(2,18);path.quadTo(7.8f,16.4f,12,19.5f);
                path.quadTo(16.2f,16.4f,22,18);path.lineTo(22,4.6f);
                path.quadTo(16.2f,3,12,6);path.lineTo(12,19.5f);
            } else {
                path.moveTo(14.5f,2);path.lineTo(4,14);path.lineTo(10.7f,14);
                path.lineTo(9.5f,22);path.lineTo(20,10);path.lineTo(13.3f,10);path.close();
            }
        }
        @Override protected void onDraw(Canvas c) {
            c.scale(getWidth()/24f,getHeight()/24f);
            pen.setColor(isSelected()?Color.WHITE:LINK);
            c.drawPath(path,pen);
        }
    }
}
