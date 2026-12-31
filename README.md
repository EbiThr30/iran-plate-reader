# Iranian Plate Reader (Android) — engineering candidate

The current product is an offline Android V1 for explicit local input/preview and existing manual local review, with owner-authorized on-device model inference enabled for personal use. **No verified recognition or production release claim.** [Owner risk acceptance](docs/LICENSE_DECISION.md) is SIGNED (personal only, documentary); upstream weight/data rights remain NOT VERIFIED. Model execution is enabled under owner risk acceptance, including Release inference on the owner's own devices; public, commercial and redistribution use are not authorized. Model weights are user-installed (not bundled), SHA-256 pinned, and all guards intact.

## Current maintainer entry points

- [Current engineering status](docs/CURRENT_ENGINEERING_STATUS.md) — exact Git SHA, CI, artifact digests and open gates.
- [Feature audit](docs/FEATURE_AUDIT.md), [next actions](docs/NEXT_ACTION.md), [combined UI integration](docs/COMBINED_UI_INTEGRATION.md).
- [Verified debug APK](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52841204760/artifacts/18278872567) — PR #15 historical exact tested debug artifact; Android 10+, restricted offline test build; this artifact predates owner activation and has the real model disabled. Current branch behavior is owner-enabled personal-use inference with a user-installed, SHA-verified model; see the current status for newer candidate evidence.
- [Controlled synthetic phone acceptance](docs/PHONE_TEST.md) — physical phone NOT MEASURED.
- [Architecture and task disposition](https://github.com/EbiThr30/iran-plate-reader/blob/86878436d725339647fcfa231120b137da765763/docs/MAINTAINER_ARCHITECTURE.md) — historical Kilo handoff and current maintenance boundaries.

## آزمایش روی گوشی

بستهٔ APK تست‌شده را از لینک بالا بگیر و مطابق راهنمای آزمون گوشی، فقط با ورودی مصنوعی بدون شناسه یا پیش‌نمایش صحنهٔ خالی کنترل‌شده آزمایش کن. تفاوت امضای نسخه‌های debug ممکن است مانع به‌روزرسانی شود؛ قبل از حذف هر نسخه، داده‌های مورد نیاز را با روش مجاز محلی حفظ کن. مدل تحت تأیید مالک فعال است (فقط استفاده شخصی، غیرتجاری) و دقت واقعی اندازه‌گیری نشده است.

## Engineering constraints

No remote inference, background/GPS collection, external sending, automatic enforcement or network/multi-camera integration. Existing user-mediated local review/output remains bounded; never fabricate results or insert sensitive information in logs. An unavailable capability must remain visibly unavailable. Synthetic tests are not real-world acceptance.

For ordinary Android debug builds, use the repository's pinned Gradle wrapper with JDK 17 and Android SDK configured. Keep local configuration and secrets out of Git. Follow the current status and gate above rather than older prompt packs or historical instructions.
