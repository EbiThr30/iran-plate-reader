# Iranian Plate Reader (Android) â€” engineering candidate

The current product is an offline, model-blocked Android V1 for explicit local input/preview and existing manual local review. **No verified recognition or production release claim.** Owner risk acceptance: SIGNED (docs/LICENSE_DECISION.md, personal only, documentary); Release gate NO-GO unchanged; Debug opt-in not yet executed.

## Current maintainer entry points

- [Current engineering status](docs/CURRENT_ENGINEERING_STATUS.md) â€” exact Git SHA, CI, artifact digests and open gates.
- [Feature audit](docs/FEATURE_AUDIT.md), [next actions](docs/NEXT_ACTION.md), [combined UI integration](docs/COMBINED_UI_INTEGRATION.md).
- [Verified debug APK](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52756884558/artifacts/18243164303) â€” Android 10+, restricted offline test build; real model disabled.
- [Controlled synthetic phone acceptance](docs/PHONE_TEST.md) â€” physical phone NOT MEASURED.
- [Architecture and task disposition](https://github.com/EbiThr30/iran-plate-reader/blob/86878436d725339647fcfa231120b137da765763/docs/MAINTAINER_ARCHITECTURE.md) â€” historical Kilo handoff and current maintenance boundaries.

## Ø¢Ø²Ù…Ø§ÛŒØ´ Ø±ÙˆÛŒ Ú¯ÙˆØ´ÛŒ

Ø¨Ø³ØªÙ‡Ù” APK ØªØ³Øªâ€ŒØ´Ø¯Ù‡ Ø±Ø§ Ø§Ø² Ù„ÛŒÙ†Ú© Ø¨Ø§Ù„Ø§ Ø¨Ú¯ÛŒØ± Ùˆ Ù…Ø·Ø§Ø¨Ù‚ Ø±Ø§Ù‡Ù†Ù…Ø§ÛŒ Ø¢Ø²Ù…ÙˆÙ† Ú¯ÙˆØ´ÛŒØŒ ÙÙ‚Ø· Ø¨Ø§ ÙˆØ±ÙˆØ¯ÛŒ Ù…ØµÙ†ÙˆØ¹ÛŒ Ø¨Ø¯ÙˆÙ† Ø´Ù†Ø§Ø³Ù‡ ÛŒØ§ Ù¾ÛŒØ´â€ŒÙ†Ù…Ø§ÛŒØ´ ØµØ­Ù†Ù‡Ù” Ø®Ø§Ù„ÛŒ Ú©Ù†ØªØ±Ù„â€ŒØ´Ø¯Ù‡ Ø¢Ø²Ù…Ø§ÛŒØ´ Ú©Ù†. ØªÙØ§ÙˆØª Ø§Ù…Ø¶Ø§ÛŒ Ù†Ø³Ø®Ù‡â€ŒÙ‡Ø§ÛŒ debug Ù…Ù…Ú©Ù† Ø§Ø³Øª Ù…Ø§Ù†Ø¹ Ø¨Ù‡â€ŒØ±ÙˆØ²Ø±Ø³Ø§Ù†ÛŒ Ø´ÙˆØ¯Ø› Ù‚Ø¨Ù„ Ø§Ø² Ø­Ø°Ù Ù‡Ø± Ù†Ø³Ø®Ù‡ØŒ Ø¯Ø§Ø¯Ù‡â€ŒÙ‡Ø§ÛŒ Ù…ÙˆØ±Ø¯ Ù†ÛŒØ§Ø² Ø±Ø§ Ø¨Ø§ Ø±ÙˆØ´ Ù…Ø¬Ø§Ø² Ù…Ø­Ù„ÛŒ Ø­ÙØ¸ Ú©Ù†. Ù…Ø¯Ù„ ØºÛŒØ±ÙØ¹Ø§Ù„ Ø§Ø³Øª Ùˆ Ø¯Ù‚Øª ÙˆØ§Ù‚Ø¹ÛŒ ØªØ£ÛŒÛŒØ¯ Ù†Ø´Ø¯Ù‡.

## Engineering constraints

No remote inference, background/GPS collection, external sending, automatic enforcement or network/multi-camera integration. Existing user-mediated local review/output remains bounded; never fabricate results or insert sensitive information in logs. An unavailable capability must remain visibly unavailable. Synthetic tests are not real-world acceptance.

For ordinary Android debug builds, use the repository's pinned Gradle wrapper with JDK 17 and Android SDK configured. Keep local configuration and secrets out of Git. Follow the current status and gate above rather than older prompt packs or historical instructions.
