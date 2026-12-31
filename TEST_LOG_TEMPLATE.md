# Task 1 test log — fill one row per phone/condition

Per the brief's test matrix: data on/off, GPS on/off, airplane mode, city/town/highway, phone tier, 2G-only area.

| Date | Phone model | Android ver | Data | GPS | Airplane mode | Location | Cells returned? | Network type | Notes |
|---|---|---|---|---|---|---|---|---|---|
| 28 Dec 2026 | vivo V2307 | 15 (API 35) | OFF | OFF | OFF | Hyderabad (home) | Yes, 13 cells | LTE | Serving cell (Cell #1) had real MCC/MNC 404/07, TAC 24117, CID 11327243. 12 neighbour cells returned "unknown" IDs with signal only — normal Android behaviour, not a bug. |
| | | | ON | OFF | OFF | | | | |
| | | | OFF | OFF | ON | | | | |

"Done when" (from brief): a test screen shows the current cell and neighbours with data off, on 3 phones. **1 of 3 phones done** (above). Phones 2 and 3 pending — only one phone available to the developer; team coordination needed for the other two (see mentor-log).

---

# Task 2 test log — OpenCellID lookups (fill one row per attempt)

| Date | Phone model | Location (real) | Cell tried | OpenCellID result | Distance from real spot | Notes |
|---|---|---|---|---|---|---|
| 30 Dec 2026 | vivo V2307 | Hyderabad (home) | Serving cell (MCC/MNC 404/07) | No record found | n/a | API key + network path confirmed working end-to-end (8 requests logged on OpenCellID account for the day). This specific cell is not yet in OpenCellID's crowdsourced database — common for less-mapped areas. Not a bug; a real data-coverage gap. |
| 31 Dec 2026 | vivo V2307 | A location in Andhra Pradesh, GPS-captured (new auto-capture flow — see below) | Serving cell at this location | No record found | n/a | First test of the new auto-GPS-capture flow: app got the phone's real GPS lat/lng automatically, with no manual typing, then queried OpenCellID, which had no record for this cell either. Confirms the auto-capture pipeline (GPS to OpenCellID to CSV log on the phone) works end-to-end; still need one location where OpenCellID has an existing record to get a real error-in-metres number. Exact GPS coordinates are kept only in task2_accuracy_log.csv on the phone itself, not published here, as a privacy precaution now that this repo is public. |

"Done when" (from brief): a table of real vs estimated location, error in metres, across 10 physical site visits. **0 of 10 done** — 2 attempts so far, both "no record found" for that specific cell; need to keep trying from different locations/cells until we get a hit to measure against, or contribute a cell ourselves over time.
