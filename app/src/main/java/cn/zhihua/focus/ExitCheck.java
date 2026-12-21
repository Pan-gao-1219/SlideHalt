package cn.zhihua.focus;

/** A successful global request alone does not establish that a clip was left. */
final class ExitCheck {
    enum State { UNKNOWN, FEED, SAME_WINDOW_CLEAR, LEFT }
    private int clearSamples;
    private boolean completed;

    boolean sample(State state) {
        if(completed) return false;
        if(state==State.SAME_WINDOW_CLEAR) clearSamples++;
        else clearSamples=0;
        if(state==State.LEFT || clearSamples>=2) {
            completed=true;
            return true;
        }
        return false;
    }
}
