package cn.zhihua.focus;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Policy shared by the settings activity and system-bound accessibility service. */
final class FocusLock {
    static final ExecutorService crypto=Executors.newSingleThreadExecutor(r->new Thread(r,"zhihua-pin"));
    private static final String TIMER="focusDeadline",PIN="proof",ERRORS="errors",WAIT="wait",WAIT_BOOT="waitBoot";
    private static FocusLock instance;
    static synchronized FocusLock get(Context c) {
        if(instance==null) instance=new FocusLock(c.getApplicationContext());
        return instance;
    }
    final SharedPreferences prefs,local;
    private final int boot;
    private volatile FocusWindow window;
    private FocusLock(Context context) {
        prefs=Policy.prefs(context);
        local=context.getSharedPreferences("focus_lock",Context.MODE_PRIVATE);
        boot=Settings.Global.getInt(context.getContentResolver(),Settings.Global.BOOT_COUNT,-1);
        String saved=prefs.getString(TIMER,"");
        window=FocusWindow.restore(saved,System.currentTimeMillis(),SystemClock.elapsedRealtime(),boot);
        if(!saved.isEmpty()) {
            if(window==null) prefs.edit().remove(TIMER).apply();
            else if(!window.encode().equals(saved)) prefs.edit().putString(TIMER,window.encode()).apply();
        }
    }
    long remaining() {
        FocusWindow current=window;
        if(current==null) return 0;
        long left=current.left(SystemClock.elapsedRealtime());
        if(left==0) expire(current);
        return left;
    }
    private synchronized void expire(FocusWindow current) {
        if(window!=current) return;
        window=null;
        prefs.edit().remove(TIMER).apply();
    }
    boolean timed() {return remaining()>0;}
    int action() {
        int saved=prefs.getInt(Policy.ACTION,Policy.BACK);
        return saved==Policy.WARN && timed()?Policy.BACK:saved;
    }
    synchronized boolean begin(int minutes) {
        if(timed() || !Policy.enabled(prefs) || !GuardService.connected) return false;
        FocusWindow next=FocusWindow.start(minutes,System.currentTimeMillis(),SystemClock.elapsedRealtime(),boot);
        window=next;
        // This single key triggers the service's existing configuration listener.
        if(prefs.edit().putString(TIMER,next.encode()).commit()) return true;
        window=null;prefs.edit().remove(TIMER).apply();return false;
    }
    boolean hasPin(){return local.contains(PIN);}
    String proof(){return local.getString(PIN,null);}
    boolean replacePin(String old,String next) {
        if(timed() || !java.util.Objects.equals(old,proof())) return false;
        boolean ok=local.edit().putString(PIN,next).remove(ERRORS).remove(WAIT).remove(WAIT_BOOT).commit();
        if(!ok) local.edit().putString(PIN,old).apply();
        return ok;
    }
    long waitMillis() {
        if(local.getInt(WAIT_BOOT,-2)!=boot) return 0;
        return Math.max(0,Math.min(30000,local.getLong(WAIT,0)-SystemClock.elapsedRealtime()));
    }
    void recordAttempt(boolean success) {
        int n=success?0:local.getInt(ERRORS,0)+1;
        SharedPreferences.Editor edit=local.edit().putInt(ERRORS,n%5);
        if(n>=5) edit.putInt(WAIT_BOOT,boot).putLong(WAIT,SystemClock.elapsedRealtime()+30000);
        else if(success) edit.remove(WAIT).remove(WAIT_BOOT);
        edit.apply();
    }
}
