package cn.zhihua.focus;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.KeyguardManager;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.Collections;
import java.util.Set;

import static cn.zhihua.focus.FeedRule.Result;

@SuppressWarnings("deprecation")
public final class GuardService extends AccessibilityService {
    static volatile boolean connected;
    static volatile String signals="",signalsEn="";
    static volatile long signalsTime;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final HandlerThread thread=new HandlerThread("zhihua-rules");
    private Handler worker;
    private SharedPreferences prefs;
    private FocusBanner banner;
    private FocusLog history;
    private FocusLock lock;
    private int actionGeneration;
    private volatile String verification="none";
    private final Recheck gate=new Recheck();
    private volatile Set<String> allowed=Collections.emptySet();
    private volatile int revision;
    private volatile String lastCheck="none", lastAction="none", scroll="none";
    private volatile long actionTime;
    private volatile int checks, actions;
    private volatile String phase="idle";
    private volatile boolean sawChannels;
    private volatile int heightPercent, widthPercent;

    // Only explicit shell diagnostics. No text, package, view IDs, or page names.
    @Override protected void dump(java.io.FileDescriptor fd, java.io.PrintWriter out, String[] args) {
        if(args==null || !java.util.Arrays.asList(args).contains("zhihua-check")
                || prefs==null || !Policy.enabled(prefs)) return;
        long t=SystemClock.elapsedRealtime();
        out.println("mode="+lock.action()+" swipeOnly="+prefs.getBoolean(Policy.SWIPE,false)
                +" phase="+phase+" finderEvent="+sawChannels+" currentFinder="+channels
                +" size="+widthPercent+"x"+heightPercent+" banner="+banner.state+" drawn="+banner.drawn
                +" packReady="+allowed.containsAll(StoreFeed.PACKAGES)
                +" enabled5="+allowed.contains(StoreFeed.RED)+"/"+allowed.contains(StoreFeed.PDD)+"/"
                +allowed.contains(StoreFeed.TAO)+"/"+allowed.contains(StoreFeed.JD)+"/"+allowed.contains(StoreFeed.MT));
        if(signalsTime>0 && t-signalsTime<120000)
            out.println("checks="+checks+" ageMs="+(t-signalsTime)+" "+lastCheck+" scroll="+scroll);
        if(actionTime>0 && t-actionTime<120000)
            out.println("actions="+actions+" ageMs="+(t-actionTime)+" result="+lastAction+" verification="+verification);
    }
    private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->configure();

    // State below stays on a single worker queue. No screen contents are stored.
    private String pkg="";
    private int window=-1;
    private volatile boolean channels;
    private boolean checkingHome, dedicated, redDetail;
    private long mediaUntil, tabUntil;
    private long nextCheck, scheduledAt;
    private PageMotion motion=new PageMotion();
    private Result candidate=Result.NONE;
    private static long lockUntil;
    private boolean scheduled;
    private final Runnable scan=()->{ scheduled=false; inspect(); };

    private void schedule(long time) {
        if(scheduled && (scheduledAt<=time || checkingHome)) return;
        worker.removeCallbacks(scan);
        scheduledAt=time;
        scheduled=worker.postAtTime(scan,time);
    }

    private void retry() {
        candidate=Result.NONE;
        long delay=gate.retryMs();
        if(delay>0) schedule(SystemClock.uptimeMillis()+delay);
    }

    @Override protected void onServiceConnected() {
        if(worker==null) {
            banner=new FocusBanner(this);
            history=FocusLog.get(this);
            lock=FocusLock.get(this);
            thread.start();
            worker=new Handler(thread.getLooper());
            prefs=Policy.prefs(this);
            prefs.registerOnSharedPreferenceChangeListener(listener);
        }
        connected=true;
        configure();
    }

    private void configure() {
        revision++;
        banner.hide();
        signals=signalsEn="";
        lastCheck="none"; lastAction="none"; actionTime=0; signalsTime=0;
        sawChannels=false;
        Set<String> packages=Policy.apps(prefs);
        packages.removeIf(Policy::excluded);
        packages.add(getPackageName()); // Internal test page only, gated separately.
        allowed=Policy.enabled(prefs) ? packages : Collections.emptySet();
        AccessibilityServiceInfo info=getServiceInfo();
        if (info!=null) {
            // The active root can remain stale when Home takes focus. For exit checks
            // use window IDs and focus only, never the titles or another app's tree.
            if(Policy.enabled(prefs) && lock.action()!=Policy.WARN)
                info.flags|=AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
            else info.flags&=~AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
            info.packageNames=Policy.enabled(prefs) ? packages.toArray(new String[0])
                    : new String[]{getPackageName()};
            info.eventTypes=Policy.enabled(prefs)
                    ? AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                    | AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                    | AccessibilityEvent.TYPE_VIEW_CLICKED
                    | AccessibilityEvent.TYPE_VIEW_SCROLLED : 0;
            setServiceInfo(info);
        }
        worker.post(()->reset("",-1));
    }

