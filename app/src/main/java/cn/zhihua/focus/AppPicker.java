package cn.zhihua.focus;

import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.Drawable;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import static cn.zhihua.focus.Glyph.Type.*;
import static cn.zhihua.focus.Dashboard.*;

/** Selection is edited on a local copy, including while a search is active. */
final class AppPicker extends BaseAdapter {
    private final MainActivity ui;
    private final Set<String> selected;
    private final Map<String,String> labels=new LinkedHashMap<>();
    private final Map<String,ResolveInfo> installed=new HashMap<>();
    private final List<String> rows=new ArrayList<>();
    private final android.util.LruCache<String,Drawable.ConstantState> icons=new android.util.LruCache<>(36);
    private final Dashboard.Sheet sheet;
    private final TextView save;
    private final EditText query;
    private final LinearLayout filters;
    private int filter;
    private final ListView list;
    AppPicker(MainActivity activity) {
        ui=activity;selected=Policy.apps(ui.prefs);
        PackageManager pm=ui.getPackageManager();
        for(String[] pair:Policy.PRESETS) labels.put(pair[0],Policy.name(ui,pair[0]));
        for(ResolveInfo entry:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER),0)) {
            String pkg=entry.activityInfo.packageName;
            if(Policy.excluded(pkg)) continue;
            installed.put(pkg,entry);
            if(!labels.containsKey(pkg)) {
                String label=String.valueOf(entry.loadLabel(pm)).trim();
                labels.put(pkg,label.isEmpty()?pkg:label);
            }
        }
        for(String pkg:selected) if(!labels.containsKey(pkg)) labels.put(pkg,pkg);
        sheet=ui.new Sheet(ui.getString(R.string.scope),true);
        LinearLayout search=ui.box(true);ui.pad(search,14,0);
        search.setBackground(ui.pill(BG,15));ui.icon(search,SEARCH,MUTED,20);ui.space(search,9);
        query=new EditText(ui);query.setBackground(null);query.setHint(ui.getString(R.string.search));
        query.setSingleLine();query.setTextSize(15);query.setTextColor(INK);query.setHintTextColor(MUTED);
        query.setMinHeight(ui.dp(46));
        query.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        ui.flex(search,query);ui.attach(sheet.body,search,10);
        filters=ui.box(false);ui.attach(sheet.body,filters,10);
        FrameLayout content=new FrameLayout(ui);
        list=new ListView(ui);list.setDivider(null);list.setDividerHeight(0);
        TextView empty=ui.text(ui.getString(R.string.no_matches),14,MUTED,false);empty.setGravity(Gravity.CENTER);
        content.addView(list,MATCH,MATCH);content.addView(empty,MATCH,MATCH);list.setEmptyView(empty);
        list.setAdapter(this);
        list.setOnItemClickListener((parent,v,i,id)->{
            String pkg=getItem(i);
            if(!selected.remove(pkg)) selected.add(pkg);
            refresh(false);
        });
        sheet.body.addView(content,new LinearLayout.LayoutParams(MATCH,0,1));
        save=ui.button("",MILK,BRAND,v->{
            if(selected.isEmpty()) {ui.toast(ui.getString(R.string.no_apps));return;}
            ui.prefs.edit().putStringSet(Policy.APPS,selected).apply();
            sheet.dismiss();ui.render();
        });
        ui.attach(sheet.body,save,10);
        query.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after) { }
            public void onTextChanged(CharSequence s,int start,int before,int count) { }
            public void afterTextChanged(Editable value) {refresh(true);}
        });
        query.setOnEditorActionListener((v,id,event)->{
            if(id!=EditorInfo.IME_ACTION_SEARCH) return false;
            ui.getSystemService(android.view.inputmethod.InputMethodManager.class)
                    .hideSoftInputFromWindow(v.getWindowToken(),0);
            sheet.body.requestFocus();return true;
        });
        refresh(true);
    }
    void show() {sheet.show();}
    private void refresh(boolean restart) {
        filters.removeAllViews();
        ui.attach(filters,ui.segment(new String[]{ui.getString(R.string.filter_all),ui.getString(R.string.filter_installed),ui.getString(R.string.filter_selected)},filter,i->{filter=i;refresh(true);}),0);
        String find=query.getText().toString().trim().toLowerCase(Locale.ROOT);
        rows.clear();
        for(String pkg:labels.keySet()) {
            if(filter==1 && !installed.containsKey(pkg) || filter==2 && !selected.contains(pkg)) continue;
            if(labels.get(pkg).toLowerCase(Locale.ROOT).contains(find) || pkg.toLowerCase(Locale.ROOT).contains(find)
                    || Policy.matchesAlias(pkg,find))
                rows.add(pkg);
        }
        rows.sort(Comparator.comparing(pkg->!installed.containsKey(pkg)));
        save.setText(ui.getString(R.string.save_apps,ui.appsCount(selected.size())));
        notifyDataSetChanged();
        if(restart) list.setSelection(0);
    }
    @Override public String getItem(int i) {return rows.get(i);}
    @Override public int getCount() {return rows.size();}
    @Override public long getItemId(int i) {return i;}
    private Drawable icon(String pkg) {
        Drawable.ConstantState cached=icons.get(pkg);
        if(cached!=null) return cached.newDrawable(ui.getResources());
        ResolveInfo app=installed.get(pkg);
        if(app==null) return null;
        try {
            Drawable icon=app.loadIcon(ui.getPackageManager());
            if(icon!=null && icon.getConstantState()!=null) icons.put(pkg,icon.getConstantState());
            return icon;
        } catch(RuntimeException unavailable) {return null;}
    }
    @Override public View getView(int index,View recycled,ViewGroup parent) {
        String pkg=getItem(index);boolean on=selected.contains(pkg);
        LinearLayout row=recycled instanceof LinearLayout?(LinearLayout)recycled:ui.box(true);
        row.removeAllViews();ui.pad(row,4,11);row.setMinimumHeight(ui.dp(58));
        Drawable icon=icon(pkg);
        if(icon!=null) {
            ImageView image=new ImageView(ui);image.setImageDrawable(icon);row.addView(image,ui.dp(35),ui.dp(35));
        } else {
            TextView mono=ui.text(labels.get(pkg).substring(0,labels.get(pkg).offsetByCodePoints(0,1)),15,PRIMARY,true);
            mono.setGravity(Gravity.CENTER);mono.setBackground(ui.pill(PALE,12));row.addView(mono,ui.dp(35),ui.dp(35));
        }
        ui.space(row,12);
        TextView name=ui.text(labels.get(pkg),15,INK,true);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);
        ui.flex(row,name);
        if(!installed.containsKey(pkg)) {
            TextView preset=ui.text(ui.getString(R.string.preset),12,MUTED,false);preset.setBackground(ui.pill(SOFT,8));
            ui.pad(preset,7,3);row.addView(preset);
        }
        ui.space(row,12);ui.icon(row,on?SELECTED:CIRCLE,on?PRIMARY:FAINT,22);
        row.setContentDescription(labels.get(pkg)+(on?ui.getString(R.string.selected):ui.getString(R.string.unselected)));return row;
    }
}
