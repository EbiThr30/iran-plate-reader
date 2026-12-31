# LPI Android phase 2 — implementation coordinator handoff

> **Superseded for current status:** owner risk acceptance was signed
> 2026-12-31 for personal, non-commercial use. The app is owner-enabled with a
> user-installed, SHA-pinned model and no bundled weights; real accuracy,
> latency and RAM are NOT MEASURED. This handoff preserves the pre-activation
> scope. See `LICENSE_DECISION.md` and `CURRENT_ENGINEERING_STATUS.md`.

The coordinator builds and integrates the verified candidate based on the all-in-one cards tree
(`844fb8c911391f036889453b640368450a5a759c`; published predecessor
`4cc6f91707945c5af490545a81d154d951ba973a`).
Use isolated workers and one Gradle build. No credentials, real input imagery, coordinates,
or model weights belong in Git, logs, or shared handoff files.

## Worker prompts / acceptance

**A — report and review workflow:** Implement local registration-date filters, source-clock
passage timestamps, bounded display of already stored observations, and manual violation
catalog editing/deactivation. Never invent capture dates or source images, auto-assign
violations, or change historical labels by renaming existing referenced IDs. Maintain safe
selected-only export and human approval. Test inclusive date boundaries and Persian digits.

**B — model, history, and local processing settings:** Make actual persisted batches accessible
from history; report local model file integrity without claiming real recognition accuracy.
Provide settings only if they affect the real supported offline pipeline. No model acquisition,
activation, dataset access, or new dependency. Clearly distinguish video-only sampling,
evidence dimensions, network/external camera availability, and night mode limitations.

**C — local account and privacy lock:** Use opt-in Android device credential authentication
without a separate server or storing a password. Preserve preference but not authenticated
session, relock on background, require authentication to disable, guard recents/screenshots,
stop camera and pause video on lock. Fail closed if previously enabled and the secure device
credential is unavailable. Test the pure state machine; verify on physical device before
making security guarantees.

**Coordinator:** Integrate non-overlapping changes, verify report/history/settings routing,
inspect source status without opening cameras or obtaining location, keep sample content
labelled, repair CI and verify the assembled APK. Use existing v6 schema, avoid new dependencies
and test with synthetic fixtures only. Commit after review and test evidence.

## Scope retained

- Local ZIP only for explicitly selected, human-approved, complete records with paired evidence.
- Recorded video address always manual. No automated violation detection or assignment.
- No police/server integration, watchlists, automatic sending or background location.
- GPS source/time/accuracy/consent provenance requires the separate approved schema contract;
  status UI does not collect or store a location.
- No actual external/network camera connections exercised; authorized device and dependency
  acceptance remain outstanding.
- Model rights, deployment clearance, actual model inference, real day/night validation and
  physical Android long-video acceptance remain separate gates.
