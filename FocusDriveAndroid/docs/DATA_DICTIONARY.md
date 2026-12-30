# FocusDrive — Data Dictionary & Metric Formulas (`FD-PROTO-0.1-DRAFT`)

This document defines the variables persisted in the local Room database (`focusdrive_room.db`, version `2`) and exported as files via `FileProvider` from **Progress** and **Research Mode**.

> **Plain Notice:** *"These are in-game performance measures. They do not diagnose or treat ADHD."* Metrics are reported separately and are never merged into a single diagnostic or composite score. Everyday self-management counts (`completedTasks`, `routinesDoneToday`, `focusMinutesLogged`) are kept strictly separate from task measures.

---

## 1. Raw Append-Only Event Stream (`events` table & `rawEventsToCsv`)

Schema: `events(row_id, session_id, t_ns, type, id, kind, rt_ms, value)`

| Column | Type / Unit | Description |
|---|---|---|
| `session_id` | String | Parent session ID. |
| `t_ns` | Long (ns, monotonic) | Elapsed nanoseconds from session start via `SystemClock.elapsedRealtimeNanos()`. Never wall-clock. |
| `type` | Enum String | One of `SPAWN`, `CONTACT`, `OMISSION`, `AVOID`, `TAP_RESPONSE`, `TAP_OMISSION`, `TAP_AVOID`, `PREMATURE`, `DIFFICULTY`, `PAUSE`, `RESUME`, `FRAME_DROP`. |
| `id` | Int | Entity or prompt ID (0 for non-entity events). |
| `kind` | String | Stimulus kind (`target`, `distractor`, `nogo`, `obstacle`, `tap_go`, `tap_nogo`, or `none`). |
| `rt_ms` | Double? (raw ms) | Unclamped latency. **True reaction time ONLY for `TAP_RESPONSE` (`tap_go`).** For target `CONTACT`, stores `interception_latency_ms` (lane/window-entry to contact). |
| `value` | Double? | Numeric value (e.g., new difficulty level for `DIFFICULTY`, raw frame gap ms for `FRAME_DROP` > 25 ms). |

---

## 2. Session Summary & Metadata (`sessions` table & `sessionsToCsv`)

Composite labels `inGameTier` and `dualTaskBalance` have been **removed** from the schema, UI, and exports.

### Session Metadata
| Field | Description |
|---|---|
| `session_id` | Unique local session ID. |
| `start_time_utc` | ISO-8601 UTC start time. |
| `participant_id` | Nullable pseudonymous ID (`FD-P-XXXXXX`) in Research Mode; null in practice mode. |
| `consent_confirmed` | Boolean confirming study-team checkbox (*"Study team confirms valid consent/assent and ethics approval"*). |
| `study_arm` | `control`, `intervention`, `pilot`, or `practice`. |
| `visit` | `baseline`, `followup`, or `practice`. |
| `protocol_version` | `FD-PROTO-0.1-DRAFT`. |
| `game_version` | `2.0.0`. |
| `seed` | Single `Int64` RNG seed per session for reproducible spawning, rule switches, sway, and prompts. |
| `difficulty_mode` / `locked_difficulty` | `adaptive` (`Staircase`) or `fixed` (locked `1.0–10.0`). |
| `device_model` / `android_api_level` / `display_refresh_rate_hz` | Hardware timing context for research exports. |

### Separate Performance Measures (Never Combined)
| Field | Unit / Range | Definition |
|---|---|---|
| `hit_rate` | `0.0–1.0` | `(targetHits + tapHits) / totalTargets` (null if `totalTargets == 0`). |
| `omission_rate` | `0.0–1.0` | `(targetOmissions + tapOmissions) / totalTargets`. |
| `commission_rate` | `0.0–1.0` | `nonTargetContacts / (nonTargetContacts + nonTargetAvoids)`. |
| `d_prime` | z-diff (unclamped) | Log-linear corrected `z((H+0.5)/(T+1)) - z((FA+0.5)/(NT+1))` via `ResearchMetrics.dPrimeAndC` (no `0.01/0.99` clamp). |
| `criterion_c` | z-bias (unclamped) | Response criterion `-0.5 * (z(H_adj) + z(FA_adj))`. |
| `tap_rt_n`, `tap_rt_mean_ms`, `tap_rt_median_ms`, `tap_rt_sd_ms`, `tap_rt_cv` | count / ms / ratio | Computed strictly from unclamped `TAP_RESPONSE` (`tap_go`) reaction times using **sample SD (`n - 1`)**. |
| `ex_gaussian_mu`, `ex_gaussian_sigma`, `ex_gaussian_tau` | ms | Method-of-moments descriptive fit; **only computed when `n >= 30` and skewness > 0**. |
| `interception_latency_mean_ms`, `interception_latency_median_ms` | ms | Time from target lane/window entry to vehicle contact. **Distinct from tap-prompt reaction time.** |
| `block_hit_rates` | `0.0–1.0` list | Hit rate per 60-second block (null if a block has 0 targets). |
| `vigilance_decrement_slope` | rate/block | OLS slope across non-null 60-second block hit rates (`ResearchMetrics.blockSlope`). |
| `hit_rate_with_distractor` / `hit_rate_without_distractor` | `0.0–1.0` | Target hit rate comparing periods with vs without an active distractor entity on screen. |
| `premature_taps` | count | Taps occurring while no tap prompt was active. |
| `frame_drops` | count | Frames with raw gap > 25 ms (physics dt remains clamped to 0.05 s separately). |
| `pauses` | count | Count of `PAUSE` events during the session. |
| `focus_points_cosmetic` | points (game only) | Additive-only cosmetic **Focus Points** for hits/streaks. Never subtracted; never feeds metrics or `Staircase`. |

---

## 3. Adaptive Difficulty (`ResearchCore.kt` → `Staircase`)

- Evaluates every **20 resolved target/non-target trials** (not time-based).
- Steps by `±0.1` within `[1.0, 10.0]` (`lockedLevel` locks difficulty completely for fixed protocols).
- Logs every level change as a `DIFFICULTY` event.

---

## 4. Audit Log (`audit_log` table)

Schema: `audit_log(row_id, ts, action, detail)` — tracks local research consent, session starts, and file exports.
