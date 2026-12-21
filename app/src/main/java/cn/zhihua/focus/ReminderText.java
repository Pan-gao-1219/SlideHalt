package cn.zhihua.focus;

final class ReminderText {
    static final String APP="{应用}", NUMBER="{今日次数}", APP_EN="{app}", NUMBER_EN="{count}";
    static final int[] SECONDS={15,30,60,120};
    static int interval(int seconds) {
        for(int i=0;i<SECONDS.length;i++) if(SECONDS[i]==seconds) return i;
        return 0;
    }
    static String clean(String s,String fallback) {
        if(s==null) return fallback;
        String text=s.replace('\n',' ').replace('\r',' ').trim();
        return text.isEmpty()?fallback:text;
    }
    static boolean usesCount(String text) { return text.contains(NUMBER) || text.contains(NUMBER_EN); }
    static String expand(String s,String app,int next) {
        String count=next>0?Integer.toString(next):"—";
        return s.replace(NUMBER,count).replace(NUMBER_EN,count).replace(APP,app).replace(APP_EN,app);
    }
}
