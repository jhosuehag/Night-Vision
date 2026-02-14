# Night Shade - Technical Report v1.0

## 1. Project Overview

*   **Goal:** To provide an Android utility that enables sub-minimum brightness levels for screen dimming, ideal for night-time usage and eye protection.
*   **Tech Stack:** 
    *   **Languages:** Kotlin
    *   **UI Framework:** Jetpack Compose (Interop with Android Views)
    *   **Core Components:** `LifecycleService`, `WindowManager` API, `BroadcastReceiver`
    *   **Permissions:** `SYSTEM_ALERT_WINDOW`, `POST_NOTIFICATIONS`, `WRITE_SETTINGS`
*   **Architecture:** 
    *   **MVVM-ish Structure:** `OverlayService` acts as the central State Manager and View Controller.
    *   **Service-Driven UI:** The application logic resides primarily within a foreground service that manages overlay windows independently of the main Activity.

## 2. Key Features Implemented

### **Double Overlay Architecture**
To achieve both interactivity and pass-through capability, the application uses two distinct overlay windows:
1.  **Dimmer Layer (The "Curtain"):** A full-screen `ComposeView` with `FLAG_NOT_TOUCHABLE` and `FLAG_LAYOUT_NO_LIMITS`. This allows touch events to pass through to underlying apps while dimming the entire screen (including status and navigation bars).
2.  **Control Widget (The "Remote"):** A separate, interactive `ComposeView` with `FLAG_WATCH_OUTSIDE_TOUCH`. It floats above the dimmer and handles user input (slider, settings, close).

### **Foreground Service & Notification Handling**
*   **Persistent Notification:** Ensures the service remains active and provides quick access controls ("Adjust", "Stop").
*   **Trampoline Activity Pattern:** Solves the Android 12+ restriction on closing the notification shade from a service. `NotificationActionActivity` acts as an invisible trampoline to intercept actions, command the service, and close the shade immediately.

### **System Integration "Hardening"**
*   **Minimum Brightness Enforcement:** When enabled in Settings, the app intelligently overrides system brightness.
    *   **Auto-Brightness Bypass:** It forces `SCREEN_BRIGHTNESS_MODE_MANUAL` to prevent the system's ambient light sensor from fighting the app.
    *   **Safe Minimum:** Sets brightness to level `1` (not `0`, to avoid screen-off issues on some devices).
*   **State Restoration:** The service snapshots the user's original brightness settings (Mode & Level) on launch and faithfully restores them when the service is stopped or destroyed.

### **UX Refinements**
*   **Auto-Hide Timer:** The control widget automatically fades out after 4 seconds of inactivity to reduce clutter.
*   **Touch-Outside Dismissal:** Tapping anywhere outside the control widget efficiently hides it, thanks to `FLAG_WATCH_OUTSIDE_TOUCH`.
*   **UI Synchronization:** `MainActivity` uses a `BroadcastReceiver` listening for `ACTION_SERVICE_STOPPED` and checks `OverlayService.isRunning` to update the "Start/Stop" button state in real-time, preventing race conditions.
*   **Crash Prevention:** Robust error handling in `onDestroy` wraps View removal calls in `try-catch` blocks to prevent crashes if views are already detached (a common `WindowManager` race condition).

## 3. Current User Flow

1.  **Launch:** User opens `MainActivity`.
2.  **Setup:** App checks for `SYSTEM_ALERT_WINDOW` permission. If missing, prompts user.
3.  **Activation:** User taps "TAP TO START". Usage of `startForegroundService`.
4.  **Transition:** `MainActivity` moves to background (`moveTaskToBack`), revealing the **Control Widget** and **Dimmer**.
5.  **Interaction:** 
    *   User adjusts slider -> Dimmer opacity changes instantly.
    *   If "Minimum Brightness" enabled -> System brightness drops to min.
6.  **Background:** Widget auto-hides. User interacts with other apps through the dimmer.
7.  **Restoration/Stop:** 
    *   User taps Notification "Adjust" -> Widget reappears.
    *   User taps Notification "Stop" -> Service stops, Views removed, System Brightness restored.

## 4. Known Technical Solutions (The "Tricky Parts")

### A. The Notification Shade Issue
**Problem:** In Android 12+, a Service cannot close the Notification Shade directly using `Intent.ACTION_CLOSE_SYSTEM_DIALOGS` unless it has special privileges or is an Activity.
**Solution:** Implemented **`NotificationActionActivity`** (The Trampoline).
*   The notification actions (`PendingIntent`) launch this invisible, transparent Activity.
*   This Activity forwards the command (`ACTION_ADJUST` or `ACTION_STOP`) to the Service.
*   It immediately calls `finish()`.
*   **Result:** The system treats this as an Activity interaction, automatically collapsing the Notification Shade.

### B. Compose in a Service
**Problem:** Jetpack Compose requires a `LifecycleOwner` and `SavedStateRegistryOwner` to function, which `Service` does not provide by default for Views.
**Solution:**
*   Manually attached the Service (which is a `LifecycleService`) as the `ViewTreeLifecycleOwner`.
*   Instantiated a `SavedStateRegistryController` to provide the necessary registry, enabling Compose to run its internal state loops within a WindowManager Context.

### C. System Auto-Brightness Conflict
**Problem:** Setting `SCREEN_BRIGHTNESS` would be immediately overridden by the OS if "Adaptive Brightness" was active.
**Solution:** 
*   Before applying brightness level 1, the app checks for `WRITE_SETTINGS` permission.
*   It then strictly enforces `Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL`.
*   Crucially, it **restores** the original mode (Manual or Auto) upon exit.

## 5. Future Improvements (Roadmap v2.0)

1.  **Blue Light Filter (Color Temperature):** 
    *   Enhance the dimmer to overlay a colored layer (e.g., Amber/Red) instead of just Black, to filter out blue light for better sleep hygiene.
2.  **Scheduling & Timer:** 
    *   Add "Auto-Start at Sunset" and "Auto-Stop at Sunrise" features using `AlarmManager` or `WorkManager`.
3.  **Quick Settings Tile:** 
    *   Implement a `TileService` to allow users to toggle Night Shade directly from the Android Quick Settings panel (System Tray).
