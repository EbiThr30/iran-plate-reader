# NEXT_ACTION — frozen V1
Branch claude/complete; tested stages only; never push main or force.
aa58858 CI 52718278438: 234 unit +31 emulator +41 Python,
Lint/build, 20 verified PNGs; 6000-frame synthetic decode/recreate green.
94385da CI 52721237227: 245 unit +31 emulator +46 Python, APK/Lint green.

7d9eafb: 255 unit green; 37/38 emulator, catalog test fix in 16c73b3.
UI/UX and SAF grant cleanup staged, verify actual new candidate.

## Remaining gates
- G1: pinned tensor metadata checks tested; license/data rights PENDING;
  no model download, activation or release; actual recognition NOT MEASURED.
- G2: bounded evidence quality and existing passage tests green; actual OCR,
  multi-frame voting, field recall and accuracy NOT MEASURED.
- G3: normalized bbox, v6→v8 migration, disk reopen and paired ZIP green;
  actual process death NOT MEASURED.
- G4: precomputed synthetic metrics; no actual preprocessing/model eval.
- G5: decoder-only 2.05 ms/frame, sampled 78,279 KiB PSS on emulator;
  durable recognition session recovery and physical device budget unmeasured.
- R10 explicit human-review file integrity; R17 dashboard refresh;
  R19 bounded/cancel-safe local export; R08 decode-only restored checkpoint;
  R18 bounded accessible image viewer; exact CI pending.
- No new videos, plate images, credentials, weights or secrets in Git.

## Deferred / out of scope
Network cameras, GPS, accounts/lock expansion, vehicle detection/classification,
automated enforcement/watchlists, server/police synchronization, auto-send.
Owner: exact model/data rights, controlled authorized test plan, physical phone results.
