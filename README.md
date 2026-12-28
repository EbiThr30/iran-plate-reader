# Iranian Plate Reader (Android)

The Debug build supports an opt-in, on-device Iranian plate experiment.
It uses one YOLOv8 model for both plate boxes and glyphs, via ONNX Runtime
Android. CameraX and decoded video share PlateProcessor. They do not use
the vehicle-first RecognitionPipeline or the old stub ViewModels. The current
model has no vehicle class. A stored frame shows the scene, not a cropped or
classified vehicle.

## آزمایش روی گوشی

۱. از بخش Actions شاخهٔ codex/plate-integration فایل app-debug-apk را
دریافت و از حالت فشرده خارج کنید. نسخهٔ آزمایشی برای Android 10 به بالا است.
هنگام نصب مجدد، تفاوت امضای نسخه‌های آزمایشی ممکن است مانع به‌روزرسانی شود.
قبل از حذف هر نسخه، از اطلاعات مورد نیاز خروجی بگیرید.

۲. [فایل مدل مخصوص این نسخه](https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8/resolve/7f974565b3eee64b2b1ec21ee37c0a6c471237a6/iran_lpr_yolov8_640.onnx)
را جداگانه بگیرید. در «انتخاب ورودی» روی «انتخاب مدل آفلاین» بزنید.
فقط همین نسخه پذیرفته می‌شود. بدون مدل، پیش‌نمایش و رمزگشایی فعال می‌ماند.
اگر حین پیش‌نمایش مدل را نصب کردید، دوربین را متوقف و دوباره شروع کنید.

۳. با یک ویدئوی مجاز یا دوربین شروع کنید. در «بازبینی و خروجی گروه‌ها»
فریم و برش پلاک را ببینید. متن را بررسی و در صورت نیاز اصلاح کنید.
صفحات «نمونه» دادهٔ واقعی ندارند. برای خروجی انتخابی، ابتدا رکوردها
را تیک بزنید. بدون انتخاب، همهٔ رکوردهای گروه از جمله ردشده‌ها با وضعیتشان صادر می‌شوند.
برای دریافت تصاویر همراه جدول از ZIP استفاده کنید.

## Data handling and limits

- No remote inference. The user selects a local file matching SHA-256
  `548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`. The app checks it before loading,
  runs a blank frame, then installs it in private no-backup storage.
  The weights are not in the repo or APK. [Model card](https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8).
  No commercial clearance or validated accuracy is claimed. Release inference
  remains gated pending rights, representative validation and hardware tests.
- Sample interval is 200 ms of video time and 500 ms of camera time.
  Raw predictions use a 0.45 score threshold, letterbox reversal and overlap
  suppression. The draft passenger grammar leaves incomplete readings for
  manual review. Special markers and ambiguous shared glyphs are skipped.
  A plate box without any readable glyph does not create an entry.
- Each input session creates a batch on first saved reading. Recent overlapping
  plate boxes can share a track. The best complete reading takes priority, then
  the highest minimum score. This is a heuristic, not calibrated confidence.
  Fast motion, pauses, occlusions or separate sessions can split tracks.
  No automatic approvals or automatic violation decisions.
- The app stores sensitive evidence locally. Exporting to a document provider
  can share that data. Use authorized footage and choose destinations carefully.
  Standalone CSV and XLSX are tables. ZIP requires both images for every selected
  record and includes a workbook with embedded images. Current limits are 2 MiB
  per image and 8 MiB combined. Export smaller selections if necessary.
- Automated checks do not substitute for phone testing. Record exact matches,
  missed plates, duplicates, latency, memory, thermal behavior and camera
  rotation on permitted held-out day and night footage before deployment.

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
