# Product Requirements Document (PRD) - Night Shade

## 1. Project Overview
Night Shade is an Android utility app designed to lower screen brightness below the system's minimum limit. It achieves this by overlaying a semi-transparent black layer over the entire screen. The app features a minimalist CyberpunkDark Mode aesthetic.

## 2. Core Features & User Flow
Based on the provided design mockups

### A. Main Activity (Landing Screen)
- Goal Request permissions and start the service.
- UI - Large circular Start buttonicon.
    - If `SYSTEM_ALERT_WINDOW` permission is missing Show a Permission Required card with a Grant Permission button.
    - If permission is granted The button starts the Foreground Service and closes the Activity (or minimizes it), showing the Floating Control immediately.

### B. Floating Control Widget (The Interface)
- Goal Allow user to adjust opacity.
- UI A compact, rounded card floating over the screen (Window Type Application Overlay).
- Elements
    - Icon & Title Night Shade.
    - Opacity Percentage Text (e.g., 45%).
    - Slider Controls the alpha of the Dimmer Layer.
    - Close Button (X) Hides the widget but keeps the Dimmer active.
    - SettingsCog icon Opens the main app.
- Behavior - Auto-Hide If the user doesn't touch the widget for 3-5 seconds, it fades outdisappears.
    - Re-appear Triggered via the Notification.

### C. Notification Panel
- Goal Keep the service alive and provide quick access.
- UI A persistent notification.
- Actions
    - Adjust Re-opens the Floating Control Widget.
    - Stop Kills the service and removes all overlays.

## 3. Technical Architecture

### Tech Stack
- Language Kotlin
- UI Jetpack Compose (for Activity and Overlay Views).
- Architecture MVVM (Model-View-ViewModel).
- Service Android Foreground Service (Critical for overlay persistence).

### The Double Overlay Strategy (Critical)
To ensure the phone remains usable while dimmed, we must manage TWO separate WindowManager views
1.  The Dimmer Layer
    - `WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY`
    - Flags `FLAG_NOT_TOUCHABLE  FLAG_NOT_FOCUSABLE  FLAG_LAYOUT_IN_SCREEN`
    - Visual Full-screen black container. Alpha is controlled by the ViewModel.
    - Logic Touches must pass through this layer to the apps below.
2.  The Control Widget
    - `WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY`
    - Flags `FLAG_NOT_FOCUSABLE  FLAG_LAYOUT_IN_SCREEN` (Touchable).
    - Visual The Night Shade card from Design #2.
    - Logic Intercepts touches for the sliderbuttons.

### Data Flow
- `OverlayService` holds the `WindowManager` references.
- `OverlayViewModel` holds the state (`_opacity`, `_isWidgetVisible`).
- State changes in the Slider (Widget) update the ViewModel - updates the Alpha of the Dimmer Layer immediately.