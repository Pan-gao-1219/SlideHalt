# SlideHalt
🍃 SlideHalt — Attention Is All You Need. A privacy-focused Android app that intelligently detects and blocks short-video feeds while keeping other app features accessible. Customize reminders, set focus timers, and track your progress. Fully offline. Stop scrolling. Reclaim your attention.

**Android 9+ · English and Simplified Chinese** · [Download the 0.5.2 test APK](https://github.com/Pan-gao-1219/SlideHalt/releases/download/v0.5.2/SlideHalt-0.5.2-test.apk) · [中文使用说明](README.zh-CN.md)

| Focus | Activity | Reminders |
| --- | --- | --- |
| ![Focus dashboard](docs/home-en.png) | ![Daily activity and app breakdown](docs/history-en.png) | ![Reminder editor and preview](docs/reminder-en.png) |

[Dark mode](docs/night-en.png) · [Device setup](docs/setup-en.png) · [Reminder in action](docs/auto-en.png)

## Language and device support

One APK includes both languages. Open the gear menu and choose **Language → English**, **简体中文** or **System default**. From the Chinese interface, use **齿轮 → 应用语言 → English**. On Android 13 and later, the choice syncs with [Android's per-app language setting](https://developer.android.com/guide/topics/resources/app-languages). Saved reminders stay in the language you wrote them in. Both `{app}` and `{应用}` insert the app name. Both `{count}` and `{今日次数}` insert today's count.

Open **Device setup** to check the accessibility connection, blocking status, background restrictions and battery saver. The app offers setup tips for Xiaomi, Redmi, POCO, OPPO, OnePlus, realme, vivo, iQOO, HONOR, Android-based Huawei devices, Samsung and Pixel. Other devices get general Android guidance. Battery settings differ by model. Android may not report every restriction.

Earlier tests covered a Xiaomi 14 and sample screens on Android 9 and 15 emulators. Detection looks for both English and Chinese controls regardless of your SlideHalt language. Third-party apps can change their layouts or hide controls from accessibility.

### If blocking stops on battery power

SlideHalt runs without a USB cable or USB debugging. If a banner stays visible and videos stop closing after you unplug the phone, the system may have frozen the service. Reopen SlideHalt and check **Device setup**. Both accessibility and blocking should be on. Confirm the target is selected under **Apps** and use **On detection** with **Auto exit** for this test.

1. On HONOR, open **Settings & help → Device setup → App launch**. If the shortcut is unavailable, search system settings for **App launch**.
2. Find SlideHalt. Turn off **Manage automatically** for SlideHalt only, enable **Run in background** and confirm. Leave other options unchanged. This may increase battery use. See [HONOR’s background activity guide](https://www.honor.com/cn/support/content/zh-cn00428704/).
3. Unplug the phone, go Home and wait 30 seconds. Open a feed such as Douyin. After it closes, wait another 30 seconds and try WeChat Channels. Check that both feeds close and each reminder disappears without reopening SlideHalt.

**Check App launch** remains visible because Android does not expose this HONOR switch to SlideHalt. **Focus lock → Hide in Recents** hides the HONOR task card while keeping the screen available. Android may still reclaim the task. After a force stop, reopen SlideHalt and check the service.

On Xiaomi, Redmi or POCO, if background detection stops, check the battery policy for SlideHalt in app info. Try **No restrictions** only if needed. Menu names vary.

The unplugged test passed on HONOR 90 with MagicOS 9 using 0.5.1 after allowing background activity. Version 0.5.2 adds the shortcut and instructions. Auto exit banners normally last 1.8 seconds or 2.6 seconds for longer messages. Remind only uses 4.2 or 6.5 seconds. Repeated exits do not extend the visible banner.

## How it works

Choose the apps to monitor. SlideHalt looks for full-screen paging, video controls and interaction buttons, then checks the screen again before acting. You can let it respond as soon as it recognizes a feed or wait until you swipe.

- **Remind only** displays a message you write. Insert the app name or today's count and choose how often to repeat the reminder.
- **Auto exit** goes back or returns to the home screen. Some apps open directly into a feed, so this can make other features harder to reach.
- **Lock** locks the entire device and may require you to unlock it again.

The app tracks daily and monthly totals locally. A PIN or focus timer can restrict changes inside SlideHalt. Android can still stop the service, and you can always revoke its access in system settings.

## Build and test

Open the project in Android Studio, or use the Windows PowerShell scripts with JDK 17, Android SDK Platform 36 and Build Tools 36.0.0. Set `JAVA_HOME` and `ANDROID_HOME` first.

```powershell
.\tests\run.ps1 -Jdk $env:JAVA_HOME
.\build.ps1 -Sdk $env:ANDROID_HOME -Jdk $env:JAVA_HOME
```

The script produces `build/Zhihua-0.5.2-test.apk` and generates a local test key in `.local/`. Keep that key for updates to your own test installation. The local development key uses a public test password. Keep the key private and use a separate protected key for production.

## First run and privacy

Install the APK over an earlier build signed with the same key to keep settings and history. If Android reports a signature mismatch, uninstalling will erase local data.

1. Open **SlideHalt** and choose the apps to monitor under **Apps**. Start with **Action → Remind only**.
2. Tap **Enable**, read the disclosure and enable **SlideHalt · Short video blocker** in Android's accessibility settings if you agree.
3. Tap **Try a swipe** and swipe vertically. A successful practice swipe returns silently to the dashboard and leaves the counters unchanged.
4. Try both ordinary screens and video feeds before switching to automatic exit. App updates, custom controls and background restrictions can cause incorrect or missed detections.

The accessibility service can read sensitive text and controls in monitored apps and perform system actions. Detection runs on the device. SlideHalt requests no internet permission and saves no screenshots or page text. It keeps preferences and aggregate counts locally. The screenshots above use test data from an Android emulator.
