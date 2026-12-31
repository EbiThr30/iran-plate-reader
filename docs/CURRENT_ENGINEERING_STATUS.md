# Current engineering status — 2026-12-31

**Scope:** offline, model-blocked Android V1 engineering candidate for explicit local input/preview and manual local review. Not a production release or verified recognizer. The [earlier engineering handoff](https://github.com/EbiThr30/iran-plate-reader/blob/21436426c7e5d3e34cca7021b0e060a3e9d55e31/docs/CURRENT_ENGINEERING_STATUS.md) remains in Git history; this page supersedes its dated status assertions.

## Verified exact main and artifacts

| Evidence | Observed result |
|---|---|
| Main source | `21436426c7e5d3e34cca7021b0e060a3e9d55e31` (PR #16; [worktree inventory](WORKTREE_REFERENCE_INVENTORY.md)). Local Git tree `75854a1d9c413c0c244c69ae0e286fd97ff4d540`: zero mode-160000 entries. |
| [Exact main CI #155](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52868437258) | All four jobs passed: 273 JVM unit (0 skipped/failures/errors), 58 Python (20 + 32 + 6 license audit), 45 actual nonidentifying synthetic Emulator tests, 24 screenshots, build/schema/Lint. |
| [Emulator-verified debug APK #155](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52868437258/artifacts/18290810177) | Raw APK SHA-256 `c04e7e3fbf8c49fc342a585e50ef4a4b4b7c6d02fe13ce91aea04cc90d3699e5`, identical in host and emulator logs. Restricted test binary, not a release. |
| [24 screenshot artifacts](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52868437258/artifacts/18290576636) | CI recorded 24 actual captures; this documentation reconciliation did not independently review their visual contents or download the APK bytes. |
| Previous V4/V5 and audit | [#112](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52821960144), [#120](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52826610723), [PR #15](https://github.com/EbiThr30/iran-plate-reader/pull/15) are historical successful checkpoints. Do not re-merge archived branches or reuse their APK hashes as current. |

### Decoder-only measurements

#155 logged 6,000 delivered frames (300 replayed, 5,700 resumed),
25,489.010214 ms elapsed, 4.248168369 ms/media frame, sampled PSS peak
75,473 KiB (62 samples). These are emulator measurements for a uniform
10-minute nonidentifying clip. They do not measure actual inference,
physical-phone memory, or actual process-death recovery.

## What remains open

- [PHONE_TEST.md](PHONE_TEST.md): physical device full A–J acceptance, older supported Android 10 device where available, actual process-death recovery, local document-provider behavior and measured physical RAM are NOT MEASURED. Limited user preview feedback is not full acceptance.
- [LICENSE_DECISION.md](LICENSE_DECISION.md): owner risk acceptance is SIGNED (personal/non-commercial documentary decision); upstream model/data rights are NOT VERIFIED. Technical runtime and acquisition gates remain BLOCKED; Release inference remains gated. Metadata scan is not rights clearance. Real inference/accuracy/latency remain NOT MEASURED.
- No new model activation, identity capture or matching, background or GPS collection, external/network cameras, automatic enforcement, or server sending. Existing manual local UI safeguards and restricted preview scope remain unchanged.
- Any future bounded work starts from verified current main in an independent branch. A documentation or host-only rebuild is not another emulator acceptance. Preserve the exact #155 tested binary for phone checks.