    private void reset(String p, int id) {
        worker.removeCallbacks(scan); scheduled=false;
        pkg=p; window=id; channels=false; dedicated=false; gate.clear(); checkingHome=false; scroll="none";
        redDetail=false; mediaUntil=0; tabUntil=0;
        motion=new PageMotion(); candidate=Result.NONE; nextCheck=0;
    }

    private boolean permitted(String p) {
        return connected && allowed.contains(p) && Policy.enabled(prefs)
                && (!getPackageName().equals(p) || DemoActivity.visible);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if(worker==null || e.getPackageName()==null || e.getWindowId()<0) return;
        banner.expire();
        String p=e.getPackageName().toString();
        if(!permitted(p)) return;
        int id=e.getWindowId(), type=e.getEventType();
        if(type==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) revision++;
        // Resolving a remote source can block on the other app. Keep it off the
        // main looper that draws and removes banners. Never retain the original.
        if(type==AccessibilityEvent.TYPE_VIEW_CLICKED && !StoreFeed.PACKAGES.contains(p)) return;
        AccessibilityEvent copy=AccessibilityEvent.obtain(e);
        if(!worker.post(()->{
            try {
                if(permitted(p)) processEvent(copy,p,id,type);
            } catch(RuntimeException lostWindow) {
                phase="lost-event";
            } finally { copy.recycle(); }
        })) copy.recycle();
    }

    private void processEvent(AccessibilityEvent e,String p,int id,int type) {
        if(type==AccessibilityEvent.TYPE_VIEW_CLICKED) {
            AccessibilityNodeInfo clicked=e.getSource();
            if(clicked==null) return;
            try {
                Rect hit=new Rect();
                clicked.getBoundsInScreen(hit);
                android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
                if(hit.centerY()<dm.heightPixels*.82f || hit.width()>dm.widthPixels*.38f
                        || clicked.isPassword() || clicked.isEditable()) return;
                boolean videoTab=StoreFeed.tab(clicked.getText()) || StoreFeed.tab(clicked.getContentDescription());
                long when=e.getEventTime();
                if(!permitted(p)) return;
                if(!p.equals(pkg) || window!=id) reset(p,id);
                tabUntil=videoTab ? when+4500 : 0;
                candidate=Result.NONE;
                if(videoTab) schedule(SystemClock.uptimeMillis()+310);
            } finally { clicked.recycle(); }
            return;
        }
        String cls=String.valueOf(e.getClassName());
        int dx=e.getScrollDeltaX(), dy=e.getScrollDeltaY();
        int x=e.getScrollX(), y=e.getScrollY(), maxX=e.getMaxScrollX(), maxY=e.getMaxScrollY();
        int from=e.getFromIndex(), to=e.getToIndex(), count=e.getItemCount();
        long when=e.getEventTime();
        int fullHeight=0;
        if(type==AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            AccessibilityNodeInfo source=e.getSource();
            if(source!=null) {
                Rect bounds=new Rect();
                source.getBoundsInScreen(bounds);
                source.recycle();
                android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
                if(bounds.width()>=dm.widthPixels*.74f && bounds.height()>=dm.heightPixels*.62f)
                    fullHeight=bounds.height();
            }
        }
        int height=fullHeight;
        if(permitted(p)) {
            if(!p.equals(pkg) || window!=id) reset(p,id);
            if(type==AccessibilityEvent.TYPE_VIEW_SCROLLED) {
                scroll=(height>0?"full":"small")+(dy!=0?"-Y":dx!=0?"-X":"-zero")
                        +(from>=0 && count>1 ? (to==from?"-one":"-many") : "-noindex");
            }
            if(type==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                if(cls.endsWith("Activity")) redDetail=StoreFeed.redDetail(p,cls);
                if(StoreFeed.feedScreen(p,cls)) dedicated=true;
                else if(cls.endsWith("Activity")) dedicated=false;
                if(FeedRule.channels(p,cls)) { channels=true; sawChannels=true; }
                else if(cls.startsWith(p+".") && (cls.endsWith("UI") || cls.endsWith("Activity"))) channels=false;
            }
            if(height>0) {
                boolean pager=cls.toLowerCase(java.util.Locale.ROOT).contains("pager");
                // On Android 9, deltas can belong to the preceding accessibility event.
                if(android.os.Build.VERSION.SDK_INT==28 || (dx==-1 && dy==-1))
                    motion.observePosition(when,x,y,maxX,maxY,height,pager,from,to,count);
                else motion.observe(when,dx,dy,height,pager,from,to,count);
            }
            long now=SystemClock.uptimeMillis();
            schedule(Math.max(now+110, nextCheck));
        }
    }

