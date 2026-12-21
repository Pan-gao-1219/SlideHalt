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
    static String[] actions(Context c) {
        return new String[]{c.getString(R.string.action_exit),c.getString(R.string.action_remind),
                c.getString(R.string.action_lock)};
    }
    static String action(Context c,int action) {return actions(c)[action];}
    static boolean matchesAlias(String pkg,String query) {
        for(String[] row:PRESETS) if(pkg.equals(row[0])) {
            for(int i=1;i<row.length;i++) if(row[i].toLowerCase(java.util.Locale.ROOT).contains(query)) return true;
        }
        return false;
    }
    static final String[][] PRESETS={
        {"com.tencent.mm","微信","WeChat"}, {"com.ss.android.ugc.aweme","抖音","Douyin"},
        {"com.smile.gifmaker","快手","Kuaishou"}, {"com.xingin.xhs","小红书","RedNote"},
        {"tv.danmaku.bili","哔哩哔哩","Bilibili"}, {"com.tencent.mobileqq","QQ"},
        {"com.ss.android.ugc.aweme.lite","抖音极速版","Douyin Lite"}, {"com.kuaishou.nebula","快手极速版","Kuaishou Lite"},
        {"com.ss.android.article.news","今日头条","Toutiao"}, {"com.sina.weibo","微博","Weibo"},
        {"com.baidu.searchbox","百度","Baidu"}, {"com.taobao.taobao","淘宝","Taobao"},
        {"com.jingdong.app.mall","京东","JD"}, {"com.xunmeng.pinduoduo","拼多多","Pinduoduo"},
        {"com.sankuai.meituan","美团","Meituan"},
        {"com.google.android.youtube","YouTube"}, {"com.instagram.android","Instagram"},
        {"com.zhiliaoapp.musically","TikTok"}
    };
    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("zhihua", Context.MODE_PRIVATE);
    }
    static Set<String> apps(SharedPreferences p) {
        Set<String> defaults = new HashSet<>();
        for (String[] pair : PRESETS) defaults.add(pair[0]);
        Set<String> result=new HashSet<>(p.getStringSet(APPS,defaults));
        result.removeIf(Policy::excluded);
        return result;
    }
    static boolean enabled(SharedPreferences p) {
        return p.getBoolean(ALLOW,false) && p.getBoolean(ON,false);
    }
    static String name(Context context,String pkg) {
        for(String[] pair:PRESETS) if(pkg.equals(pair[0])) return pair.length>2 && AppLanguage.english(context)?pair[2]:pair[1];
        try {
            android.content.pm.PackageManager pm=context.getPackageManager();
            String label=pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString().trim();
            if(!label.isEmpty()) return label;
        } catch(android.content.pm.PackageManager.NameNotFoundException | SecurityException ignored) { }
        return context.getString(R.string.other_app);
    }
    static int seconds(SharedPreferences p) {
        return ReminderText.SECONDS[ReminderText.interval(p.getInt(INTERVAL,15))];
    }
    static boolean excluded(String pkg) {
        return Arrays.asList("cn.zhihua.focus","com.android.settings","com.android.systemui",
                "com.android.permissioncontroller","com.google.android.permissioncontroller",
                "com.android.packageinstaller","com.google.android.packageinstaller",
                "com.android.phone","com.android.dialer","com.google.android.dialer",
                "com.android.emergency","com.android.incallui","com.android.launcher3").contains(pkg) || DeviceProfile.protectedSystemApp(pkg);
    }
}
