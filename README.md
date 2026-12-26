# DHARA R&D — Task 1: Read cell towers (offline)

From the brief "DHARA offline location: what a phone number can and cannot do" (25 Dec 2026).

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

## Next (don't start yet — separate task)
Task 2 needs an OpenCellID account/API key — confirmed as a blocker to ask the mentor about before moving on.
