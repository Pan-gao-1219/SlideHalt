package cn.zhihua.focus;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

final class Policy {
    static final String ON="active", ALLOW="consent", APPS="apps", ACTION="action", SWIPE="swipe";
    static final String WARN_TITLE="warnTitle", WARN_BODY="warnBody", INTERVAL="interval";
    static final int BACK=0, WARN=1, LOCK=2;
    static final String[] ACTIONS={"自动返回", "只提醒", "锁屏"};
    static final String[][] PRESETS={
        {"com.tencent.mm","微信"}, {"com.ss.android.ugc.aweme","抖音"},
        {"com.smile.gifmaker","快手"}, {"com.xingin.xhs","小红书"},
        {"tv.danmaku.bili","哔哩哔哩"}, {"com.tencent.mobileqq","QQ"},
        {"com.ss.android.ugc.aweme.lite","抖音极速版"}, {"com.kuaishou.nebula","快手极速版"},
        {"com.ss.android.article.news","今日头条"}, {"com.sina.weibo","微博"},
        {"com.baidu.searchbox","百度"}, {"com.taobao.taobao","淘宝"},
        {"com.jingdong.app.mall","京东"}, {"com.xunmeng.pinduoduo","拼多多"},
        {"com.sankuai.meituan","美团"},
        {"com.google.android.youtube","YouTube"}, {"com.instagram.android","Instagram"},
        {"com.zhiliaoapp.musically","TikTok"}
    };
    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("zhihua", Context.MODE_PRIVATE);
    }
    static Set<String> apps(SharedPreferences p) {
        Set<String> defaults = new HashSet<>();
        for (String[] pair : PRESETS) defaults.add(pair[0]);
        return new HashSet<>(p.getStringSet(APPS, defaults));
    }
    static boolean enabled(SharedPreferences p) {
        return p.getBoolean(ALLOW,false) && p.getBoolean(ON,false);
    }
    static String name(Context context,String pkg) {
        for(String[] pair:PRESETS) if(pkg.equals(pair[0])) return pair[1];
        try {
            android.content.pm.PackageManager pm=context.getPackageManager();
            String label=pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString().trim();
            if(!label.isEmpty()) return label;
        } catch(android.content.pm.PackageManager.NameNotFoundException | SecurityException ignored) { }
        return "其他应用";
    }
    static int seconds(SharedPreferences p) {
        return ReminderText.SECONDS[ReminderText.interval(p.getInt(INTERVAL,15))];
    }
    static boolean excluded(String pkg) {
        return Arrays.asList("cn.zhihua.focus","com.android.settings","com.android.systemui",
                "com.android.permissioncontroller","com.google.android.permissioncontroller",
                "com.android.packageinstaller","com.google.android.packageinstaller",
                "com.android.phone","com.android.dialer","com.google.android.dialer",
                "com.android.emergency","com.android.incallui","com.android.launcher3").contains(pkg);
    }
}
