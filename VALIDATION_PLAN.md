# FocusDrive 2.0 Validation Plan

> **Status:** Prospective study design only. **No clinical validation data has been collected or fabricated.** Development unit tests verify software correctness, not diagnostic validity or clinical efficacy.

## 1. Development Verification vs. Clinical Validation

| Layer | Purpose | Current Status |
| --- | --- | --- |
| Software & Unit Tests | Verify scoring formulas, edge cases, exclusions, adaptive bounds, protocol reproducibility | Implemented (`app/src/test/`) |
| Usability & Timing Audit | Measure Android input/frame jitter across device tiers | Pending multi-device lab testing |
| Clinical & Psychometric Validation | Establish reliability, validity, norms, and training transfer | **Not yet conducted** |

## 2. Psychometric Domains to Evaluate

- **Content validity:** Independent review by clinical neuropsychologists and cognitive scientists of task instructions, target ratios, rule clarity, and distractor salience.
- **Construct validity:** Confirmatory factor analysis testing whether CPT, Go/No-Go, Flanker, Task-Switch, Dual-Task, and N-Back load onto expected latent domains.
- **Convergent validity:** Correlations against gold-standard comparator instruments (e.g., licensed clinical CPT, NIH Toolbox Flanker, Trail Making Test B, Digit Span Backwards).
- **Discriminant validity:** Low correlations with unrelated constructs (e.g., simple motor reaction time, screen size, visual acuity once controlled).
- **Test-retest reliability:** Intraclass correlation coefficients (ICC) across 1-week and 4-week intervals.
- **Internal consistency:** Split-half reliability (Spearman-Brown corrected) for RT medians and accuracy indices across odd/even trials.
- **Practice effects:** Quantify learning curves across repeated baseline administrations.
- **Alternate-form equivalence:** Test multiple deterministic PRNG seeds for equivalent difficulty and error distributions.
- **Device-related measurement error:** Compare 60 Hz, 90 Hz, and 120 Hz OLED/LCD displays and tilt vs. touch input channels.
- **Motor confounding:** Evaluate steering deviation and motor-only latency separately from cognitive latency.
- **Language & cultural adaptation:** Forward/back translation and DIF analysis across age and language groups.
- **Age-related considerations:** Stratified norms across children, adolescents, young adults, and older adults.

## 3. Proposed Prospective Study Design

- **Population:** Community and clinical outpatient cohorts (separate strata for healthy controls and clinician-evaluated participants).
- **Sample-size justification:** Target `N >= 160` (e.g., ~80 per arm for convergent validity power >= 0.80 to detect `r >= 0.30` at `alpha = 0.05`, plus 20% attrition buffer); subgroup norming requires larger stratified cohorts (`N >= 100` per age band).
- **Pre-registered outcomes:** Primary: test-retest ICC for CPT omission rate, Go/No-Go commission rate, Flanker interference cost, and Task-Switch cost. Secondary: convergent correlations and far-transfer measures after adaptive training.
- **Comparator instruments:** Licensed clinical attention batteries and structured clinical interviews administered by blinded assessors where feasible.
- **Test-retest intervals:** Baseline (Day 0), Retest (Day 7 ± 2), and Follow-up (Day 28 ± 3).
- **Statistical analysis plan:** Robust non-parametric medians, bootstrap 95% CIs, ICC(2,1), Bland-Altman agreement plots, mixed-effects longitudinal models controlling for device refresh rate and input modality.
- **Governance:** Requires IRB / Ethics Committee approval, written informed consent (and parental assent for minors), anonymized data handling, and independent biostatistical review before any clinical claims are made.
