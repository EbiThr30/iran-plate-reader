# Iranian Plate Reader (Android)

Persian RTL, on-device, offline-first Android app planned to extract Iranian license plates from user-selected video files or the phone's live camera. Planned output includes CSV (UTF-8 BOM) / XLSX and best images, plus a manually saved/shared batch ZIP of text and vehicle images. An officer reviews and decides violations.

**Spec basis:** v1.0, [v1.1](docs/SPEC_v1.1.md) and the later [v1.2 scope overrides](docs/SPEC_v1.2.md).
The current user-requested phase plan and approval gates supersede conflicting
older phase numbering and sequencing; see [ROADMAP.md](ROADMAP.md).

## Out of scope
The officer decides violations; automated violation decisions are not in scope.
Face recognition and cloud-dependent processing remain out of scope. External
RTSP/multi-camera and PC support are deferred; details of vehicle-list and server
integrations remain undecided.

## Status
Phase P0 is complete; P1 is in progress with a Persian RTL demo and theme settings. P2 has initial file decoding controls, sampled preview, and an opt-in live camera preview; these remain untested on Android. P3 has dataset validation/splitting tooling. Live recognition and export are not implemented. Recent scope changes and unresolved details are in [docs/SPEC_v1.2.md](docs/SPEC_v1.2.md). Target devices remain undecided; `applicationId` is the temporary `com.example.iranplatereader` and must change before P12. See [PROJECT_STATUS.md](PROJECT_STATUS.md), [ROADMAP.md](ROADMAP.md), [TASKS.md](TASKS.md), [TEST_REPORT.md](TEST_REPORT.md).

## Build
Prerequisites: JDK 17 and Android SDK packages `platforms/android-37.1` and
`build-tools/36.0.0`. From PowerShell on Windows, set `JAVA_HOME` and
`ANDROID_HOME` to the paths installed on your machine:

```powershell
$env:JAVA_HOME = 'C:\Path\To\jdk-17'
$env:ANDROID_HOME = 'C:\Path\To\Android\Sdk'
.\gradlew.bat :app:assembleDebug
```

The configured Gradle modules are `:app` and the initially empty `:core:model`;
other planned module directories are placeholders. The Android SDK location is
machine-specific; do not commit `local.properties`.
No separate Kotlin CLI setup is needed: the Gradle wrapper resolves the pinned Kotlin Gradle and Compose compiler plugins. The optional GitHub Action `fwilhe2/setup-kotlin` installs standalone `kotlinc`, which this Gradle Android build does not use.
For the agent onboarding order, phase gates, full verification command, and engineering guardrails, see [docs/DEVELOPMENT_GUIDE.md](docs/DEVELOPMENT_GUIDE.md).

## Rules in short
No plate text, images or private URIs in logs. No secrets in the repo (use `.env.example`). Never fabricate a plate reading; low confidence goes to the review queue. Two Tracks are never merged just because OCR strings match.

## Local coding-agent prompts
Ollama-compatible prompt packs and phase runners are available in
[`tools/local-agent/`](tools/local-agent/README.md). They run one roadmap phase at
a time and preserve the required phase gates.
