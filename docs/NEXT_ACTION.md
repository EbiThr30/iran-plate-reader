# NEXT_ACTION — frozen V1
Branch claude/complete; tested stages only; never push main or force.
Verified 5e1b8ef CI 52728671072: 256 unit +41 emulator +51 Python,
APK/Lint/schema/local-agent checks green; 20 actual PNGs verified.
APK is a model-free debug candidate, not an accepted recognizer.
Decoder-only blank clip: 6000 frames, 2.984 ms/frame, sampled 75300 KiB PSS.
See FEATURE_AUDIT.md for raw APK hash, links and exact evidence.

## Remaining gates
- G1: model artifact/data rights PENDING; picker/staging/runtime disabled
  before artifact access. No model download, activation or release.
- G2: existing bounded evidence score and synthetic tests green;
  actual recognition/accuracy and fast-pass acceptance NOT MEASURED.
- G3: normalized bbox, migration, disk reopen and paired ZIP green;
  actual process death NOT MEASURED.
- G4: aggregate diagnostics fixed synthetic fixtures; actual accuracy,
  including day/night and independent <3% target, NOT MEASURED.
- G5: physical phone inference/RAM and durable recognition-session recovery
  NOT MEASURED; decoder benchmark is not a recognition benchmark.
- UI/SAF/review/export integrity tested with empty/synthetic fixtures;
  physical camera and phone workflow not verified.
- No new real videos, plate images, credentials, weights or secrets in Git.

## Deferred / out of scope
Network cameras, GPS, accounts/lock expansion, vehicle detection/classification,
automated enforcement/watchlists, server/police synchronization, auto-send.
Owner: exact model/data rights, controlled authorized test plan, phone results.
