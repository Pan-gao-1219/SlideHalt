# SlideHalt
🍃 SlideHalt — Attention Is All You Need. A privacy-focused Android app that intelligently detects and blocks short-video feeds while keeping other app features accessible. Customize reminders, set focus timers, and track your progress. Fully offline. Stop scrolling. Reclaim your attention.

**Android 9+ · English and Simplified Chinese** · [Download the 0.5.0 test APK](https://github.com/Pan-gao-1219/SlideHalt/releases/download/v0.5.0/SlideHalt-0.5.0-test.apk) · [中文使用说明](README.zh-CN.md)

| Focus | Activity | Reminders |
| --- | --- | --- |
| ![Focus dashboard](docs/home-en.png) | ![Daily activity and app breakdown](docs/history-en.png) | ![Reminder editor and preview](docs/reminder-en.png) |

[Dark mode](docs/night-en.png) · [Device setup](docs/setup-en.png) · [Reminder in action](docs/auto-en.png)

## Language and device support

One APK includes both languages. Open the gear menu and choose **Language → English**, **简体中文** or **System default**. From the Chinese interface, use **齿轮 → 应用语言 → English**. On Android 13 and later, the choice syncs with [Android's per-app language setting](https://developer.android.com/guide/topics/resources/app-languages). Saved reminders stay in the language you wrote them in. Both `{app}` and `{应用}` insert the app name. Both `{count}` and `{今日次数}` insert today's count.

Open **Device setup** to check the accessibility connection, blocking status, background restrictions and battery saver. The app offers setup tips for Xiaomi, Redmi, POCO, OPPO, OnePlus, realme, vivo, iQOO, HONOR, Android-based Huawei devices, Samsung and Pixel. Other devices get general Android guidance. Battery settings differ by model. Android may not report every restriction.

Testing covers a Xiaomi 14 and sample screens on Android 9 and 15 emulators. Other brands still need hands-on verification. Detection looks for both English and Chinese controls regardless of your SlideHalt language. Third-party apps can change their layouts or hide controls from accessibility.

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

The script produces `build/Zhihua-0.5.0-test.apk` and generates a local test key in `.local/`. Keep that key for updates to your own test installation. The local development key uses a public test password. Keep the key private and use a separate protected key for production.

## First run and privacy

1. Open **SlideHalt** and choose the apps to monitor under **Apps**. Start with **Action → Remind only**.
2. Tap **Enable**, read the disclosure and enable **SlideHalt · Short video blocker** in Android's accessibility settings if you agree.
3. Tap **Try a swipe** and swipe vertically. A successful practice swipe returns silently to the dashboard and leaves the counters unchanged.
4. Try both ordinary screens and video feeds before switching to automatic exit. App updates, custom controls and background restrictions can cause incorrect or missed detections.

The accessibility service can read sensitive text and controls in monitored apps and perform system actions. Detection runs on the device. SlideHalt requests no internet permission and saves no screenshots or page text. It keeps preferences and aggregate counts locally. The screenshots above use test data from an Android emulator.
