# Task 1 test log — fill one row per phone/condition

Per the brief's test matrix: data on/off, GPS on/off, airplane mode, city/town/highway, phone tier, 2G-only area.

| Date | Phone model | Android ver | Data | GPS | Airplane mode | Location | Cells returned? | Network type | Notes |
|---|---|---|---|---|---|---|---|---|---|
| 28 Dec 2026 | vivo V2307 | 15 (API 35) | OFF | OFF | OFF | Hyderabad (home) | Yes, 13 cells | LTE | Serving cell (Cell #1) had real MCC/MNC 404/07, TAC 24117, CID 11327243. 12 neighbour cells returned "unknown" IDs with signal only — normal Android behaviour, not a bug. |
| | | | ON | OFF | OFF | | | | |
| | | | OFF | OFF | ON | | | | |

"Done when" (from brief): a test screen shows the current cell and neighbours with data off, on 3 phones. **1 of 3 phones done** (above). Phones 2 and 3 pending — only one phone available to the developer; team coordination needed for the other two (see mentor-log).
