# NEXT_ACTION — frozen V1
Branch claude/complete; commit each tested step; never push main or force.
Baseline ea18ef0, CI 52633841677: 218 unit +29 emulator +37 Python,
Lint/build and 20 verified screenshots green.

## Remaining gates
- G1: installer hash/private storage/status already works; add metadata sanity
  test safely; LICENSE_DECISION PENDING; no weights or release activation.
- G2: geometry tracking exists; quality score/voting/tolerance synthetic tests pending.
- G3: full-frame paired overlay works; normalized bbox/Room migration/reopen pending.
- G4: precomputed metric tools green; shared preprocessing/eval contract pending;
  real accuracy and condition metrics NOT MEASURED.
- G5: 10-minute 6000-frame blank decode and fake-outcome E2E green on emulator;
  crash recovery, camera configuration and timing/RAM measurements pending.
- No new videos, plate images, credentials, weights, secrets in Git.

## Deferred / out of scope
Network cameras, GPS, accounts/lock expansion, vehicle detection/classification,
automated violation/enforcement/watchlists, server/police synchronization, auto-send.
Owner: exact model/data rights, controlled authorized test plan, physical phone results.
