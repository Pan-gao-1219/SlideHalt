package cn.zhihua.focus;

/** A scroll callback can describe one pixel, a whole page, or just an index. */
final class PageMotion {
    private int index=-1, travel;
    private long lastEvent=-10000, lastPage=-10000;
    private int pages;
    private int lastX=-1, lastY=-1;

    // Some services deliver missing or stale deltas. Use absolute positions
    // when available, without treating an initial nonzero offset as a swipe.
    void observePosition(long now, int x, int y, int maxX, int maxY, int height,
                         boolean pager, int from, int to, int count) {
        if (height <= 0 || (!pager && (from < 0 || from != to || count <= 1))) return;
        int dx=x>=0 && lastX>=0 ? x-lastX : 0;
        int dy=y>=0 && lastY>=0 ? y-lastY : 0;
        lastX=x;
        lastY=y;
        if (maxX>0 && maxY<=0) {
            index=from;
            travel=0;
            return;
        }
        observe(now,dx,dy,height,pager,from,to,count);
    }

    void observe(long now, int dx, int dy, int height, boolean pager,
                 int from, int to, int count) {
        if (height <= 0 || (!pager && (from < 0 || from != to || count <= 1))) return;
        if (now - lastEvent > 450) travel=0;
        lastEvent=now;
        if (Math.abs(dx) > Math.abs(dy)) {
            // Don't reinterpret a subsequent zero-delta "settled" callback as a new page.
            travel=0;
            index=from;
            return;
        }
        boolean single=from >= 0 && (to == from || to == -1) && count > 1;
        boolean changed=single && index != -1 && index != from;
        if (single) index=from;
        travel+=dy;
        boolean moved=Math.abs(travel) >= height * .38f;
        if (moved || changed) {
            travel=0;
            if (now-lastPage < 550) return;
            pages=now-lastPage <= 12000 ? pages+1 : 1;
            lastPage=now;
        }
    }

    boolean recent(long now) { return now-lastPage <= 1600; }
    boolean repeated(long now) { return recent(now) && pages >= 2; }
}
