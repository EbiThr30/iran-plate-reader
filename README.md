# Iranian Plate Reader (Android)

Persian RTL, on-device, offline-first Android demo planned to process
user-selected video into human-reviewed plate results and CSV/XLSX with optional
images. Real plate recognition is not active.

**Current scope:** Android offline-first recognition from video and phone
camera, manual review and export. The 2026-12-20 user request supersedes the
older demo scope; see [scope register](docs/SCOPE_REGISTER.md).

## Out of scope
Automatic violation detection, fines or other legal decisions, blacklists, face
recognition, mandatory cloud processing and network/multiple cameras are out
of scope. Violation type and address are manual operator inputs.

## Status
The Persian RTL UI is a mock, and the video decoder, Room repositories and
CSV/XLSX writers are partial foundations rather than a connected demo workflow.
There is no validated real recognition model or enabled end-to-end UI export.
Device-test evidence is conflicting and needs a fresh run; see
[TEST_REPORT.md](TEST_REPORT.md). The model gate remains NO-GO without
authorized data, cleared weights and validation.
The two sources are not yet connected to a real recognition pipeline.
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
and `:feature:review`. OCR and fusion contain draft, independently tested
foundations. These are not an integrated recognition or export pipeline. Do not commit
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
