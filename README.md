# Auto Reel Scroller

A small Android utility that automatically swipes through supported short-video feeds using Android's AccessibilityService.

## Features
- Adjustable swipe interval from 5 to 60 seconds.
- Start and stop controls.
- Swipes are restricted to YouTube, Instagram, TikTok and Facebook while one of those apps is in the foreground.
- Best-effort end-screen pause when accessible text contains cues such as “Replay” or “Watch again”.
- No account login, analytics, network permission or data collection.

## Important limitations
- Video apps do not provide a universal, reliable end-of-video signal to third-party accessibility services.
- End-screen detection depends on text exposed by each app's accessibility tree. It can miss an end screen or pause on a matching word in ordinary content.
- The app uses timed swipes; it does not inspect video frames or playback position.
- Android requires the user to enable the accessibility service manually in Settings. This app cannot enable it silently.
- The user should stop scrolling before using unrelated apps. The service ignores apps outside its supported package list.

## Build locally
Open the project in Android Studio and sync Gradle, then run the assembleDebug task.

Requirements: JDK 17, Android SDK 35, Gradle 8.9.

## GitHub Actions
Every push to main builds a debug APK and uploads it as the auto-reel-scroller-debug workflow artifact. Open the repository's Actions tab, select the latest successful run, and download the artifact.

## Privacy
The app has no internet permission and does not send data anywhere. Accessibility access is used to identify the foreground supported app, inspect visible accessibility text for a small set of end-screen cues, and dispatch the swipe gesture.
