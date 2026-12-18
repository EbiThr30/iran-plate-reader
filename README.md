# Iranian Plate Reader (Android)

Persian RTL, on-device, offline-first Android app that extracts Iranian license plates from user-selected video files. Output: CSV (UTF-8 BOM) / XLSX plus best plate crops and best vehicle frames. Human review and correction are part of the workflow.

**Spec basis: v1.0 + v1.1 overrides.** [docs/SPEC_v1.1.md](docs/SPEC_v1.1.md) is the repository's source of truth; v1.0 applies only where it does not conflict.

## Out of scope
Fines or enforcement decisions, face recognition, blacklists/whitelists, cloud processing, RTSP / multi-camera.

## Status
Phase P0 (repo structure + docs + build) — step 0.4 in progress. Approved versions and ADRs are recorded in `docs/adr/`. Target devices remain undecided; `applicationId` is the temporary `com.example.iranplatereader` and must change before P12. See [PROJECT_STATUS.md](PROJECT_STATUS.md), [ROADMAP.md](ROADMAP.md), [TASKS.md](TASKS.md).

## Build
From PowerShell on Windows (set the two variables for this process only):

```powershell
$env:JAVA_HOME = 'C:\Users\EbiThr\tools\temurin-17\PFiles64\Eclipse Adoptium\jdk-17.0.21.10002-hotspot'
$env:ANDROID_HOME = 'C:\Users\EbiThr\tools\android-sdk'
.\gradlew.bat :app:assembleDebug
```

The Android SDK location is machine-specific; do not commit `local.properties`.

## Rules in short
No plate text, images or private URIs in logs. No secrets in the repo (use `.env.example`). Never fabricate a plate reading; low confidence goes to the review queue. Two Tracks are never merged just because OCR strings match.
