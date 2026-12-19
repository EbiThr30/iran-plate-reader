# Iranian Plate Reader (Android)

Persian RTL, on-device, offline-first Android demo planned to process
user-selected video into human-reviewed plate results and CSV/XLSX with optional
images. Real plate recognition is not active.

**Current scope:** [SPEC v1.1](docs/SPEC_v1.1.md) and the current master demo
request. Later [v1.2 additions](docs/SPEC_v1.2.md) are retained but must be
parked; see [scope register](docs/SCOPE_REGISTER.md).

## Out of scope
Violations, fines, GPS, blacklists, face recognition, live-camera processing and
cloud processing are outside the current demo scope. Some older camera,
violation/batch and Model Manager UI remains visible until parking is completed;
its presence does not make it part of the current scope.

## Status
The Persian RTL UI is a mock, and the video decoder, Room repositories and
CSV/XLSX writers are partial foundations rather than a connected demo workflow.
There is no validated real recognition model or enabled end-to-end UI export.
The installed emulator was not connected at the latest health check. The model
gate remains NO-GO without authorized data, cleared weights and validation.
`applicationId` remains a placeholder. Current work and verified results are in
[docs/PROGRESS.md](docs/PROGRESS.md), [docs/TRACEABILITY.md](docs/TRACEABILITY.md)
and [TEST_REPORT.md](TEST_REPORT.md).

## Build
Prerequisites: JDK 17 and Android SDK packages `platforms/android-37.1` and
`build-tools/36.0.0`. From PowerShell on Windows:

```powershell
. .\scripts\env.ps1
.\gradlew.bat :app:assembleDebug
```

Pass `-JavaHome` and `-AndroidHome` to the script for different local tool
locations. Configured modules are `:app`, `:core:model`, `:core:common`,
`:core:database`, `:core:media`, `:core:ocr`, `:core:fusion`, `:core:export`
and `:feature:review`. OCR contains a draft parser; fusion is an empty module.
These foundations are not an integrated recognition or export pipeline. Do not commit
`local.properties`.
No separate Kotlin CLI setup is needed: the Gradle wrapper resolves the pinned Kotlin Gradle and Compose compiler plugins. The optional GitHub Action `fwilhe2/setup-kotlin` installs standalone `kotlinc`, which this Gradle Android build does not use.
For build guidance and the current integration protocol, see
[docs/DEVELOPMENT_GUIDE.md](docs/DEVELOPMENT_GUIDE.md) and
[docs/AGENT_PROTOCOL.md](docs/AGENT_PROTOCOL.md).

## Rules in short
No plate text, images or private URIs in logs. No secrets in the repo (use `.env.example`). Never fabricate a plate reading; low confidence goes to the review queue. Two Tracks are never merged just because OCR strings match.

## Local coding-agent prompts
Older Ollama-compatible prompt packs and phase runners remain available in
[`tools/local-agent/`](tools/local-agent/README.md); the current protocol above
takes precedence where they differ.
