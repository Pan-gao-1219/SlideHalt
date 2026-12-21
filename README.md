# SlideHalt
🍃 SlideHalt — Attention Is All You Need. A privacy-focused Android app that intelligently detects and blocks short-video feeds while keeping other app features accessible. Customize reminders, set focus timers, and track your progress. Fully offline. Stop scrolling. Reclaim your attention.

**Android 9+ · Test build 0.4.2 · Simplified Chinese interface** · [中文使用说明](README.zh-CN.md)

| Focus | Activity | Reminders |
| --- | --- | --- |
| ![Focus dashboard](docs/home.png) | ![Daily activity and app breakdown](docs/history.png) | ![Reminder editor and preview](docs/reminder.png) |

[Dark mode](docs/night.png) · [Focus lock](docs/lock.png) · [Timer](docs/timer.png) · [Reminder in action](docs/auto.png)

## How it works

Choose the apps to monitor. SlideHalt looks for full-screen paging, video controls and interaction buttons, then checks the screen again before acting. You can let it respond as soon as it recognizes a feed or wait until you swipe.

- **Remind** displays a message you write. Insert the app name or today's count and choose how often to repeat the reminder.
- **Exit** goes back or returns to the home screen. Some apps open directly into a feed, so this can make other features harder to reach.
- **Lock** locks the entire device and may require you to unlock it again.

The app tracks daily and monthly totals locally. A PIN or focus timer can restrict changes inside SlideHalt. Android can still stop the service, and you can always revoke its access in system settings.

## Build and test

Open the project in Android Studio, or use the Windows PowerShell scripts with JDK 17, Android SDK Platform 36 and Build Tools 36.0.0. Set `JAVA_HOME` and `ANDROID_HOME` first.

```powershell
.\tests\run.ps1 -Jdk $env:JAVA_HOME
.\build.ps1 -Sdk $env:ANDROID_HOME -Jdk $env:JAVA_HOME
```

The script produces `build/Zhihua-0.4.2-test.apk` and generates a local test key in `.local/`. Keep that key for updates to your own test installation. It uses a public test password and is unsuitable for distribution.

## First run and privacy

1. Open **止滑** and select the apps you want under **拦截范围**. Start with **拦截动作 → 只提醒** (reminders only).
2. Tap **开启拦截**, read the disclosure and enable **止滑 · 短视频拦截** in Android's accessibility settings if you agree.
3. Tap **试滑一次** and swipe vertically. A successful practice swipe returns silently to the dashboard and leaves the counters unchanged.
4. Try both ordinary screens and video feeds before switching to automatic exit. App updates, custom controls and background restrictions can cause incorrect or missed detections.

The accessibility service can read sensitive text and controls in monitored apps and perform system actions. Detection runs on the device. SlideHalt requests no internet permission and saves no screenshots or page text. It keeps preferences and aggregate counts locally. The screenshots above use test data from an Android emulator.
