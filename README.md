# Auto Reel Scroller

An Android accessibility-based auto-scrolling utility for short-form video feeds.

## Current MVP (v1.0)
- Adjustable timed swipe interval (5–60 seconds).
- Start/stop controls.
- Uses Android AccessibilityService gesture dispatch.
- Works as a general screen swipe while enabled; open a Shorts/Reels feed before starting.

## Important limitations
- This version is timer-based. YouTube and Instagram do not consistently expose playback position or an end-of-video event to third-party accessibility services.
- It does **not** yet detect video completion. Reliable detection may require user-approved screen capture and on-device visual analysis, which is a future feature.
- While running, a swipe can affect whichever app is currently visible. Stop it before using other apps.
- Android requires the user to manually enable the accessibility service in Settings. The app cannot enable it silently.

## Build
Open this project in Android Studio (Giraffe or newer) and let Gradle sync. Then build **app > assembleDebug**.

Requirements: JDK 17 and Android SDK 35.

## Permissions and privacy
No internet permission, analytics, account login, or data collection is included. Accessibility is used only to dispatch the requested swipe gestures.
