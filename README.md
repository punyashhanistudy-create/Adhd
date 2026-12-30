# FocusDrive 2.0

Dual-purpose native Android platform combining:
1. **Standardised Assessment Mode** — fixed difficulty, fixed timing, reproducible seeded protocols (`CPT`, `Go/No-Go`, `Flanker`, `Task-Switch`, and experimental `1-Back / 2-Back Beta`), separate practice vs. scored trials, and immutable trial-level records.
2. **Adaptive Training Mode** — 3D OpenGL ES 2.0 driving game with tilt/touch controls, 10-effect PBR pipeline, and multidimensional conservative difficulty control.

> **Important:** FocusDrive 2.0 is an experimental educational application. It is **not** an FDA-cleared medical device and does **not** diagnose, screen, grade, or treat ADHD.

## Architecture

- `com.focusdrive.cognitive` — Core trial model, event-driven `StimulusEvent`, `CognitiveScoring`, and `DualTaskScoring`.
- `com.focusdrive.assessment` — Version-controlled fixed protocols (`v2.0.0`) with reproducible seeded trial generation.
- `com.focusdrive.training` — 6-domain `AdaptiveController` (`DifficultyVector`, hysteresis, ±0.2 bounded steps, speed-accuracy guardrails).
- `com.focusdrive.persistence` — Immutable `AssessmentSessionRecord` backed by `LocalRepository` (SQLite v2 with non-destructive v1 migration).
- `com.focusdrive.app.gl` — OpenGL ES 2.0 PBR pipeline (HDRI sky, displacement/roughness/AO maps, clear coat, planar reflections, volumetric fog, particles, DoF, ACES color grading).
- `com.focusdrive.app.ui` — Jetpack Compose Material 3 screens with separated **Assessment** and **Training** modes, dashboards, and privacy controls.

## Build & Test

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

Release AAB builds require your own upload keystore configured outside source control (`./gradlew :app:bundleRelease`).

## Documentation

- [`SOURCES.md`](SOURCES.md) — Scientific references & instrument licensing compliance.
- [`VALIDATION_PLAN.md`](VALIDATION_PLAN.md) — Prospective psychometric & clinical validation study design.
- [`PRIVACY_POLICY.md`](PRIVACY_POLICY.md) — Offline-first local storage & zero-tracking policy.
- [`CHANGELOG.md`](CHANGELOG.md) — Release history.

## Known Limitations

- Clinical validation has **not** yet been performed; no clinical norms or ADHD cut-offs exist.
- Touch-screen and display refresh latency vary across Android devices.
- Working-memory N-back modules are marked **BETA** and excluded from core battery summaries.
- No Play Store release signing keystore is committed to the repository.
