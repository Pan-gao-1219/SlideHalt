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
        controls.applyTaskPreference();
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
        else if(LockControls.enabled(this) && isTaskRoot()) finishAndRemoveTask();
        else moveTaskToBack(true);
    }
    @Override public void onBackPressed() { back(); }
    @Override protected void onResume() {
        super.onResume();openingChild=false;rollover();
        if(page==HOME) render();
        loadRecords();scroll.postDelayed(refresh,1000);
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
        String[] names={"专注","记录","提醒"};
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
            attach(stack,button(readFailed?"记录读取失败，点此重试":"有记录未能保存，请检查手机空间",
                    NEGATIVE,tint(CLOSE),v->loadRecords()),6);
        }
        if(page==RECORDS) { new HistoryPage(this).show();return; }
        lastConnected=serviceReady();
        boolean enabled=Policy.enabled(prefs), ready=enabled && lastConnected;
        boolean swipe=prefs.getBoolean(Policy.SWIPE,false);
        lastTimed=lock.timed();
        int action=lock.action();
        Set<String> apps=Policy.apps(prefs);
        LinearLayout top=header("止滑",true);
        String weekday="一二三四五六日".substring(today.getDayOfWeek().getValue()-1,today.getDayOfWeek().getValue());
        top.addView(text(today.getMonthValue()+"月"+today.getDayOfMonth()+"日  周"+weekday,13,MUTED,false));
        space(top,12);control(top,GEAR,"设置与帮助",true,v->more());
        hero(ready,enabled,action,apps.size());
        if(enabled && !ready) attach(stack,text("暂时无法识别，请检查系统无障碍服务。",14,NEGATIVE,true),10);
        LinearLayout summary=section("专注记录",compact()?8:14);
        link(summary,"全部记录",v->openHistory(false));
        LinearLayout pair=box(true);pair.setClipChildren(false);pair.setClipToPadding(false);
        stat(pair,"今日退出",SUN,book.day(today),false);
        space(pair,12);
        stat(pair,"本月退出",CALENDAR,book.month(today),true);
        attach(stack,pair,compact()?5:8);
        LinearLayout heading=section("拦截设置",compact()?8:13);
        if(ready) link(heading,"试滑一次",v->{
            openingChild=true;
            startActivity(new Intent(this,DemoActivity.class));
        });
        else link(heading,"使用说明",v->help());
        LinearLayout panel=card(compact()?5:8);
        option(panel,GRID,"拦截范围",apps.size()+" 个应用",v->controls.request(this::pickApps));
        option(panel,TIME,"触发时机",swipe?"翻页后再拦":"识别后就拦",v->controls.request(this::timing));
        option(panel,SHIELD,"拦截动作",Policy.ACTIONS[action],v->controls.request(this::actions));
        option(panel,LOCK,"专注锁",controls.status(),v->controls.open());
        if(!apps.containsAll(StoreFeed.PACKAGES)) {
            List<String> missing=new ArrayList<>();
            for(String pkg:StoreFeed.PACKAGES) if(!apps.contains(pkg)) missing.add(StoreFeed.name(pkg));
            attach(stack,button("开启"+String.join("、",missing)+"的视频拦截",PRIMARY,PALE,v->controls.request(()->{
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
        status.addView(text(ready?"服务已连接":enabled?"等待系统授权":paused?"已暂停":"仅在本机识别",13,0xffe1f3de,false));
        attach(meta,status,0);
        boolean timed=ready && lastTimed;
        String title=timed?"定时专注中":ready?(action==Policy.WARN?"只提醒中":"拦截已开启"):enabled?"服务未连接":paused?"拦截已暂停":"拦截未开启";
        TextView main=text(title,compact()?25:28,MILK,true);main.setLetterSpacing(.014f);
        attach(meta,main,compact()?7:11);
        attach(meta,text(ready?Policy.ACTIONS[action]+"   ·   "+size+" 个应用":"识别上下滑动的短视频",13,0xffd1e6db,false),5);
        LinearLayout start=box(true);pad(start,16,9);start.setGravity(Gravity.CENTER);start.setMinimumHeight(dp(compact()?42:45));
        icon(start,timed || ready && lock.hasPin()?LOCK:ready?PAUSE:PLAY,BRAND,16);space(start,7);
        countdown=timed?text(FocusWindow.clock(lock.remaining()),16,BRAND,true):null;
        if(timed) countdown.setFontFeatureSettings("tnum");
        start.addView(timed?countdown:text(ready?"暂停服务":enabled?"检查授权":paused?"恢复拦截":"开启拦截",14,BRAND,true));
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
        TextView unit=text("次",13,MUTED,false);amount.addView(unit);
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
        String sub="提醒 "+(validData()?totals.counts[1]:"—")+" 次";
        if(validData()&&totals.counts[2]>0) sub+=" · 锁屏 "+totals.counts[2]+" 次";
        attach(col,text(sub,12,MUTED,false),compact()?3:5);
        surface(col,SURFACE,20);
        col.setForeground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x21105445),null,pill(MILK,20)));
        col.setOnClickListener(v->openHistory(month));col.setFocusable(true);
        flex(row,col);
    }
    private void more() {
        Sheet sheet=new Sheet("设置与帮助");
        String[] labels={"使用说明","最近的识别信号","系统无障碍设置","统计说明与隐私","清空统计记录","撤回授权"};
        Glyph.Type[] symbols={BOOK,SIGNAL,GEAR,SHIELD,ERASE,POWER};
        LinearLayout list=box(false);
        for(int j=0;j<labels.length;j++) {
            final int i=j;
            option(list,symbols[i],labels[i],"",v->{
                sheet.dismiss();
                switch(i) {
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
        new AlertDialog.Builder(this).setTitle("统计说明与隐私")
            .setMessage("自动退出按返回或回桌面后复查到页面离开的次数估算。连续返回只记一次，快速切换或页面变化可能造成偏差。\n\n仅提醒按横幅实际绘制的次数统计。持续停留时每次提醒都计数。锁屏单独记录。试滑和预览不计入。\n\n从 0.2.0 开始，按手机本地日期、时段、应用和动作汇总次数。数据仅保存在本机，不保存页面内容。可在设置中清空记录。")
            .setPositiveButton("知道了",null).show();
    }
    void clearHistory() {
        new AlertDialog.Builder(this).setTitle("清空全部统计记录？")
            .setMessage("所有日期的次数和应用分布都会被删除，无法恢复。拦截设置和提醒文案会保留。")
            .setNegativeButton("取消",null).setPositiveButton("清空记录",(d,i)->history.clear(ok->{
                if(isDestroyed()) return;
                if(ok) {book=new RecordBook();date=today;loadRecords();}
                toast(ok?"记录已清空":"清空失败，请重试");
            })).show();
    }
    private void diagnostics() {
        long age=(android.os.SystemClock.elapsedRealtime()-GuardService.signalsTime)/1000;
        String recent=GuardService.signals;
        if(recent.isEmpty() || age>120) recent="近两分钟内没有可用的页面信号";
        else recent=age+" 秒前的页面\n\n"+recent;
        new AlertDialog.Builder(this).setTitle("最近的识别信号")
            .setMessage(recent+"\n\n可先选「只提醒」，再到目标应用连续翻两条，直接切回止滑查看。这里只显示最近一次检查的特征，不保留页面文字或截图。\n\n没有信号时，请检查拦截范围和无障碍服务。部分应用不会公开控件或翻页事件。")
            .setPositiveButton("知道了",null).show();
    }

    private void settings() {
        try {
            openingChild=true;
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        }
        catch(ActivityNotFoundException unavailable) {
            openingChild=false;
            Toast.makeText(this,"请在系统设置中搜索「无障碍」，找到止滑",Toast.LENGTH_LONG).show();
        }
    }
    private void start() {
        if(prefs.getBoolean(Policy.ALLOW,false)) {activate();return;}
        new AlertDialog.Builder(this).setTitle("使用无障碍服务")
            .setMessage("止滑会读取所选应用和试滑页的控件短文本、描述、标识、位置和滚动事件，用来识别短视频流。这些信息可能包含私人内容。\n\n按你的选择返回、提醒或锁屏。自动返回时，抖音、淘宝、美团的视频流会直接回桌面，其他应用返回后仍在刷视频时也会尝试回桌面。可能误判。\n\n退出后复查窗口编号和焦点，按日期、时段、应用和动作汇总次数。仅在本机处理，不截图、不联网、不保存页面内容。可在首页暂停，在设置中清空记录或撤回授权。\n\n同意后，请在系统设置中手动开启「止滑 · 短视频拦截」。")
            .setNegativeButton("不同意",null).setPositiveButton("同意并继续",(d,w)->activate()).show();
    }
    private void activate() {
        prefs.edit().putBoolean(Policy.ALLOW,true).putBoolean(Policy.ON,true).apply();render();
        if(!serviceReady()) settings();
    }
    private void revoke() {
        new AlertDialog.Builder(this).setTitle("停止识别并撤回同意？")
            .setMessage("立即停止识别。进入系统无障碍设置，关闭「止滑 · 短视频拦截」即可移除系统授权。")
            .setPositiveButton("停止并去设置",(d,i)->{
                prefs.edit().putBoolean(Policy.ALLOW,false).putBoolean(Policy.ON,false).apply();
                render();settings();
            }).setNegativeButton("取消",null).show();
    }
    private void timing() {
        choiceSheet("触发时机",new String[]{"识别后就拦","翻页后再拦"},
            new String[]{"识别出短视频流后立即执行，推荐使用。","等到整屏翻页才执行，部分应用可能漏拦。"},
            new Glyph.Type[]{BOLT,SWIPE},prefs.getBoolean(Policy.SWIPE,false)?1:0,i->{
                prefs.edit().putBoolean(Policy.SWIPE,i==1).apply();render();
            });
    }
    private void actions() {
        choiceSheet("拦截动作",Policy.ACTIONS,
            new String[]{"退出视频流并显示自定义提醒。","只显示提醒横幅，保留当前页面。","锁定手机，需重新解锁。"},
            new Glyph.Type[]{BACK,BELL,LOCK},prefs.getInt(Policy.ACTION,0),i->{
                if(i==Policy.LOCK) {
                    new AlertDialog.Builder(this).setTitle("允许自动锁屏？")
                        .setMessage("强特征命中会锁定整部手机，需要重新解锁。可能误锁，建议先试用「只提醒」。\n\n翻页推断的结果或锁屏后 60 秒内再次命中，只尝试返回。")
                        .setPositiveButton("允许锁屏",(dialog,which)->setAction(i))
                        .setNegativeButton("取消",null).show();
                } else setAction(i);
            });
    }
    private void setAction(int i) {prefs.edit().putInt(Policy.ACTION,i).apply();render();}
    private void pickApps() {new AppPicker(this).show();}
    private void help() {
        new AlertDialog.Builder(this).setTitle("止滑  ·  测试版 0.4.2")
            .setMessage("1   在「拦截范围」选择应用。可搜索应用，筛选已安装或已选择的项目。预设中包含未安装的应用。\n\n2   开启拦截并在系统无障碍服务中打开止滑。首次建议用「只提醒」，先试正常聊天、搜索和课程。\n\n3   回来试滑一次。练习页只测试服务和返回功能。真实识别取决于各应用公开的界面信息。\n\n4   自动返回模式下，抖音、淘宝、美团的推荐视频流直接回桌面，其他应用返回后仍显示同一明显视频流时，会尝试回桌面。遇到误拦可改为翻页后再拦、取消勾选或暂停。\n\n5   在「记录」按日、月和应用查看统计。在「提醒」保存文案，自动返回和只提醒都会显示。\n\n6   在「专注锁」设置密码、强制定时或防误划。定时期间无法在止滑中暂停。系统停用无障碍服务仍会中断拦截。\n\n本应用不会调刷新率，不录屏，不上传数据。")
            .setPositiveButton("知道了",null).show();
    }
}
