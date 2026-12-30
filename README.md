# Iranian Plate Reader (Android)

The current Debug candidate is an offline Android app for local video decoding,
explicit camera preview, and manual review/export tests with synthetic fixtures.
The model is deliberately inactive: [LICENSE_DECISION.md](docs/LICENSE_DECISION.md)
is PENDING and enforced before artifact access or initialization.
A successful build or synthetic workflow does not establish real recognition.
See [FEATURE_AUDIT.md](docs/FEATURE_AUDIT.md) and
[PHONE_TEST.md](docs/PHONE_TEST.md) for verified evidence and remaining gates.

## آزمایش روی گوشی

۱. از گزارش تست‌ شده در [FEATURE_AUDIT](docs/FEATURE_AUDIT.md)، بستهٔ
emulator-verified-debug-apk را دریافت و از حالت فشرده خارج کنید.
نسخهٔ آزمایشی برای Android 10 به بالا است.
هنگام نصب مجدد، تفاوت امضای نسخه‌های آزمایشی ممکن است مانع به‌روزرسانی شود.
قبل از حذف هر نسخه، از اطلاعات مورد نیاز خروجی بگیرید.

۲. مدل واقعی داخل APK نیست. بدون مدل، پیش‌نمایش و رمزگشایی فعال است.
فعال‌سازی یا توزیع مدل تنها پس از مستند شدن مجوز دقیق وزن، دادهٔ آموزش و
آزمون مستقل روی دادهٔ مجاز انجام می‌شود. در حال حاضر تشخیص واقعی تأیید نشده است.
تا زمانی که وضعیت PENDING است، نصب و اجرای مدل مسدود است.
وضعیت مجوز و مدل را در «مدیریت مدل» ببینید.

۳. طبق [راهنمای آزمون گوشی](docs/PHONE_TEST.md)، تنها با فیلم ساختگی بدون
شناسه یا پیش‌نمایش یک صحنهٔ خالی کنترل‌شده آزمایش کنید. مدل فعال نیست و
هیچ خوانش واقعی تولید نمی‌شود.

## Data handling and limits

- No remote inference, GPS collection, background collection or automatic
  sharing. No model weights are in the default APK or Git. The current
  decision blocks picker/staging/runtime access to model artifacts.
- Existing local manual review has explicit pending/confirmed/rejected
  statuses. It does not create results from blank decoder-only fixtures.
  Synthetic instrumented tests verify the local evidence/review/export path.
- Export requires explicitly selected, human-approved records with complete
  evidence. CSV and XLSX are tables; ZIP includes paired images and a workbook.
  The destination is explicitly selected through Android's file picker. Treat
  exports as sensitive; the app does not send them automatically.
- Automated checks do not substitute for physical-device acceptance.
  Decoder latency is not model inference latency. Actual recognition,
  phone RAM and full interrupted-session recovery are NOT MEASURED.

## Synthetic validation
Run `python tools/video_inspector/synthetic_clips.py <new-output-folder>` with
FFmpeg/FFprobe installed. Six silent abstract clips check media decoding; they
contain no real plate identifiers, street footage, OCR truths or model weights.
The checked-in test-only fixtures are not part of the production APK.
See [phase 3 validation](docs/PHASE3_VALIDATION.md). Android emulator tests are
distinct from build/host tests; physical-device acceptance is still required.

## Out of scope
Automatic violation detection, fines or other legal decisions, blacklists, face
recognition, mandatory cloud processing and network/multiple cameras are out
of scope. Violation type and address are manual operator inputs.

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
foundations. Do not commit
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
