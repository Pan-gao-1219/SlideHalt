package cn.zhihua.focus;

import java.util.Locale;

/** Manufacturer affects setup hints only. Detection remains based on the visible window. */
enum DeviceProfile {
    XIAOMI, OPPO, VIVO, HONOR, HUAWEI, SAMSUNG, PIXEL, GENERIC;

    static DeviceProfile identify(String brand,String manufacturer) {
        DeviceProfile family=match(brand);
        return family==GENERIC?match(manufacturer):family;
    }
    private static DeviceProfile match(String name) {
        if(name==null) return GENERIC;
        switch(name.trim().toLowerCase(Locale.ROOT)) {
            case "xiaomi": case "redmi": case "poco": return XIAOMI;
            case "oneplus": case "oppo": case "realme": return OPPO;
            case "iqoo": case "vivo": return VIVO;
            case "honor": return HONOR;
            case "huawei": return HUAWEI;
            case "samsung": return SAMSUNG;
            case "google": case "pixel": return PIXEL;
            default: return GENERIC;
        }
    }

    // Keep OEM launchers, phone UIs and permission managers out of the picker
    // and out of the service even when an older configuration selected them.
    static boolean protectedSystemApp(String pkg) {
        switch(pkg) {
            case "com.miui.home": case "com.mi.android.globallauncher":
            case "com.miui.securitycenter": case "com.miui.securitycore":
            case "com.oppo.launcher": case "com.oplus.launcher":
            case "net.oneplus.launcher": case "com.coloros.safecenter":
            case "com.oplus.safecenter": case "com.bbk.launcher":
            case "com.vivo.launcher": case "com.iqoo.secure":
            case "com.huawei.android.launcher": case "com.hihonor.android.launcher":
            case "com.huawei.systemmanager": case "com.hihonor.systemmanager":
            case "com.sec.android.app.launcher": case "com.samsung.android.lool":
            case "com.samsung.android.dialer": case "com.samsung.android.incallui":
            case "com.google.android.apps.nexuslauncher": return true;
            default: return false;
        }
    }
}
