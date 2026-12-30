# Changelog

## 2.0.0 — Dual-Purpose Assessment & Adaptive Training Platform
- Added modular packages: `com.focusdrive.cognitive`, `com.focusdrive.assessment`, `com.focusdrive.training`, and `com.focusdrive.persistence`.
- Separated **Standardised Assessment Mode** (fixed difficulty, fixed timing, seeded sequences, practice vs. scored trials, versioned protocols) from **Adaptive Training Mode** (3D driving game).
- Added version-controlled protocols (`v2.0.0`): Sustained Attention (CPT), Inhibitory Control (Go/No-Go), Selective Attention (Flanker), Cognitive Flexibility (Task-Switch), and experimental Working Memory (1-Back / 2-Back Beta).
- Implemented `CognitiveScoring` with transparent exclusion tracking (`<150ms` premature, `>3000ms` late outliers, duplicate IDs, invalid timestamps, interrupted sessions), congruency interference, switch cost, vigilance decrement, and `DualTaskScoring`.
- Implemented 6-domain `AdaptiveController` (`sustainedAttention`, `inhibition`, `flexibility`, `workingMemory`, `motor`, `temporalPressure`) with 20-trial minimum gate, hysteresis, speed-accuracy trade-off detection, bounded ±0.2 steps, and domain isolation.
- Upgraded SQLite database from v1 to v2 with non-destructive migration adding `assessment_sessions`, immutable `cognitive_trials`, `derived_scores`, and `motor_baselines`.
- Split Dashboard into separate **Training** and **Assessment** tabs with independent CSV exports.
- Added **Privacy & Local Data Storage** screen with pseudonymous local ID, trial count, JSON export, and full wipe.
- Added `SOURCES.md`, `VALIDATION_PLAN.md`, `PRIVACY_POLICY.md`, and unit tests for cognitive scoring, dual-task costs, adaptive controller, and assessment protocols.
- Fixed GitHub Actions workflow (`.github/workflows/build-apk.yml`) to build from repository root with JDK 21 and Android SDK 36.

## 1.0.0 — Native Android & 10-Effect GLES 2.0 Pipeline
- Ported FocusDrive from React/Three.js to native Kotlin, Jetpack Compose, Material 3, and OpenGL ES 2.0.
- Implemented procedural PBR maps (displacement, roughness, AO), dual-lobe clear coat, HDRI sky dome, planar reflections, volumetric fog/cones, particles/shockwaves, bokeh DoF, and ACES color grading.
- Added GLSL uniform precision fix (`uIsMirrorPass`, `uTime`) for cross-GPU shader linking.
- Bundled local fonts (`Oxanium`, `Plus Jakarta Sans`, `JetBrains Mono`) and custom adaptive launcher icons.
