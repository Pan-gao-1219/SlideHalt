package cn.zhihua.focus;

import java.util.Locale;

/** Same boot uses only elapsed realtime, including device sleep. */
final class FocusWindow {
    static final int MAX_MINUTES=1440;
    final long duration,wallEnd,elapsedEnd;
    final int boot;
    private FocusWindow(long duration,long wallEnd,long elapsedEnd,int boot) {
        this.duration=duration;this.wallEnd=wallEnd;this.elapsedEnd=elapsedEnd;this.boot=boot;
    }
    static FocusWindow start(int minutes,long wall,long elapsed,int boot) {
        if(minutes<1 || minutes>MAX_MINUTES) throw new IllegalArgumentException("Time out of range");
        long length=minutes*60000L;
        return new FocusWindow(length,wall+length,elapsed+length,boot);
    }
    long left(long elapsed) {return Math.max(0,Math.min(duration,elapsedEnd-elapsed));}
    String encode() {return duration+","+wallEnd+","+elapsedEnd+","+boot;}
    static FocusWindow restore(String value,long wall,long elapsed,int thisBoot) {
        String[] parts=value.split(",");
        if(parts.length!=4) return null;
        try {
            long length=Long.parseLong(parts[0]),end=Long.parseLong(parts[1]),tick=Long.parseLong(parts[2]);
            int previous=Integer.parseInt(parts[3]);
            if(length<=0 || length>MAX_MINUTES*60000L) return null;
            boolean same=previous==thisBoot && elapsed>=tick-length;
            long remaining=Math.min(length,same?tick-elapsed:end-wall);
            if(remaining<=0) return null;
            if(same) return new FocusWindow(length,end,tick,previous);
            // Anchor once on a new boot. A clock rollback cannot make a longer session.
            return new FocusWindow(remaining,wall+remaining,elapsed+remaining,thisBoot);
        } catch (NumberFormatException bad) {return null;}
    }
    static String clock(long remaining) {
        long sec=(Math.max(0,remaining)+999)/1000;
        if(sec>=3600) return String.format(Locale.ROOT,"%d:%02d:%02d",sec/3600,sec/60%60,sec%60);
        return String.format(Locale.ROOT,"%02d:%02d",sec/60,sec%60);
    }
}
