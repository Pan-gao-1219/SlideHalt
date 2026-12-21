package cn.zhihua.focus;

/** Window-local delays. A failed or stale read never counts as a second confirmation. */
final class Recheck {
    static final long REMIND_MS=15000L;
    private int gaps;
    private long rearmAt;
    private boolean waiting;
    long retryMs() {
        switch(gaps++) {
            case 0: return 190;
            case 1: return 420;
            case 2: return 850;
            case 3: return 1450;
            default: return -1;
        }
    }
    void confirmed() { gaps=0; }
    void afterAction(long now, boolean warn) {
        afterAction(now,warn,REMIND_MS);
    }
    void afterAction(long now, boolean warn,long reminderMs) {
        waiting=true;
        rearmAt=now+(warn ? reminderMs : 2700);
    }
    boolean suppress(long now) { return waiting && now<rearmAt; }
    long until() { return rearmAt; }
    void clear() { waiting=false; gaps=0; }
}
