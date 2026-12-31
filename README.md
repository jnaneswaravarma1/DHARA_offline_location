# DHARA offline-location R&D

From the brief "DHARA offline location: what a phone number can and cannot do" (25 Dec 2026).

## Status of all 6 tasks — read this first

| Task | Code | Real-world "done when" from the brief | Status |
|---|---|---|---|
| 1. Read cell towers | `celltowertest/MainActivity.kt` | Screen shows cell+neighbours, data off, on 3 phones | **1 of 3 phones tested** (vivo V2307, 28 Dec — see `TEST_LOG_TEMPLATE.md`). 2 more phones needed. |
| 2. Place a cell online | `rnd/Task2_OpenCellIdClient.kt` | Table of real vs estimated location, error in metres, 10 places | API key live, first real call made (30 Dec). Button now auto-captures your GPS lat/lon and logs it against OpenCellID's estimate — 0 of 10 site visits done yet (first cell tried had no record). |
| 3. Offline tower DB | `rnd/Task3_OfflineTowerDb.kt` | Works in aeroplane mode; DB size for one state known | Loader code ready. Ships with **3 fake rows only** (`assets/sample_tower_db.csv`) for wiring/testing the loader — NOT a real database. Real snapshot must be downloaded from opencellid.org and swapped in. |
| 4. Best-source location service | `rnd/Task4_BestSourceLocationService.kt` | SOS flow shows a location in all 3 cases, each labelled | Code ready, returns labelled GPS/cell/last-known result. Not yet wired into an actual SOS flow (that flow doesn't exist in this repo yet). |
| 5. SMS fallback | `rnd/Task5_SmsFallbackSender.kt` | SOS with data off still delivers SMS, in a test | Code ready, not sent on a real device yet. **Brief's own flag stands: Google Play's SMS-permission rules must be cleared before this can ship** — raise with mentor. |
| 6. Battery and timing | `rnd/Task6_BatteryTimingLogger.kt` | First-fix time + battery/hour, recorded on 3 phones | Measurement harness ready. No numbers recorded yet — needs real devices over real time. |

**None of the "done when" criteria above are met yet** — they all need a physical phone, a SIM, a real place, or real elapsed time, which only testing on actual hardware can produce. What's pushed here is working code to run those tests with, not the test results themselves. Don't report any task as finished to the mentor until you've actually run it and filled in real numbers.

## Quick start for Tasks 1-6
All 6 tasks are now on **one screen** — `celltowertest/MainActivity.kt`, the app's normal launcher screen. Just open the app from the phone's app icon; no Android Studio or adb needed day-to-day. See each `Task*.kt` file's doc comment for exactly what each button does and doesn't do yet.

(`RndTestActivity` still exists with the same Tasks 2-6 buttons, reachable via `adb shell am start -n com.dhara.celltowertest/com.dhara.rnd.RndTestActivity`, kept only as a backup — it is not needed anymore.)

---

## Task 1 detail: Read cell towers (offline)

## What this app does
A single-screen Android test app that reads the **serving cell + neighbour cells**
using `TelephonyManager` — with **no internet, no GPS** — and shows:
- Network type (GSM / LTE / WCDMA / NR)
- MCC, MNC (operator)
- LAC / TAC (area code)
- CID (cell id)
- Signal strength (dBm / ASU)

This is step 1 of 6 in the offline-location R&D. It does NOT place the cell on a
map (that's Task 2 — OpenCellID) and does NOT need any API key.

## Setup (tomorrow, in the new repo)
1. Create a new empty Android Studio project (Kotlin, min SDK 23+ recommended, 26+ is safer for `getAllCellInfo()` behaviour).
2. Copy this `app/` folder's contents into your project's `app/` folder (merge `AndroidManifest.xml` and `build.gradle.kts` by hand if your template already has one).
3. Sync Gradle, run on a real device (emulators usually fake or omit cell info).

## How to test — "Done when" (from the brief)
> A test screen shows the current cell and neighbours with data off, on 3 phones.

1. Install on phone, grant Location permission when asked (required by Android for cell info since Android 10 — this is an OS restriction, not a DHARA choice).
2. Turn mobile data OFF (keep airplane mode OFF — you still need the SIM registered to a tower).
3. Tap "Read Cell Info".
4. Confirm you see at least the **serving cell** with non-zero MCC/MNC/LAC/CID.
5. Repeat on 3 different phones (ideally different brands/Android versions) and note:
   - Did it work with data off? (should be yes — reading cell info needs no data)
   - Network type seen (GSM/LTE/NR)
   - Any phone where it returned nothing — note the exact model + Android version

## Known platform limits (from the brief — expected, not bugs)
- **iPhone cannot do this at all** — iOS does not expose raw cell id to apps. This task is Android-only.
- Some dual-SIM phones only report info for the active data SIM.
- A few OEMs (notably some Xiaomi/MIUI builds) restrict `getAllCellInfo()` unless "Phone" permission is also granted — if a phone returns an empty list, check `READ_PHONE_STATE` was granted too.

## Files in this folder
- `app/src/main/java/com/dhara/celltowertest/MainActivity.kt` — all the logic, one file
- `app/src/main/res/layout/activity_main.xml` — simple UI: one button, one scrollable text view
- `app/src/main/AndroidManifest.xml` — permissions
- `app/build.gradle.kts` — module config

## Open questions from the brief, still unresolved
These are the mentor's/team's calls, not something this repo decides:
- Which tower database (OpenCellID vs another) — and its commercial licence
- Accuracy target (e.g. "within 1 km offline in a town is acceptable")
- Whether SMS fallback ships in v1, given Play Store SMS-permission rules
- How often to poll location (after the Task 6 battery test)
- iPhone gap accepted as GPS + last-known only?
- Who owns the native Android cell-tower work — you, Sindhu, or Sai Shrin?
