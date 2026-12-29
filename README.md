# Iranian Plate Reader (Android)

The Debug build supports an opt-in, on-device Iranian plate experiment.
It uses one YOLOv8 model for both plate boxes and glyphs, via ONNX Runtime
Android. CameraX and decoded video share PlateProcessor. They do not use
the vehicle-first RecognitionPipeline or the old stub ViewModels. The current
model has no vehicle class. A stored frame shows the scene, not a cropped or
classified vehicle.

## آزمایش روی گوشی

۱. از بخش Actions شاخهٔ main فایل app-debug-apk را
دریافت و از حالت فشرده خارج کنید. نسخهٔ آزمایشی برای Android 10 به بالا است.
هنگام نصب مجدد، تفاوت امضای نسخه‌های آزمایشی ممکن است مانع به‌روزرسانی شود.
قبل از حذف هر نسخه، از اطلاعات مورد نیاز خروجی بگیرید.

۲. مدل واقعی داخل APK نیست. بدون مدل، پیش‌نمایش و رمزگشایی فعال است.
فعال‌سازی یا توزیع مدل تنها پس از مستند شدن مجوز دقیق وزن، دادهٔ آموزش و
آزمون مستقل روی دادهٔ مجاز انجام می‌شود. در حال حاضر تشخیص واقعی تأیید نشده است.
وضعیت فایل و هش محلی را در «مدیریت مدل» ببینید.

۳. با یک ویدئوی مجاز یا دوربین شروع کنید. در «بازبینی و خروجی گروه‌ها»
فریم و برش پلاک را ببینید. متن را بررسی و در صورت نیاز اصلاح کنید.
نسخهٔ قابل نصب فقط منوهای عملیاتی و دادهٔ واقعی محلی را نشان می‌دهد؛ مسیرهای نمونه در رابط پیش‌فرض حذف شده‌اند. برای خروجی انتخابی، ابتدا رکوردها
را تیک بزنید. بدون انتخاب هیچ خروجی ایجاد نمی‌شود؛ فقط رکوردهای صریحاً انتخاب‌شده، تأییدشدهٔ انسانی و دارای اطلاعات و شواهد کامل صادر می‌شوند.
برای دریافت تصاویر همراه جدول از ZIP استفاده کنید.

## Data handling and limits

- No remote inference. The user selects a local file matching SHA-256
  `548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`. The app checks it before loading,
  runs a blank frame, then installs it in private no-backup storage.
  The weights are not in the repo or APK. [Model card](https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8).
  No commercial clearance or validated accuracy is claimed. Release inference
  remains gated pending rights, representative validation and hardware tests.
- Video sampling is selectable at 100/200/500 ms of source time (default 200 ms); the camera path uses its existing cadence.
  Raw predictions use a 0.45 score threshold, letterbox reversal and overlap
  suppression. The draft passenger grammar leaves incomplete readings for
  manual review. Special markers and ambiguous shared glyphs are skipped.
  The video path may retain a box-only uncertain candidate for manual review; no text is invented.
- Each input session creates a batch on first saved reading. Recent overlapping
  plate boxes can share a track. The best complete reading takes priority, then
  the highest minimum score. This is a heuristic, not calibrated confidence.
  Fast motion, pauses, occlusions or separate sessions can split tracks.
  No automatic approvals or automatic violation decisions.
- The app stores sensitive evidence locally. Exporting to a document provider
  can share that data. Use authorized footage and choose destinations carefully.
  Standalone CSV and XLSX are tables. ZIP requires both images for every selected
  record and includes a workbook with embedded images. ZIP streams paired evidence and the workbook; no legacy 8 MiB aggregate cap. Individual evidence decoding remains bounded. Never treat a successful build as a measured field result.
- Automated checks do not substitute for phone testing. Record exact matches,
  missed plates, duplicates, latency, memory, thermal behavior and camera
  rotation on permitted held-out day and night footage before deployment.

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
