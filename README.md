# Iranian Plate Reader (Android)

Persian RTL, on-device, offline-first Android app that extracts Iranian license plates from user-selected video files. Output: CSV (UTF-8 BOM) / XLSX plus best plate crops and best vehicle frames. Human review and correction are part of the workflow.

**Spec basis: v1.0 + v1.1 overrides.** [docs/SPEC_v1.1.md](docs/SPEC_v1.1.md) is the repository's source of truth; v1.0 applies only where it does not conflict.

## Out of scope
Fines or enforcement decisions, face recognition, blacklists/whitelists, cloud processing, RTSP / multi-camera.

## Status
Phase P0 (repo structure + docs + build) is complete. The app compiles against API 37 minor 1 to meet Compose 1.13.1 metadata requirements; `targetSdk=37` and the approved tool/dependency versions are unchanged. P1 has not started and awaits approval. Target devices remain undecided; `applicationId` is the temporary `com.example.iranplatereader` and must change before P12. See [PROJECT_STATUS.md](PROJECT_STATUS.md), [ROADMAP.md](ROADMAP.md), [TASKS.md](TASKS.md), [TEST_REPORT.md](TEST_REPORT.md).

## Build
Prerequisites: JDK 17 and Android SDK packages `platforms/android-37.1` and
`build-tools/36.0.0`. From PowerShell on Windows, set `JAVA_HOME` and
`ANDROID_HOME` to the paths installed on your machine:

```powershell
$env:JAVA_HOME = 'C:\Path\To\jdk-17'
$env:ANDROID_HOME = 'C:\Path\To\Android\Sdk'
.\gradlew.bat :app:assembleDebug
```

The Android SDK location is machine-specific; do not commit `local.properties`.
No separate Kotlin CLI setup is needed: the Gradle wrapper resolves the pinned Kotlin Gradle and Compose compiler plugins. The optional GitHub Action `fwilhe2/setup-kotlin` installs standalone `kotlinc`, which this Gradle Android build does not use.
For the agent onboarding order, phase gates, full verification command, and engineering guardrails, see [docs/DEVELOPMENT_GUIDE.md](docs/DEVELOPMENT_GUIDE.md).

## Rules in short
No plate text, images or private URIs in logs. No secrets in the repo (use `.env.example`). Never fabricate a plate reading; low confidence goes to the review queue. Two Tracks are never merged just because OCR strings match.

## Local coding-agent prompts
Ollama-compatible prompt packs and phase runners are available in
[`tools/local-agent/`](tools/local-agent/README.md). They run one roadmap phase at
a time and preserve the required phase gates.
