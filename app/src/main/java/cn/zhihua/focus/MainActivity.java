package cn.zhihua.focus;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;
import static cn.zhihua.focus.Glyph.Type.*;

public final class MainActivity extends Dashboard {
    SharedPreferences prefs;
    private ScrollView scroll;
    private LinearLayout nav;
    private static final int HOME=0, RECORDS=1, REMINDERS=2;
    private int page;
    private boolean lastConnected;
    private FocusLog history;
    private boolean loading,readFailed;
    private int requestId;
    private long loadedVersion=-1;
    LocalDate date,today;
    boolean monthly;
    int metric;
    RecordBook book=new RecordBook();
    private ReminderEditor editor;
    FocusLock lock;
    private LockControls controls;
    private boolean lastTimed;
    private boolean openingChild;
    private TextView countdown;
    private final Runnable refresh=new Runnable() {
        @Override public void run() {
            boolean changed=rollover();
            if(changed || (!loading && loadedVersion!=history.revision)) loadRecords();
            boolean timed=lock.timed();
            if(page==HOME && (changed || lastTimed!=timed || lastConnected!=serviceReady())) render();
            if(page==REMINDERS && timed!=lastTimed) editor.updatePreview();
            lastTimed=timed;
            if(page==HOME && timed && countdown!=null) countdown.setText(FocusWindow.clock(lock.remaining()));
            controls.tick();
            scroll.postDelayed(this,1000);
        }
    };
    boolean serviceReady() {
        if(!GuardService.connected) return false;
        android.view.accessibility.AccessibilityManager manager=getSystemService(
                android.view.accessibility.AccessibilityManager.class);
        for(android.accessibilityservice.AccessibilityServiceInfo service:
                manager.getEnabledAccessibilityServiceList(
                    android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            if(service.getResolveInfo()!=null && service.getResolveInfo().serviceInfo!=null
                    && getPackageName().equals(service.getResolveInfo().serviceInfo.packageName)) return true;
        }
        return false;
    }


    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs=Policy.prefs(this);
        lock=FocusLock.get(this);
        controls=new LockControls(this,lock);
        history=FocusLog.get(this);
        today=LocalDate.now();date=today;
        editor=new ReminderEditor(this,b);
        if(b!=null) {
            page=b.getInt("page");metric=b.getInt("metric");monthly=b.getBoolean("monthly");
            date=LocalDate.ofEpochDay(b.getLong("day",today.toEpochDay()));
            if(date.isAfter(today)) date=today;
        }
        LinearLayout root=box(false);root.setBackgroundColor(BG);
        scroll=new ScrollView(this);scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);scroll.setVerticalScrollBarEnabled(false);
        scroll.setSmoothScrollingEnabled(true);
        stack=box(false);
        int inset=dp(Math.max(compact()?16:18,(getResources().getConfiguration().screenWidthDp-490)/2));
        stack.setPadding(inset,dp(compact()?5:10),inset,dp(22));
        scroll.addView(stack,new ScrollView.LayoutParams(MATCH,WRAP));
        root.addView(scroll,new LinearLayout.LayoutParams(MATCH,0,1));
        divider(root,0,0);
        nav=box(true);nav.setBackgroundColor(SURFACE);pad(nav,8,compact()?5:7);attach(root,nav,0);
        content(root,false);
        if(Build.VERSION.SDK_INT>=33)
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,this::back);
        render();
        if(b!=null) scroll.post(()->scroll.scrollTo(0,b.getInt("y")));
    }
    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("page",page);b.putInt("metric",metric);b.putBoolean("monthly",monthly);
        b.putLong("day",date.toEpochDay());b.putInt("y",scroll.getScrollY());
        editor.saveDraft(b);
    }
    private void back() {
        if(page!=HOME) go(HOME);
        else if(!LockControls.keepTask() && LockControls.enabled(this) && isTaskRoot()) finishAndRemoveTask();
        else moveTaskToBack(true);
    }
    @Override public void onBackPressed() { back(); }
    @Override protected void onResume() {
        super.onResume();openingChild=false;
        controls.applyTaskPreference();
        boolean changed=rollover();
        if(page==HOME && (changed || lastConnected!=serviceReady() || lastTimed!=lock.timed())) render();
        if(changed || readFailed || loadedVersion!=history.revision) loadRecords();
        scroll.postDelayed(refresh,1000);
    }
    @Override protected void onPause() {
        scroll.removeCallbacks(refresh);super.onPause();
    }
    @Override protected void onStop() {
        super.onStop();
        if(!openingChild) LockControls.removeBackgroundCard(this);
    }
    private boolean rollover() {
        LocalDate now=LocalDate.now();
        if(now.equals(today)) return false;
        if(date.equals(today)||date.isAfter(now)) date=now;
        today=now;return true;
    }
    void loadRecords() {
        int id=++requestId;loading=true;
        history.read(date,today,(rows,version)->{
            if(isDestroyed() || isFinishing() || id!=requestId) return;
            loadedVersion=version;loading=false;readFailed=rows==null;
            if(!readFailed) book=rows;
            if(page==REMINDERS) editor.updatePreview();
            else render();
        });
    }
    boolean validData() {return !readFailed && loadedVersion>=0;}
    private void go(int target) {
        if(page==target) { scroll.smoothScrollTo(0,0);return; }
        hideKeyboard();
        page=target;
        render();scroll.scrollTo(0,0);
        stack.setAlpha(0.55f);stack.animate().alpha(1f).setDuration(145).start();
    }
    void hideKeyboard() {
        getSystemService(android.view.inputmethod.InputMethodManager.class)
                .hideSoftInputFromWindow(scroll.getWindowToken(),0);
        scroll.requestFocus();
    }
    private void navigation() {
        nav.removeAllViews();
        Glyph.Type[] types={FOCUS,HISTORY,BELL};
        String[] names={getString(R.string.nav_focus),getString(R.string.nav_history),getString(R.string.nav_reminder)};
        for(int i=0;i<names.length;i++) {
            int index=i;
            boolean on=i==page;
            int color=on?PRIMARY:tone(0xff61776d,0xff96b1a2);
            LinearLayout item=box(false);item.setGravity(Gravity.CENTER);
            LinearLayout chip=box(true);chip.setGravity(Gravity.CENTER);
            if(on) chip.setBackground(pill(PALE,18));
            icon(chip,types[i],color,23);item.addView(chip,dp(54),dp(31));
            TextView label=text(names[i],12,color,on);label.setGravity(Gravity.CENTER);
            attach(item,label,3);
            tappable(item,0,20,v->go(index));item.setSelected(on);flex(nav,item);
        }
    }
    private void openHistory(boolean month) {
        date=today;metric=0;monthly=month;go(RECORDS);loadRecords();
    }
    void render() {
        stack.removeAllViews();
        navigation();
        if(page==REMINDERS) { editor.show();return; }
        if(readFailed || history.writeFailed) {
            attach(stack,button(readFailed?getString(R.string.read_error):getString(R.string.write_error),
                    NEGATIVE,tint(CLOSE),v->loadRecords()),6);
        }
        if(page==RECORDS) { new HistoryPage(this).show();return; }
        lastConnected=serviceReady();
        boolean enabled=Policy.enabled(prefs), ready=enabled && lastConnected;
        boolean swipe=prefs.getBoolean(Policy.SWIPE,false);
        lastTimed=lock.timed();
        int action=lock.action();
        Set<String> apps=Policy.apps(prefs);
        LinearLayout top=header(getString(R.string.title),true);
        String stamp=today.format(java.time.format.DateTimeFormatter.ofPattern(
                english()?"EEE, MMM d":"M月d日  E",english()?Locale.ENGLISH:Locale.SIMPLIFIED_CHINESE));
        TextView calendar=text(stamp,13,MUTED,false);
        if((!english() || !narrow()) && getResources().getConfiguration().fontScale<=1.1f) top.addView(calendar);
        space(top,12);control(top,GEAR,getString(R.string.settings),true,v->more());
        hero(ready,enabled,action,apps.size());
        if(enabled && !ready) attach(stack,text(getString(R.string.check_service),14,NEGATIVE,true),10);
        LinearLayout summary=section(getString(R.string.history),compact()?8:14);
        link(summary,getString(R.string.all_history),v->openHistory(false));
        LinearLayout pair=box(true);pair.setClipChildren(false);pair.setClipToPadding(false);
        stat(pair,getString(R.string.daily_exits),SUN,book.day(today),false);
        space(pair,12);
        stat(pair,getString(R.string.monthly_exits),CALENDAR,book.month(today),true);
        attach(stack,pair,compact()?5:8);
        LinearLayout heading=section(getString(R.string.blocker),compact()?8:13);
        if(ready) link(heading,getString(R.string.practice),v->{
            openingChild=true;
            startActivity(new Intent(this,DemoActivity.class));
        });
        else link(heading,getString(R.string.instructions),v->help());
        LinearLayout panel=card(compact()?5:8);
        option(panel,GRID,getString(R.string.scope),appsCount(apps.size()),v->controls.request(this::pickApps));
        option(panel,TIME,getString(R.string.timing),swipe?getString(R.string.on_swipe):getString(R.string.immediate),v->controls.request(this::timing));
        option(panel,SHIELD,getString(R.string.action),Policy.action(this,action),v->controls.request(this::actions));
        option(panel,LOCK,getString(R.string.focus_lock),controls.status(),v->controls.open());
        if(!apps.containsAll(StoreFeed.PACKAGES)) {
            List<String> missing=new ArrayList<>();
            for(String pkg:StoreFeed.PACKAGES) if(!apps.contains(pkg)) missing.add(Policy.name(this,pkg));
            attach(stack,button(getString(R.string.enable_extra,String.join(english()?", ":"、",missing)),PRIMARY,PALE,v->controls.request(()->{
                Set<String> updated=Policy.apps(prefs);
                updated.addAll(StoreFeed.PACKAGES);
                prefs.edit().putStringSet(Policy.APPS,updated).apply();render();
            })),12);
        }
    }
    private void hero(boolean ready,boolean enabled,int action,int size) {
        FrameLayout art=new FrameLayout(this);art.setBackground(pill(BRAND,24));shadow(art,5);
        art.setClipToOutline(true);art.addView(new Lake(this),MATCH,MATCH);
        LinearLayout meta=box(false);pad(meta,compact()?18:21,compact()?12:18);
        LinearLayout status=box(true);
        View dot=new View(this);dot.setBackground(pill(ready?LIME:0xffffd687,5));
        LinearLayout glow=box(true);glow.setBackground(pill(ready?0x30daf895:0x30ffd687,8));glow.setGravity(Gravity.CENTER);
        glow.addView(dot,dp(7),dp(7));status.addView(glow,dp(14),dp(14));space(status,6);
        boolean paused=prefs.getBoolean(Policy.ALLOW,false)&&!enabled;
        status.addView(text(ready?getString(R.string.connected):enabled?getString(R.string.pending):paused?getString(R.string.paused):getString(R.string.local_only),13,0xffe1f3de,false));
        attach(meta,status,0);
        boolean timed=ready && lastTimed;
        String title=timed?getString(R.string.in_session):ready?(action==Policy.WARN?getString(R.string.reminding):getString(R.string.active)):enabled?getString(R.string.disconnected):paused?getString(R.string.block_paused):getString(R.string.inactive);
        TextView main=text(title,english()?(compact()?21:24):compact()?25:28,MILK,true);main.setLetterSpacing(.014f);
        attach(meta,main,compact()?7:11);
        attach(meta,text(ready?Policy.action(this,action)+"   ·   "+appsCount(size):getString(R.string.tagline),13,0xffd1e6db,false),5);
        LinearLayout start=box(true);pad(start,16,9);start.setGravity(Gravity.CENTER);start.setMinimumHeight(dp(compact()?42:45));
        icon(start,timed || ready && lock.hasPin()?LOCK:ready?PAUSE:PLAY,BRAND,16);space(start,7);
        countdown=timed?text(FocusWindow.clock(lock.remaining()),16,BRAND,true):null;
        if(timed) countdown.setFontFeatureSettings("tnum");
        start.addView(timed?countdown:text(ready?getString(R.string.pause):enabled?getString(R.string.access):paused?getString(R.string.resume):getString(R.string.start),14,BRAND,true));
        tappable(start,LIME,25,v->{
            if(timed) controls.open();
            else if(ready) controls.request(()->{prefs.edit().putBoolean(Policy.ON,false).apply();render();});
            else if(enabled) settings();
            else start();
        });
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(WRAP,WRAP);
        lp.topMargin=dp(compact()?10:19);meta.addView(start,lp);
        art.addView(meta,MATCH,WRAP);attach(stack,art,compact()?8:14);
    }
    private void stat(LinearLayout row,String label,Glyph.Type type,RecordBook.Totals totals,boolean month) {
        LinearLayout col=box(false);pad(col,narrow()?12:16,compact()?9:15);
        LinearLayout title=box(true);
        icon(title,type,month?PRIMARY:accent(type),18);space(title,6);
        title.addView(text(label,14,MUTED,true));attach(col,title,0);
        LinearLayout amount=box(true);
        TextView number=text(validData()?Integer.toString(totals.counts[0]):"—",compact()?32:35,INK,true);
        number.setFontFeatureSettings("tnum");number.setTypeface(weight(720));number.setLetterSpacing(-.035f);
        number.setMaxLines(1);
        if(number.length()>=4) number.setTextSize(number.length()>=6?21:26);
        amount.addView(number);space(amount,5);
        if(!english()) amount.addView(text("次",13,MUTED,false));
        if(!narrow() && number.length()<=2 && getResources().getConfiguration().fontScale<=1.15f && validData()) {
            flex(amount,new Space(this));
            int[] bars=new int[7];
            // Monday to Sunday, or seven equal spans of the selected month.
            for(int i=0;i<7;i++) {
                if(!month) bars[i]=book.day(RecordBook.bar(today,false,i)).counts[0];
                else {
                    int days=today.lengthOfMonth();
                    for(int d=1+i*days/7;d<=Math.min(today.getDayOfMonth(),(i+1)*days/7);d++)
                        bars[i]+=book.day(today.withDayOfMonth(d)).counts[0];
                }
            }
            int peak=0;for(int n:bars) peak=Math.max(peak,n);
            if(peak>0) {
                LinearLayout chart=box(true);chart.setGravity(Gravity.BOTTOM);
                chart.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                int high=month?accent(TIME):PRIMARY;
                for(int i=0;i<bars.length;i++) {
                    View tick=new View(this);
                    tick.setBackground(pill(bars[i]==0?tone(0xffdfeae2,0xff354f42):high,2));
                    tick.setAlpha(bars[i]==0?1f:.4f+.6f*bars[i]/peak);
                    if(i>0) space(chart,3);
                    chart.addView(tick,dp(4),dp(3+20f*bars[i]/peak));
                }
                amount.addView(chart,WRAP,dp(26));
            }
        }
        attach(col,amount,compact()?4:7);
        String sub=getString(R.string.reminder_count,validData()?totals.counts[1]:"—");
        if(validData()&&totals.counts[2]>0) sub+=" · "+getString(R.string.lock_count,totals.counts[2]);
        attach(col,text(sub,12,MUTED,false),compact()?3:5);
        surface(col,SURFACE,20);
        col.setForeground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x21105445),null,pill(MILK,20)));
        col.setOnClickListener(v->openHistory(month));col.setFocusable(true);
        flex(row,col);
    }
    private void more() {
        Sheet sheet=new Sheet(getString(R.string.settings));
        String[] labels={getString(R.string.instructions),getString(R.string.signals),getString(R.string.access_settings),getString(R.string.privacy),getString(R.string.clear_all),getString(R.string.revoke),getString(R.string.language),getString(R.string.phone_setup)};
        Glyph.Type[] symbols={BOOK,SIGNAL,GEAR,SHIELD,ERASE,POWER,LANGUAGE,PHONE};
        LinearLayout list=box(false);
        for(int i:new int[]{6,7,0,1,2,3,4,5}) {
            option(list,symbols[i],labels[i],i==6?(english()?"English":"简体中文"):"",v->{
                sheet.dismiss();
                switch(i) {
                    case 6: AppLanguage.choose(this);break;
                    case 7: DeviceSetup.show(this);break;
                    case 0: help();break;
                    case 1: diagnostics();break;
                    case 2: if(serviceReady() && Policy.enabled(prefs)) controls.request(this::settings);else settings();break;
                    case 3: privacy();break;
                    case 4: clearHistory();break;
                    case 5: controls.request(this::revoke);break;
                }
            });
        }
        attach(sheet.body,list,10);sheet.show();
    }
    void privacy() {
        new AlertDialog.Builder(this).setTitle(getString(R.string.privacy))
            .setMessage(getString(R.string.privacy_body))
            .setPositiveButton(getString(R.string.got_it),null).show();
    }
    void clearHistory() {
        new AlertDialog.Builder(this).setTitle(getString(R.string.clear_title))
            .setMessage(getString(R.string.clear_body))
            .setNegativeButton(getString(R.string.cancel),null).setPositiveButton(getString(R.string.clear),(d,i)->history.clear(ok->{
                if(isDestroyed()) return;
                if(ok) {book=new RecordBook();date=today;loadRecords();}
                toast(ok?getString(R.string.cleared):getString(R.string.clear_failed));
            })).show();
    }
    private void diagnostics() {
        long age=(android.os.SystemClock.elapsedRealtime()-GuardService.signalsTime)/1000;
        String recent=english()?GuardService.signalsEn:GuardService.signals;
        if(recent.isEmpty() || age>120) recent=getString(R.string.no_signals);
        else recent=getString(R.string.signal_age,age)+"\n\n"+recent;
        new AlertDialog.Builder(this).setTitle(getString(R.string.signals))
            .setMessage(recent+"\n\n"+getString(R.string.signal_help))
            .setPositiveButton(getString(R.string.got_it),null).show();
    }

    void openSetupSettings(Intent intent) {
        Runnable open=()->openSettings(intent);
        if(Policy.enabled(prefs)) controls.request(open); else open.run();
    }
    private void settings() {openSettings(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}
    private void openSettings(Intent intent) {
        try {
            openingChild=true;
            startActivity(intent);
        }
        catch(ActivityNotFoundException | SecurityException unavailable) {
            openingChild=false;
            if(intent.getComponent()!=null && "com.hihonor.systemmanager".equals(intent.getComponent().getPackageName())) {
                Toast.makeText(this,R.string.launch_search,Toast.LENGTH_LONG).show();
                openSettings(new Intent(Settings.ACTION_SETTINGS));
                return;
            }
            Toast.makeText(this,Settings.ACTION_ACCESSIBILITY_SETTINGS.equals(intent.getAction())?getString(R.string.settings_missing):getString(R.string.settings_unavailable),Toast.LENGTH_LONG).show();
        }
    }
    private void start() {
        if(prefs.getBoolean(Policy.ALLOW,false)) {activate();return;}
        new AlertDialog.Builder(this).setTitle(getString(R.string.consent_title))
            .setMessage(getString(R.string.consent_body))
            .setNegativeButton(getString(R.string.decline),null).setPositiveButton(getString(R.string.agree),(d,w)->activate()).show();
    }
    private void activate() {
        prefs.edit().putBoolean(Policy.ALLOW,true).putBoolean(Policy.ON,true).apply();render();
        if(!serviceReady()) settings();
    }
    private void revoke() {
        new AlertDialog.Builder(this).setTitle(getString(R.string.revoke_title))
            .setMessage(getString(R.string.revoke_body))
            .setPositiveButton(getString(R.string.stop_settings),(d,i)->{
                prefs.edit().putBoolean(Policy.ALLOW,false).putBoolean(Policy.ON,false).apply();
                render();settings();
            }).setNegativeButton(getString(R.string.cancel),null).show();
    }
    private void timing() {
        choiceSheet(getString(R.string.timing),new String[]{getString(R.string.immediate),getString(R.string.on_swipe)},
            new String[]{getString(R.string.when_now),getString(R.string.when_swipe)},
            new Glyph.Type[]{BOLT,SWIPE},prefs.getBoolean(Policy.SWIPE,false)?1:0,i->{
                prefs.edit().putBoolean(Policy.SWIPE,i==1).apply();render();
            });
    }
    private void actions() {
        choiceSheet(getString(R.string.action),Policy.actions(this),
            new String[]{getString(R.string.exit_help),getString(R.string.warn_help),getString(R.string.lock_help)},
            new Glyph.Type[]{BACK,BELL,LOCK},prefs.getInt(Policy.ACTION,0),i->{
                if(i==Policy.LOCK) {
                    new AlertDialog.Builder(this).setTitle(getString(R.string.allow_lock_title))
                        .setMessage(getString(R.string.allow_lock_body))
                        .setPositiveButton(getString(R.string.allow_lock),(dialog,which)->setAction(i))
                        .setNegativeButton(getString(R.string.cancel),null).show();
                } else setAction(i);
            });
    }
    private void setAction(int i) {prefs.edit().putInt(Policy.ACTION,i).apply();render();}
    private void pickApps() {new AppPicker(this).show();}
    private void help() {
        new AlertDialog.Builder(this).setTitle(getString(R.string.help_title))
            .setMessage(getString(R.string.help_body))
            .setPositiveButton(getString(R.string.got_it),null).show();
    }
}
