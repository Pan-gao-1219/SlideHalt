package cn.zhihua.focus;

import android.app.ActivityManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import static cn.zhihua.focus.Glyph.Type.*;
import static cn.zhihua.focus.Screen.*;

final class DeviceSetup {
    private static int guidance(DeviceProfile profile) {
        switch(profile) {
            case XIAOMI: return R.string.guide_xiaomi;
            case OPPO: return R.string.guide_oppo;
            case VIVO: return R.string.guide_vivo;
            case HONOR: return R.string.guide_honor;
            case HUAWEI: return R.string.guide_huawei;
            case SAMSUNG: return R.string.guide_samsung;
            case PIXEL: return R.string.guide_pixel;
            default: return R.string.guide_android;
        }
    }
    private static void detail(MainActivity ui,LinearLayout box,int label,int status,boolean ok) {
        LinearLayout row=ui.box(true);
        ui.flex(row,ui.text(ui.getString(label),14,INK,false));
        TextView value=ui.text(ui.getString(status),13,ok?PRIMARY:AMBER,true);
        value.setMaxWidth(ui.dp(135));value.setGravity(Gravity.END);
        row.addView(value);
        ui.attach(box,row,10);
    }

    static void show(MainActivity ui) {
        Dashboard.Sheet sheet=ui.new Sheet(ui.getString(R.string.phone_setup));
        LinearLayout box=sheet.body;
        DeviceProfile profile=DeviceProfile.identify(Build.BRAND,Build.MANUFACTURER);
        LinearLayout status=ui.box(false);ui.pad(status,14,14);
        status.setBackground(ui.pill(BG,17));ui.attach(box,status,10);
        String model=Build.MODEL.trim();
        String brand=Build.BRAND.trim();
        if(!model.regionMatches(true,0,brand,0,brand.length())) model=brand+" "+model;
        if(model.startsWith("Android SDK built for")) model=ui.getString(R.string.device_label);
        ui.attach(status,ui.text(model+"  ·  Android "+Build.VERSION.RELEASE,14,INK,true),0);
        boolean ready=ui.serviceReady(),enabled=Policy.enabled(ui.prefs);
        detail(ui,status,R.string.access_service,ready?R.string.connected:R.string.disconnected,ready);
        detail(ui,status,R.string.blocker_state,enabled?(ready?R.string.on:R.string.pending):R.string.off,ready && enabled);
        ActivityManager am=ui.getSystemService(ActivityManager.class);
        PowerManager pm=ui.getSystemService(PowerManager.class);
        if(am!=null) {
            boolean restricted=am.isBackgroundRestricted();
            // MagicOS can freeze a process even with Android's restriction flag clear.
            boolean honor=profile==DeviceProfile.HONOR;
            detail(ui,status,R.string.background,restricted?R.string.restricted:
                    honor?R.string.check_app_launch:R.string.no_restriction,!restricted && !honor);
        }
        if(pm!=null) {
            boolean saver=pm.isPowerSaveMode();
            detail(ui,status,R.string.battery_saver,saver?R.string.on:R.string.off,!saver);
        }
        ui.attach(box,ui.text(ui.getString(!enabled?R.string.guide_off:!ready?R.string.guide_service:R.string.guide_check),14,INK,false),15);
        ui.attach(box,ui.text(ui.getString(guidance(profile)),14,INK,false),10);
        ui.attach(box,ui.text(ui.getString(R.string.guide_limit),12,MUTED,false),8);
        LinearLayout items=ui.box(false);items.setBackground(ui.pill(BG,17));
        ui.attach(box,items,14);
        if(profile==DeviceProfile.HONOR) {
            ui.option(items,POWER,ui.getString(R.string.app_launch),"",v->{
                sheet.dismiss();
                ui.openSetupSettings(new Intent().setClassName("com.hihonor.systemmanager",
                        "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"));
            });
        }
        ui.option(items,GEAR,ui.getString(R.string.access_settings),"",v->{
            sheet.dismiss();
            ui.openSetupSettings(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        });
        ui.option(items,PHONE,ui.getString(R.string.app_info),"",v->{
            sheet.dismiss();
            ui.openSetupSettings(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package",ui.getPackageName(),null)));
        });
        sheet.show();
    }
}
