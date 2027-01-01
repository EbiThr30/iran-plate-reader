# Iranian Plate Reader (Android) — engineering candidate

For the personal two-stage build see [local bundled Platrix](docs/BUNDLED_PLATRIX.md). Public checkout instructions below apply without private assets.

The current product is an offline Android V1 for explicit local input/preview and existing manual local review, with owner-authorized on-device model inference enabled for personal use. **Host model execution is verified; independently labeled field OCR, physical-phone acceptance and production release are not.** [Owner risk acceptance](docs/LICENSE_DECISION.md) is SIGNED (personal only, documentary); upstream weight/data rights remain NOT VERIFIED. Model execution is enabled under owner risk acceptance, including Release inference on the owner's own devices; public, commercial and redistribution use are not authorized. Ordinary debug/release APKs remain weight-free; the user installs the SHA-256-pinned model locally, with all guards intact. The owner can separately opt in to an [owner-only local private debug APK](docs/PRIVATE_DEBUG_APK.md), never for CI or distribution.

## Current maintainer entry points

- [Pelak Test side-by-side installation](docs/PELAK_TEST_APK.md) — a distinct package/launcher, ordinary weight-free and owner-only local variants.
- [Current engineering status](docs/CURRENT_ENGINEERING_STATUS.md) — latest verified baseline, CI, artifact digest and open gates.
- [Field readiness and architecture](docs/FIELD_READINESS.md) — real camera/video entry points, evidence limits, controlled Samsung S21 + second-device acceptance and measurement definitions.
- [Feature audit](docs/FEATURE_AUDIT.md), [next actions](docs/NEXT_ACTION.md), [combined UI integration](docs/COMBINED_UI_INTEGRATION.md).
- [Emulator-verified weight-free debug APK](https://github.com/EbiThr30/iran-plate-reader/actions/runs/53050916908/artifacts/18365397802) — exact verified integration source `3ca6947f54bed05e79034106308251fafe0d74d1`, Android 10+, synthetic emulator-tested; no real-weight Android or physical-phone result. Rebuild and recheck newer changes before using them.
- [Controlled synthetic phone acceptance](docs/PHONE_TEST.md) — physical phone NOT MEASURED.
- [Architecture and task disposition](https://github.com/EbiThr30/iran-plate-reader/blob/86878436d725339647fcfa231120b137da765763/docs/MAINTAINER_ARCHITECTURE.md) — historical Kilo handoff and current maintenance boundaries.

## آزمایش روی گوشی

۱. از شاخهٔ فعلی با `./gradlew :app:assembleDebug` بیلد بگیرید. خروجی در `app/build/outputs/apk/debug/` است. نسخهٔ `3ca6947` در [گزارش فعلی](docs/CURRENT_ENGINEERING_STATUS.md) با شبیه‌ساز تأیید شده است؛ تغییرات جدیدتر نیاز به بیلد و آزمون جداگانه دارند. بستهٔ قدیمی PR 15 برای فعال‌سازی مدل مناسب نیست. با خطای امضا، برنامه یا داده‌های قبلی را حذف نکنید.

۲. فقط برای استفادهٔ شخصی مالک، فایل مجاز `iran_lpr_yolov8_640.onnx` را به گوشی منتقل کنید. از «بیشتر ← مدیریت مدل ← انتخاب مدل آفلاین» فایل را انتخاب کنید. برنامه اندازه و هش را بررسی می‌کند، یک فریم خالی را اجرا می‌کند و سپس مدل را در فضای خصوصی ذخیره می‌کند. فایل در APK عمومی نیست.

**اختیاری، فقط روی رایانهٔ شخصی مالک:** برای ساخت APK خصوصی با مدل همراه برنامه، به [راهنمای ساخت خصوصی](docs/PRIVATE_DEBUG_APK.md) مراجعه کنید. این خروجی را در GitHub یا هیچ کانال توزیع دیگری آپلود نکنید.

۳. «اجرای مدل تأیید شد» یعنی موتور روی همان دستگاه یک فریم خالی را پردازش کرده است. این پیام دقت خواندن را مشخص نمی‌کند. برای تست، دوربین را از نو شروع کنید یا یک ویدئوی ساختگی را از ابتدا انتخاب کنید. ادامهٔ جلسهٔ قدیمی ممکن است فقط پیش‌نمایش باشد. نتیجه‌ها را در «بازبینی کارت‌ها» بررسی کنید.

## Engineering constraints

No remote inference, background/GPS collection, external sending, automatic enforcement or network/multi-camera integration. Existing user-mediated local review/output remains bounded; never fabricate results or insert sensitive information in logs. An unavailable capability must remain visibly unavailable. Synthetic tests are not real-world acceptance.

For ordinary Android debug builds, use the repository's pinned Gradle wrapper with JDK 17 and Android SDK configured. Keep local configuration and secrets out of Git. Follow the current status and gate above rather than older prompt packs or historical instructions.
