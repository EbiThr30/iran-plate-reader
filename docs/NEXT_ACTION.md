# NEXT_ACTION — frozen V1
Use [V1_MASTER_PROMPT](V1_MASTER_PROMPT.md); develop on claude/complete.
Owner authorizes final tested merge/fast-forward to main, not direct pre-test edits.

## Verified baseline
- 91d7c7f: 214 host + 25 emulator, Lint and APK green.
- 03e45bd: 214 host + 37 Python, Lint green.
- bcd030f: 214 host + 27 emulator, 20 verified PNGs, Lint and APK green.
- Kilo f44da25 reviewed against common base e200205; no blanket merge. Existing
  mappers/streaming supersede older patches; use compatible synthetic regressions only.

## V1 queue
- P1 branch build/test and APK; stage each verified step.
- P2 actual UI audit: compact navigation, insets, count loading and IME screenshots.
- P3 paired full-frame outline for both inputs; atomic stale-review/selection checks;
  proof of quality ranking and true passage tolerance still pending.
- P4 synthetic review/export flow; P5 emulator, permission, schema checks.
- P6 controlled evaluation only after license/data clearance; actual metrics NOT MEASURED.
- P7 [PHONE_TEST](PHONE_TEST.md), final report and tested integration.

## Deferred / out of V1 scope
RTSP/network cameras, GPS, accounts/app lock expansion, vehicle detection/classification,
automatic violation/enforcement, watchlists, server/police sync, auto-send.
Existing lock code is parked, not a V1 claim.

Owner: exact model/data rights clearance, authorized staged nonidentifying test material
and physical phone tests. Real accuracy/latency/RAM/long-video acceptance NOT MEASURED.
