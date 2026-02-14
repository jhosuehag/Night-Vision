# Implementation Plan - Night Shade

## Phase 1: Project Setup & Permissions
- [ ] Initialize Android Project (Empty Compose Activity).
- [ ] Add dependencies (Compose, Lifecycle Service, Material3).
- [ ] Configure `AndroidManifest.xml`:
    - Add `SYSTEM_ALERT_WINDOW` permission.
    - Add `FOREGROUND_SERVICE` and `POST_NOTIFICATIONS` permissions.
    - Define `OverlayService` in manifest.
- [ ] Implement `MainActivity` UI (Design #1):
    - Create state for "Permission Granted/Denied".
    - create `checkPermission()` function.
    - Build the "Permission Required" card UI.
    - Build the "Start" button (launches Service).

## Phase 2: The Core Service & Notification
- [ ] Create `OverlayService` class extending `LifecycleService`.
- [ ] Implement `createNotificationChannel`.
- [ ] Build the Notification (Design #3):
    - Title: "Dimmer Active".
    - Content: "Current opacity: X%".
    - Action 1: "Adjust" (BroadcastReceiver -> triggers Widget Show).
    - Action 2: "Stop" (BroadcastReceiver -> stops Self).
- [ ] Start Service in Foreground.

## Phase 3: The "Dimmer" Layer (Pass-through)
- [ ] In `OverlayService`, initialize `WindowManager`.
- [ ] Create `ComposeView` for the Dimmer (Black box, full screen).
- [ ] Configure `LayoutParams` for Dimmer:
    - MUST include `FLAG_NOT_TOUCHABLE`.
    - Format `PixelFormat.TRANSLUCENT`.
- [ ] Add View to WindowManager.
- [ ] Test: Ensure screen is dark but clicks still work on apps behind it.

## Phase 4: The Floating Control Widget
- [ ] Create `ComposeView` for the Widget (Design #2).
- [ ] Implement UI:
    - Card with Dark Gray/Black background.
    - Slider (Material3 Slider).
    - Close Icon.
- [ ] Configure `LayoutParams` for Widget:
    - MUST be touchable (`FLAG_NOT_FOCUSABLE` only).
    - Gravity: Center or Top-Center.
- [ ] Implement "Auto-Hide" logic:
    - `LaunchedEffect` in Compose or `Handler` in Service.
    - Timer resets on interaction.
    - Hiding removes the View or sets Visibility to GONE.

## Phase 5: Wiring It All Together
- [ ] Connect Slider in Widget to Alpha of Dimmer View.
- [ ] Connect Notification "Adjust" button to show Widget View.
- [ ] Update Notification text when opacity changes (optional, but nice).
- [ ] Implement "Stop" action to `stopSelf()` and remove views.
- [ ] Final UI Polish to match "Cyberpunk" dark aesthetics from images.