    private boolean unlocked() {
        return getSystemService(PowerManager.class).isInteractive()
                && !getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    private AccessibilityNodeInfo active() {
        AccessibilityNodeInfo n=getRootInActiveWindow();
        if(n!=null && n.getWindowId()==window && pkg.contentEquals(String.valueOf(n.getPackageName())))
            return n;
        if(n!=null) n.recycle();
        return null;
    }

    private void inspect() {
        int version=revision;
        long now=SystemClock.uptimeMillis();
        nextCheck=now+550;
        if(!permitted(pkg) || !unlocked()) { phase="inactive"; reset("",-1); return; }
        boolean demo=pkg.equals(getPackageName());
        boolean fallback=checkingHome;
        checkingHome=false;
        try {
            AccessibilityNodeInfo root=active();
            if(root==null) {
                phase="window-changed";
                // Some shopping apps switch from a popup to a new root without a second event.
                // Discard all old evidence and restart in that window before considering any action.
                if(StoreFeed.PACKAGES.contains(pkg)) {
                    AccessibilityNodeInfo next=getRootInActiveWindow();
                    if(next!=null) {
                        try {
                            if(pkg.equals(String.valueOf(next.getPackageName())) && next.getWindowId()!=window
                                    && next.getWindowId()>=0 && version==revision) {
                                reset(pkg,next.getWindowId());
                                phase="resync";
                            }
                        } finally { next.recycle(); }
                    }
                }
                retry(); return;
            }
            Result result;
            boolean loading;
            try {
                Rect frame=new Rect();
                root.getBoundsInScreen(frame);
                android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
                widthPercent=100*frame.width()/dm.widthPixels;
                heightPercent=100*frame.height()/dm.heightPixels;
                boolean full=widthPercent>=78 && heightPercent>=68 && frame.width()<frame.height();
                if(!full && (!channels || dm.widthPixels>=dm.heightPixels)) {
                    phase="not-fullscreen"; retry(); return;
                }
                // On HyperOS a cloned FinderHomeAffinityUI may expose just a small root.
                // This exception needs the exact class and package on the same active window.
                if(!full && frame.isEmpty()) frame.set(0,0,dm.widthPixels,dm.heightPixels);
                phase="reading";
                FeedRule rule=PageReader.read(root,frame);
                rule.dedicated=dedicated;
                boolean shop=StoreFeed.PACKAGES.contains(pkg);
                rule.store.detailFeed=redDetail;
                rule.store.tappedVideo=now<tabUntil;
                if(StoreFeed.RED.equals(pkg)) {
                    if(rule.sensitive || rule.image || rule.store.protectedPage() || !rule.pager) mediaUntil=0;
                    else if(rule.store.videoEvidence() && version==revision) mediaUntil=now+1500;
                    rule.store.recentVideoEvidence=now<mediaUntil;
                }
                loading=!rule.sensitive && !rule.longForm && (pkg.startsWith("com.ss.android.ugc.aweme") || channels
                        || shop && !rule.store.protectedPage() && (dedicated || redDetail || rule.video || rule.feed || rule.store.tappedVideo));
                result=rule.decide(pkg,channels,motion.recent(now),motion.repeated(now),
                        demo || prefs.getBoolean(Policy.SWIPE,false));
                if(!demo && permitted(pkg) && version==revision) {
                    signals=rule.signals(channels,motion.recent(now),result);
                    signalsEn=rule.englishSignals(channels,motion.recent(now),result);
                    lastCheck=rule.summary()+(shop ? " scope="+StoreFeed.PACKAGES.indexOf(pkg)+rule.store.info()+" dedicated="+dedicated : "")+" channels="+channels+" page="+motion.recent(now)
                            +" repeat="+motion.repeated(now)+" decision="+result;
                    checks++;
                    signalsTime=SystemClock.elapsedRealtime();
                }
            } finally { root.recycle(); }

            if(version!=revision) { phase="stale"; retry(); return; }
            phase="checked";
            if(result==Result.NONE) {
                candidate=Result.NONE;
                if(loading && !gate.suppress(now)) retry();
                return;
            }
            gate.confirmed();
            if(fallback) {
                // A few launchers consume Back on their start tab. Only leave if the
                // same strong feed signature is still present in the original window.
                if(result==candidate && result!=Result.AFTER_SCROLL && result!=Result.REPEATED
                        && lock.action()==Policy.BACK && safeToAct(version))
                    performGlobalAction(GLOBAL_ACTION_HOME);
                candidate=Result.NONE;
                return;
            }
            if(gate.suppress(now)) {
                candidate=Result.NONE;
                schedule(gate.until()+30);
                return;
            }
            if(result!=candidate) {
                candidate=result;
                schedule(SystemClock.uptimeMillis()+170);
                return;
            }
            if(!safeToAct(version)) { retry(); return; }
            handle(result,demo,now);
        } catch (RuntimeException unavailable) {
            phase="unavailable";
            // A destroyed or inaccessible window must never cause a global action.
            retry();
        }
    }

    private boolean safeToAct(int version) {
        AccessibilityNodeInfo fresh=active();
        if(fresh==null) return false;
        fresh.recycle();
        return permitted(pkg) && version==revision && unlocked();
    }

    // Verify at most four times on the service queue. The optional Home fallback
    // belongs to the original Back operation and can never produce a second hit.
    private final class ExitProbe implements Runnable {
        final String origin=pkg;
        final int id=window, generation=actionGeneration;
        final ExitCheck check=new ExitCheck();
        final FocusLog.Hit hit=history.new Hit(origin,RecordBook.EXIT);
        final Result reason;
        int tries;
        ExitProbe(Result reason) {this.reason=reason;}
        @Override public void run() {
            if(generation!=actionGeneration || !permitted(origin) || !unlocked()) return;
            ExitCheck.State state;
            try { state=observe(); }
            catch(RuntimeException gone) { state=ExitCheck.State.UNKNOWN; }
            verification=tries==0?state.name():verification+","+state;
            if(check.sample(state)) {
                hit.confirm();
                if(state==ExitCheck.State.LEFT && origin.equals(pkg) && window==id) {
                    checkingHome=false;
                    candidate=Result.NONE;
                    gate.clear();
                }
            }
            else if(++tries<4) worker.postDelayed(this,tries==1 ? 670 : 730);
        }
        private ExitCheck.State observe() {
            boolean originalVisible=false,otherFocused=false;
            for(AccessibilityWindowInfo w:getWindows()) {
                try {
                    if(w.getId()==id) originalVisible=true;
                    else if(w.isFocused() && w.getType()==AccessibilityWindowInfo.TYPE_APPLICATION)
                        otherFocused=true;
                } finally {w.recycle();}
            }
            if(otherFocused) return originalVisible ? ExitCheck.State.UNKNOWN : ExitCheck.State.LEFT;
            AccessibilityNodeInfo root=getRootInActiveWindow();
            if(root==null) return ExitCheck.State.UNKNOWN;
            try {
                if(root.getPackageName()==null) return ExitCheck.State.UNKNOWN;
                if(!origin.contentEquals(root.getPackageName())) {
                    // Read no controls in another app, including the launcher.
                    if("com.android.systemui".contentEquals(root.getPackageName())) return ExitCheck.State.UNKNOWN;
                    return ExitCheck.State.LEFT;
                }
                if(root.getWindowId()!=id) return originalVisible?ExitCheck.State.UNKNOWN:ExitCheck.State.LEFT;
                // A motion-only signal can disappear simply by waiting.
                if(motionOnly(reason) || reason==Result.CHANNELS) return ExitCheck.State.UNKNOWN;
                Rect frame=new Rect();
                root.getBoundsInScreen(frame);
                if(frame.isEmpty() || root.getChildCount()==0) return ExitCheck.State.UNKNOWN;
                FeedRule rule=PageReader.read(root,frame);
                rule.dedicated=dedicated;
                rule.store.detailFeed=redDetail;
                rule.store.tappedVideo=SystemClock.uptimeMillis()<tabUntil;
                rule.store.recentVideoEvidence=SystemClock.uptimeMillis()<mediaUntil;
                Result detected=rule.decide(origin,channels,false,false,false);
                return detected==Result.NONE ? ExitCheck.State.SAME_WINDOW_CLEAR : ExitCheck.State.FEED;
            } finally { root.recycle(); }
        }
    }

    private void handle(Result result, boolean demo, long now) {
        int choice=demo ? Policy.BACK : lock.action();
        gate.afterAction(now,choice==Policy.WARN,Policy.seconds(prefs)*1000L);
        final int generation=++actionGeneration;
        verification="pending";
        final boolean ok;
        String request;
        if(choice==Policy.LOCK && now>=lockUntil && !motionOnly(result)
                && widthPercent>=78 && heightPercent>=68) {
            lockUntil=now+60000;
            ok=performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
            request="lock";
        } else if(choice==Policy.WARN) {
            ok=true;
            request="warn";
        } else if(choice==Policy.BACK && (result==Result.DOUYIN || StoreFeed.useHome(pkg,result)) && !demo) {
            // On 41.6 Back can select a new clip on the same recommendation tab.
            ok=performGlobalAction(GLOBAL_ACTION_HOME);
            request="home";
        } else {
            ok=performGlobalAction(GLOBAL_ACTION_BACK);
            request="back";
            if(!demo && choice==Policy.BACK && !motionOnly(result)) {
                checkingHome=true;
                schedule(SystemClock.uptimeMillis()+1150);
            }
        }
        lastAction=(demo?"demo":request)+"/"+result+"/"+ok+(StoreFeed.PACKAGES.contains(pkg) ? " scope="+StoreFeed.PACKAGES.indexOf(pkg) : "");
        actionTime=SystemClock.elapsedRealtime();
        final long issued=actionTime;
        actions++;
        if(choice==Policy.WARN) {
            candidate=Result.NONE;
            schedule(gate.until()+30);
        }
        boolean warn=choice==Policy.WARN;
        if(warn || demo || !ok || request.equals("lock")) verification="n/a";
        FocusLog.Hit reminder=warn ? history.new Hit(pkg,RecordBook.REMINDER) : null;
        if(!demo && ok && !warn) {
            if(request.equals("lock")) {
                FocusLog.Hit lock=history.new Hit(pkg,RecordBook.LOCK);
                worker.postDelayed(()->{
                    if(generation==actionGeneration && !unlocked()) lock.confirm();
                },850);
            } else worker.postDelayed(new ExitProbe(result),620);
        }
        // A completed practice swipe returns quietly. It has no banner or history.
        if(ok && (demo || request.equals("lock"))) return;
        android.content.Context localized=AppLanguage.localized(this);
        String application=demo?"":Policy.name(localized,pkg);
        String rawTitle=ReminderText.clean(prefs.getString(Policy.WARN_TITLE,""),localized.getString(R.string.default_title));
        String rawBody=ReminderText.clean(prefs.getString(Policy.WARN_BODY,""),localized.getString(R.string.default_body));
        int next=!demo && ok && (ReminderText.usesCount(rawTitle)||ReminderText.usesCount(rawBody))
                ? history.count(warn?reminder.at.toLocalDate():java.time.LocalDate.now(),
                        warn?RecordBook.REMINDER:RecordBook.EXIT)+1 : 1;
        String title=!ok ? localized.getString(R.string.system_refused) : ReminderText.expand(rawTitle,application,next);
        String detail=!ok ? localized.getString(R.string.go_back) : ReminderText.expand(rawBody,application,next);
        ui.post(()-> {
            if(connected && Policy.enabled(prefs) && unlocked()) {
                banner.show(title,detail,issued,ok,reminder==null ? null : reminder::confirm);
            }
        });
    }

    private boolean motionOnly(Result r) {
        return r==Result.AFTER_SCROLL || r==Result.REPEATED;
    }

    @Override public void onInterrupt() {
        revision++;
        if(banner!=null) banner.hide();
        if(worker!=null) worker.post(()->reset("",-1));
    }
    @Override public boolean onUnbind(android.content.Intent intent) {
        connected=false;
        onInterrupt();
        return super.onUnbind(intent);
    }
    @Override public void onDestroy() {
        connected=false; revision++; signals=signalsEn="";
        ui.removeCallbacksAndMessages(null);
        if(banner!=null) banner.hide();
        if(prefs!=null) prefs.unregisterOnSharedPreferenceChangeListener(listener);
        thread.quitSafely();
        super.onDestroy();
    }
}
