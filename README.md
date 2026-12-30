# FocusDrive (Android)

Adaptive 3D dual-task attention-training game rewritten as a native Android application using **Kotlin**, **Jetpack Compose**, **Material 3**, and **OpenGL ES 2.0**.

## Features

- **3D OpenGL ES Track & Simulation**: Real-time perspective circuit with three environments (`Obsidian Circuit`, `Solar Ridge`, `Cryo Corridor`), 5-lane or 7-lane track widths, overhead gates, speed streaks, particle bursts, aerodynamic banking, and trauma camera shake.
- **Dual-Task Gameplay**: Collect the active target shape/color rule while ignoring distractors, dodging hazard barriers, inhibiting No-Go octagons, and responding to flank Go/No-Go tap prompts across rule switches.
- **Adaptive Difficulty (1.0 – 10.0)**: Evaluates rolling 10-second performance windows to adjust speed, spawn cadence, double waves, lateral sway, and rule-switch intervals.
- **Multiple Control Modes**: Real-time `TYPE_ROTATION_VECTOR` tilt steering (with accelerometer/magnetometer fallback and recenter button), smooth analog touch/drag & hold buttons, and hardware keyboard controls (`Arrow` / `A`–`D` / `S` center / `Space` tap prompt / `P` or `Esc` pause / `M` mute).
- **Offline Audio & Haptics**: Synthesized `AudioTrack` feedback cues on a bounded background thread and tactile `VibrationEffect` haptics.
- **Local Progress & Analytics**: Offline SQLite session history and `SharedPreferences` profile/settings with session summaries, dual progression charts (difficulty & overall accuracy), day streak tracking, signal-detection metrics (`d'`, RT SD, omission rate, dual-task balance), and CSV/JSON export.
- **Accessibility & Polish**: Bundled local Google Fonts (`Oxanium`, `Plus Jakarta Sans`, `JetBrains Mono`), custom adaptive launcher icon, edge-to-edge layout, `48.dp` minimum touch targets, reduced-motion mode, and left-handed thumb control swap.

## Note on Limitations

- **Experimental Metrics**: In-game metrics (`d'`, RT variability, omission rate, and performance bands) are experimental task-level statistics only. FocusDrive is not an FDA-cleared medical device and does not diagnose or treat ADHD.
- **Device-Local Storage**: All profile, settings, and session history remain offline on the device (exported via system share sheet as CSV or JSON). Cloud sync and PWA installation controls from the web app were omitted.
- **Motion Sensors**: Tilt steering gracefully falls back to touch/drag controls on devices or emulators without rotation vector or accelerometer+magnetometer sensors.
