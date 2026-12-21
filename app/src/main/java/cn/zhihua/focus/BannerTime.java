package cn.zhihua.focus;

/** All times use elapsedRealtime, including time asleep or suspended. */
final class BannerTime {
    private long until;
    long remaining(long now) { return Math.max(0,until-now); }

    boolean begin(long issued,long now,boolean remindOnly,boolean success,int length) {
        // An exit may rapidly lead to another feed. Do not chain visible overlays.
        if(success && remaining(now)>0) return false;
        long duration=!success ? 2600 : remindOnly ? (length>28 ? 6500 : 4200)
                : (length>28 ? 2600 : 1800);
        if(now-issued>=duration) return false;
        until=issued+duration;
        return true;
    }
    void clear() { until=0; }
}
