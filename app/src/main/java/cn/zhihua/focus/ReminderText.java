package cn.zhihua.focus;

final class ReminderText {
    static final String DEFAULT_TITLE="发现短视频流";
    static final String DEFAULT_BODY="先停一下，回到刚才要做的事";
    static final String APP="{应用}", NUMBER="{今日次数}";
    static final String[] TYPES={"温柔","学习","直接"};
    static final String[] TITLES={"歇一下吧","回到书桌","该停了"};
    static final String[] BODIES={
            "放下手机，看看远处，慢慢呼吸。",
            "今天第{今日次数}次提醒。先把眼前这道题做完吧。",
            "退出{应用}，现在就去做原来的事。"
    };
    static final int[] SECONDS={15,30,60,120};
    static final String[] INTERVALS={"15 秒","30 秒","1 分钟","2 分钟"};
    static int interval(int seconds) {
        for(int i=0;i<SECONDS.length;i++) if(SECONDS[i]==seconds) return i;
        return 0;
    }
    static String clean(String s,String fallback) {
        if(s==null) return fallback;
        String text=s.replace('\n',' ').replace('\r',' ').trim();
        return text.isEmpty()?fallback:text;
    }
    static String expand(String s,String app,int next) {
        return s.replace(NUMBER,next>0?Integer.toString(next):"—").replace(APP,app);
    }
}
