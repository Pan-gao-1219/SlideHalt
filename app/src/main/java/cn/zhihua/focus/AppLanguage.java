package cn.zhihua.focus;

import android.app.AlertDialog;
import android.app.LocaleManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

/** Use the platform app-language setting where available. Older devices need a
 * localized context for both activities and the long-lived accessibility service. */
final class AppLanguage {
    private static final String KEY="uiLocale";
    private static final String[] TAGS={"","zh-CN","en"};

    static Context localized(Context base) {
        if(Build.VERSION.SDK_INT>=33) return base;
        String tag=Policy.prefs(base).getString(KEY,"");
        if(tag.isEmpty()) return base;
        Configuration config=new Configuration();
        config.setLocales(LocaleList.forLanguageTags(tag));
        return base.createConfigurationContext(config);
    }
    static boolean english(Context c) {
        return c.getResources().getBoolean(R.bool.english_ui);
    }
    private static int selected(Context c) {
        String tag;
        if(Build.VERSION.SDK_INT>=33) {
            LocaleList locales=c.getSystemService(LocaleManager.class).getApplicationLocales();
            tag=locales.isEmpty()?"":locales.get(0).getLanguage();
        } else tag=Policy.prefs(c).getString(KEY,"");
        return tag.isEmpty()?0:tag.startsWith("zh")?1:2;
    }
    static void choose(MainActivity ui) {
        int current=selected(ui);
        String[] options={ui.getString(R.string.language_auto),"简体中文","English"};
        new AlertDialog.Builder(ui).setTitle(R.string.language)
                .setSingleChoiceItems(options,current,(dialog,i)->{
                    dialog.dismiss();
                    if(i==current) return;
                    try {
                        if(Build.VERSION.SDK_INT>=33) {
                            ui.getSystemService(LocaleManager.class)
                                    .setApplicationLocales(LocaleList.forLanguageTags(TAGS[i]));
                        } else {
                            Policy.prefs(ui).edit().putString(KEY,TAGS[i]).apply();
                            ui.recreate();
                        }
                    } catch(IllegalArgumentException | SecurityException ex) {
                        ui.toast(ui.getString(R.string.language_failure));
                    }
                }).setNegativeButton(R.string.cancel,null).show();
    }
}
