# Auto Reel Scroller

An Android utility for hands-free scrolling in supported short-video feeds.

## Detection and scrolling
- Adjustable fallback swipe interval (5–60 seconds).
- Accessibility checks the visible UI tree for explicit end-screen cues.
- Optional Android screen capture runs on-device ML Kit text recognition over sampled frames and looks for labels such as “Replay” and “Watch again”.
- A detected end-screen cue pauses auto-scrolling.
- Swipe gestures are restricted to YouTube, Instagram, TikTok and Facebook.

## Setup
1. Install the debug APK.
2. Enable **Auto Reel Scroller** under Android Settings → Accessibility.
3. Open the app and tap **START HYBRID AUTO SCROLL**.
4. Approve Android's screen-capture prompt if you want visual OCR detection.
5. Switch to a supported short-video feed. Tap STOP in the app to end the session.

Screen capture is optional. If declined, the app uses accessibility text detection and the timed fallback only.

## Important limitations
- YouTube and other short-video apps do not expose a universal playback-finished event to third-party apps.
- OCR and accessibility can miss end screens, or match words that appear in ordinary video content. Detection is best-effort, not guaranteed.
- The timer is a fallback, not proof that a video has ended.
- The user must approve screen capture each session. Android displays an ongoing foreground-service notification while capture is active.
- Screen frames are processed locally using on-device ML Kit. The app has no internet permission and does not upload screenshots or OCR text.
- Battery use is higher while screen capture/OCR is active than when using accessibility + timer alone.

## Build
Open in Android Studio with JDK 17 and Android SDK 35, or run:
```bash
gradle assembleDebug
```

GitHub Actions builds a debug APK on pushes to `main`. Download the `auto-reel-scroller-debug` artifact from the latest successful run in the Actions tab.
