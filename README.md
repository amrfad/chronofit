# ChronoFit

ChronoFit is an Android digital wellbeing application that pairs on-device pose detection with intentional friction to help users break compulsive app-opening habits through physical exercise.

## Operating Modes

ChronoFit supports two complementary operating modes that can be used **independently or combined on the same app**. When both are enabled for an app, you must pass the Manual Push-up Lock **and** have available Screen Time credits to use it:

### Mode A — Earn Screen Time
- Perform push-ups in front of the front camera to earn shared screen-time credits (default: 2 minutes per push-up, configurable).
- Select which applications consume credits while in the foreground.
- Credits deduct in real time while a monitored app is in the foreground.
- When credits reach zero, monitored apps are intercepted until more push-ups are completed.

### Mode B — Manual Push-up App Lock (Push-up to Unlock)
- **User-initiated friction**: When you consciously decide to stop scrolling, select an app (e.g., Instagram), configure a push-up target (1–50, default 20) and an unlock window (default 10 minutes), and press **Lock App**.
- ChronoFit immediately activates the lock for that application.
- Attempting to open the locked application displays a blocking screen (*"Take a moment before you scroll."*).
- Completing the required push-up count unlocks **only that application** for the configured duration, without modifying your Earn Screen Time credits.
- ChronoFit never automatically locks apps based on usage duration or attempts to infer emotional state.

## Architecture

- **UI Layer**: 100% Jetpack Compose + Material 3 (`MainActivity` with Navigation Compose + dedicated `BlockingOverlayActivity`), supporting Light, Dark, and System themes.
- **Persistence Layer**:
  - **Room** (`ChronoFitDatabase`): `app_policies`, `unlock_authorizations`, `exercise_sessions`, `screen_time_credits`, and `credit_transactions` with transactional updates for exercise completion and authorization granting.
  - **DataStore Preferences** (`UserPreferencesRepository`): conversion rates, default lock targets, theme preference, emergency override configuration, and one-time migration state from legacy `PushUpTimer` `SharedPreferences`.
- **Domain Layer** (pure Kotlin, unit-tested):
  - `PushUpDetector`: Left/right visibility-based landmark selection, orientation-agnostic posture validation, EMA elbow-angle smoothing, consecutive-frame debouncing, minimum rep interval, and temporary landmark loss tolerance.
  - `AccessPolicyEvaluator`: Centralized, mode-isolated access evaluation with built-in exclusions for ChronoFit, launchers, SystemUI, Settings, permission controllers, and dialer/emergency apps.
  - `CreditCalculator`: Credit earning, deduction, and duration formatting.
- **Monitoring & Interception Layer**:
  - `AppBlockerService` (`AccessibilityService`): Dynamically observes Room policies via `AccessPolicyCache`, tracks foreground app transitions, and intercepts restricted app launches with per-package debouncing to prevent redirect loops.
  - `AppMonitoringService` (`foregroundServiceType="specialUse"`): Deducts Earn Screen Time credits while monitored apps are in the foreground and expires temporary Push-up to Unlock authorizations in real time.
  - `BootCompletedReceiver`: Reconciles expired unlock authorizations across device restarts.

## Technology Stack

- **Language**: Kotlin 2.0.21
- **UI**: Jetpack Compose (BOM 2024.12.01), Material 3, Navigation Compose
- **Persistence**: Room 2.6.1 (KSP), DataStore Preferences 1.1.1
- **Computer Vision**: CameraX 1.4.1, MediaPipe Tasks Vision 0.10.14 (`pose_landmarker_lite.task`)
- **Concurrency**: Kotlin Coroutines & Flow

## Required Permissions

ChronoFit requests only the permissions required for its features (legacy `REQUEST_INSTALL_PACKAGES` has been removed in favor of standard `<queries>` for launchable apps):

1. **Camera (`CAMERA`)**: Used solely during active exercise sessions for on-device push-up detection.
2. **Accessibility Service (`BIND_ACCESSIBILITY_SERVICE`)**: Detects when a restricted app enters the foreground so ChronoFit can display the blocking screen.
3. **Display Over Other Apps (`SYSTEM_ALERT_WINDOW`)**: Allows ChronoFit to present the blocking interface over restricted apps.
4. **Usage Access (`PACKAGE_USAGE_STATS`)**: Supports accurate foreground usage tracking for Earn Screen Time mode.
5. **Notifications (`POST_NOTIFICATIONS`, Android 13+)**: Displays a low-priority persistent indicator while background monitoring is active.

## Build & Test Instructions

### Prerequisites
- Android SDK (compileSdk 35, minSdk 26, targetSdk 34)
- JDK 17 or JDK 21

### Run Unit Tests
```bash
./gradlew testDebugUnitTest
```

### Build Debug APK
```bash
./gradlew assembleDebug
```
The output APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Known Android Platform Limitations

- **App locking is not unbypassable**: Android intentionally allows users to disable Accessibility Services, revoke Overlay permissions, force-stop apps, or uninstall ChronoFit from system Settings. ChronoFit is designed as deliberate behavioral friction rather than an unbreakable kiosk lock.
- **OEM Battery Optimization**: Some device manufacturers aggressively kill background services. Disabling battery optimization for ChronoFit improves monitoring reliability.
- **Background Foreground-Service Restrictions**: On Android 12+, `AppMonitoringService` may not be started from the background if the system restricts background FGS starts; opening ChronoFit or enabling the Accessibility Service starts it cleanly.
- **Lighting & Framing**: Push-up detection requires the front camera to see your upper body (shoulder, elbow, wrist) in reasonable lighting.

## Privacy Considerations

- All camera frames are processed **100% locally on-device** using MediaPipe Pose Landmarker.
- No video, images, pose data, or app usage statistics are ever transmitted to external servers.
- All policies, credits, and exercise sessions are stored locally on the device.
