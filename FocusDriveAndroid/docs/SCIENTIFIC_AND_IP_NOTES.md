# FocusDrive — Scientific Rationale, Regulatory Framing & Internal IP Notes

> **INTERNAL DOCUMENT — REVIEW BEFORE PUBLIC DISCLOSURE.**  
> This document summarizes FocusDrive's original design, responsible scientific framing, potential internal IP considerations (for review by qualified counsel *before* public publication or commercial launch), and a roadmap distinguishing implemented capabilities from proposed future validation studies.

---

## 1. Originality & Clean-Room Architecture
FocusDrive is an original Kotlin, Jetpack Compose, OpenGL ES, and Room implementation inspired strictly by general, publicly described dual-task cognitive training principles (simultaneous continuous visuomotor tracking + go/no-go discrimination + adaptive staircase control).

- **No proprietary assets, source code, shaders, characters, audio, branding, or trademarks** from EndeavorOTC®, Akili Interactive Labs, or any third-party product are used or referenced in the application.
- All 3D geometry (`GeometryBuilder.kt`), GLSL shaders (`ShaderProgram.kt`), procedural PCM audio (`SoundHaptics.kt`), adaptive rules (`AdaptiveEngine.kt`), and research workflows (`ResearchManager.kt`) are authored from scratch.

---

## 2. Regulatory & Claims Framing (Non-SaMD Positioning)
Unless FocusDrive later undergoes formal clinical validation and regulatory clearance (e.g., FDA De Novo / 510(k), EU MDR Class IIa), product copy, app-store listings, and research materials **must** uphold the following boundaries:

1. **No diagnostic or grading claims:** Metrics such as `d'`, criterion `c`, omission rate, commission rate, RT SD, and RT ICV quantify **in-game task performance only** — never ADHD diagnosis, severity, or cognitive impairment.
2. **No therapeutic or cure claims:** Avoid asserting treatment, prevention, or amelioration of any medical condition.
3. **No unvalidated transfer claims:** Everyday self-management indicators (tasks completed, focus blocks, routines) are intentionally segregated from cognitive metrics in both the Room schema and UI so users and reviewers cannot misinterpret task completions as evidence of neurological transfer.

---

## 3. Potential Technical Contributions for Internal IP Review
*(If filing patent or design protection is considered, consult IP counsel **prior to** public GitHub repositories, open-source releases, or academic preprints to preserve novelty rights.)*

- **Monotonic dual-task event logging coupled with transparent override-bounded fatigue easing:** Combining `SystemClock.elapsedRealtimeNanos()` relative event streams with an auditable staircase controller (`fatigueAwareEasing` triggered by pause clusters and prolonged low-hit epochs alongside explicit user ceiling overrides).
- **Fixed-protocol isolation architecture on consumer mobile hardware:** Sharing the same OpenGL ES 3D stimulus engine between adaptive everyday training and locked-difficulty test-retest research protocols (`FIX` state), paired with local pseudonymous IDs (`FD-P-XXXXXX`), consent versioning, and an offline audit log.
- **Interrupted-activity resume scaffolding:** Co-locating a dual-task training module with lightweight task-initiation cues (2-minute start prompts, subtask breakdown, "where I left off" resume cues, and 4-4-4-4 box-breathing recovery) while maintaining strict analytical separation between self-management logs and task psychometrics.

---

## 4. Implementation Status vs. Proposed Future Validation Roadmap

### Currently Implemented (Code Complete in `FocusDriveAndroid/`)
- Offline-first native Kotlin + Compose + OpenGL ES + Room v2.0 architecture.
- Real-time `TYPE_ROTATION_VECTOR` tilt steering with portrait/landscape remapping and touch/drag fallback.
- Dual-task target/distractor/No-Go/obstacle engine with optional in-drive 1-back working memory cues and standalone 1-back/2-back practice dialog.
- Transparent adaptive staircase (`1.0–10.0`) with user ceiling override, manual hold, and fatigue-aware easing.
- Everyday executive-functioning suite (tasks, subtasks, resume cues, routines, flexible focus timer, distraction logger, box breathing).
- Isolated Research Mode with anonymous IDs, consent tracking, 3 versioned protocols, monotonic event logging, CSV/JSON manual export, data dictionary, and local audit trail.
- Pure-Kotlin JUnit 4 unit test sources covering adaptive logic, focus state machine, working memory engine, and research/analytics helpers.

### Proposed Future Validation Studies (NOT Yet Conducted)
1. **Usability & Sensor Timing Benchmark (Pilot, n = 10–20 adults):** Quantify frame-time stability, `TYPE_ROTATION_VECTOR` latency, touch-vs-tilt accuracy differences, and motion-comfort feedback across Samsung/Pixel/mid-range Android devices.
2. **Test-Retest Reliability Study (n = 30–50 adults):** Administer `sustained_fixed_v1` and `triple_load_wm_v1` across two sessions (7 days apart) to estimate intraclass correlation coefficients (ICC) for `d'`, median RT, RT ICV, and inhibition rate.
3. **Construct Validity Comparison:** Correlate in-game metrics against established open-source cognitive paradigms (e.g., SART, flanker, visual N-back) under IRB-approved protocols.
4. **Longitudinal Feasibility & Transfer Trial (If Pursue Clinical Path):** Pre-registered randomized controlled study evaluating everyday functioning endpoints independently of in-game learning effects.
