# FocusDrive — Privacy Policy Template (Offline-First)

> **Template Notice:** Customize bracketed placeholders (`[Organization Name]`, `[Contact Email]`, `[Effective Date]`) and obtain legal/IRB review before publishing to Google Play or distributing in a human-subjects research study.

**Effective Date:** `[Effective Date]`  
**Developer / Controller:** `[Organization Name]`  
**Contact:** `[Contact Email]`

---

## 1. Core Privacy Principle: Local-First & Offline
FocusDrive operates completely offline without requiring user accounts, cloud servers, or internet access for core functionality.

- **No Cloud Telemetry or Advertising:** No advertising SDKs, analytics trackers, crash-reporting beacons, or automatic cloud uploads.
- **No Unencrypted Cloud Backups:** Android Auto Backup and device-to-device unencrypted extraction are disabled (`android:allowBackup="false"` and `res/xml/data_extraction_rules.xml`, excluding `database` and `sharedpref` from both `cloud-backup` and `device-transfer`).

## 2. Data Stored Locally on Your Device
All records remain strictly inside the app's private sandbox using a local Room (SQLite) database (`focusdrive_room.db`, version `2`) and `SharedPreferences`:

| Category | Examples | Storage Location |
|---|---|---|
| **Profile & Preferences** | Display label, sensitivity, steering mode, accessibility toggles, optional reminder toggle | Private `SharedPreferences` |
| **Session & Event Data** | Session summaries + metadata (`participant_id` nullable, `seed`, `device_model`, `android_api_level`, `display_refresh_rate_hz`), monotonic raw events (`t_ns`, `type`, `id`, `kind`, `rt_ms`, `value`) | Local Room DB (`sessions`, `events`, `wm_summaries`) |
| **Everyday Functioning Data** | Tasks, subtasks, resume cues, routines, focus timer logs, self-logged interruptions | Local Room DB (`tasks`, `routines`, `focus_logs`) |
| **Isolated Research Data (Opt-In)** | Anonymous participant code (`FD-P-XXXXXX`), protocol version (`FD-PROTO-0.1-DRAFT`), consent confirmation flag, local audit trail | Local Room DB (`consents`, `audit_log`) |

## 3. Permissions Used
- **`VIBRATE`** — optional haptic feedback.
- **`POST_NOTIFICATIONS`** (Android 13+, optional) — requested only if you enable opt-in gentle daily reminders via WorkManager.
- **Motion Sensors (`TYPE_ROTATION_VECTOR`, fallback `ACCELEROMETER` + `MAGNETIC_FIELD`)** — read strictly in memory during active gameplay. Raw sensor streams are not stored or transmitted.

## 4. Research Mode & Informed Consent
Research Mode is placed behind **Settings → Research Mode** and gated by a mandatory confirmation checkbox: *"Study team confirms valid consent/assent and ethics approval"*.

- Pseudonymous participant codes (`FD-P-XXXXXX`) avoid names, emails, or advertising IDs.
- All CSV/JSON research exports use Android **`FileProvider`** file attachments (`cacheDir/exports/`) via the Share Sheet — never inline `Intent.EXTRA_TEXT` — and only occur when manually triggered.
- Consent, export, and session events are recorded locally in `audit_log(ts, action, detail)`.

## 5. Data Retention, Export & Deletion
- Use **Progress** or **Research Mode** to export records manually as CSV/JSON files.
- Uninstalling the app or clearing App Storage in Android Settings permanently deletes all local Room databases, preferences, and logs.

## 6. Scientific Disclaimer
These are in-game performance measures. They do not diagnose or treat ADHD.
