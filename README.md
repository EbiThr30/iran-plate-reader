# Iranian Plate Reader (Android) — engineering candidate

The current product is an offline, owner-authorized Android V1 for explicit local input/preview and existing manual local review. **No verified recognition or production release claim.** [Owner risk acceptance](docs/LICENSE_DECISION.md) is SIGNED (personal only, documentary); upstream weight/data rights remain NOT VERIFIED. Model execution is owner-authorized for on-device, user-provided models only; Release inference is not claimed (accuracy NOT MEASURED). No model weights are bundled in the APK.

## Model activation (owner-authorized, guards preserved)

- `MODEL_RIGHTS_REVIEWED = true` in `app/src/main/java/com/example/iranplatereader/app/media/LocalModel.kt:26` — owner risk acceptance, personal on-device use only.
- The model file is **user-provided at runtime**, never bundled in the APK or repo.
- Installed to `Context.noBackupFilesDir/iran-640.onnx` (private, no-backup storage).
- Every installed file must pass SHA-256 check `548116b7...ba6bd` (LocalModel.kt DIGEST) before acceptance.
- A blank-frame probe runs on install before the model is accepted.
- Manual review / explicit output selection flow is preserved; no auto-violation, no location tracking, no network camera, no auto record approval.
- Real plate accuracy: NOT MEASURED.

## Current maintainer entry points

- [Current engineering status](docs/CURRENT_ENGINEERING_STATUS.md) — exact Git SHA, CI, artifact digests and open gates.
- [Feature audit](docs/FEATURE_AUDIT.md), [next actions](docs/NEXT_ACTION.md), [combined UI integration](docs/COMBINED_UI_INTEGRATION.md).
- [Verified debug APK](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52841204760/artifacts/18278872567) — PR #15 historical exact tested debug artifact; Android 10+, restricted offline test build; real model disabled. See the current status for newer candidate evidence.
- [Controlled synthetic phone acceptance](docs/PHONE_TEST.md) — physical phone NOT MEASURED.
- [Architecture and task disposition](https://github.com/EbiThr30/iran-plate-reader/blob/86878436d725339647fcfa231120b137da765763/docs/MAINTAINER_ARCHITECTURE.md) — historical Kilo handoff and current maintenance boundaries.

## آزمایش روی گوشی

بستهٔ APK تست‌شده را از لینک بالا بگیر و مطابق راهنمای آزمون گوشی، فقط با ورودی مصنوعی بدون شناسه یا پیش‌نمایش صحنهٔ خالی کنترل‌شده آزمایش کن. تفاوت امضای نسخه‌های debug ممکن است مانع به‌روزرسانی شود؛ قبل از حذف هر نسخه، داده‌های مورد نیاز را با روش مجاز محلی حفظ کن. مدل توسط کاربر در زمان اجرا ارائه می‌شود (بدون bundled weights)، دقت واقعی تأیید نشده و Release همچنان مسدود است.

## Engineering constraints

No remote inference, background/GPS collection, external sending, automatic enforcement or network/multi-camera integration. Existing user-mediated local review/output remains bounded; never fabricate results or insert sensitive information in logs. An unavailable capability must remain visibly unavailable. Synthetic tests are not real-world acceptance.

For ordinary Android debug builds, use the repository's pinned Gradle wrapper with JDK 17 and Android SDK configured. Keep local configuration and secrets out of Git. Follow the current status and gate above rather than older prompt packs or historical instructions.
