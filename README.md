# Iranian Plate Reader (Android)

Persian RTL, on-device, offline-first Android app that extracts Iranian license plates from user-selected video files. Output: CSV (UTF-8 BOM) / XLSX plus best plate crops and best vehicle frames. Human review and correction are part of the workflow.

**Spec basis: v1.0 + v1.1 overrides.** v1.0 is the original Persian requirements document (`../Iranian_Plate_Reader_Engineering_Handoff_FA.docx`); [docs/SPEC_v1.1.md](docs/SPEC_v1.1.md) overrides it wherever they conflict.

## Out of scope
Fines or enforcement decisions, face recognition, blacklists/whitelists, cloud processing, RTSP / multi-camera.

## Status
Phase P0 (repo structure + docs + build) — steps 0.1–0.3 done, awaiting approval of proposed versions. See [PROJECT_STATUS.md](PROJECT_STATUS.md), [ROADMAP.md](ROADMAP.md), [TASKS.md](TASKS.md).

## Build
Not available yet. The build is created in P0 step 0.4 after the version proposal is approved.

## Rules in short
No plate text, images or private URIs in logs. No secrets in the repo (use `.env.example`). Never fabricate a plate reading; low confidence goes to the review queue. Two Tracks are never merged just because OCR strings match.
