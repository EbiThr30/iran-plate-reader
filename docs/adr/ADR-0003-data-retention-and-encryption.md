# ADR-0003: Data retention and local encryption

- **Status:** Proposed — client approval required before implementing persistence in P9
- **Scope:** Data policy, Room database, derived image files

## Requirements and threat model

- Retain project data, plate crops and thumbnails until the user deletes the project.
- Offer an optional “auto-delete after N days” setting; default OFF.
- Deleting a project removes all derived files belonging to it.
- Design against other apps on the phone and a lost/stolen phone while locked.
- Out of scope: access by an attacker with the device unlocked, rooted-device attacks.

## Options

| Option | Protection | Effort / performance cost | Assessment |
|---|---|---|---|
| (a) App-private storage only | Android app sandbox blocks ordinary other apps. On supported Android devices, app-private credential-encrypted storage is protected by platform file-based encryption while the phone is locked. | Lowest effort; negligible app-level runtime cost. Depends on device lock strength and platform implementation. | Likely simplest option meeting this threat model, subject to client approval and confirmation that files/database stay in credential-encrypted app-private storage (not device-protected storage or shared storage). |
| (b) Android Keystore-backed file encryption | Adds app-managed encryption for each file; keys are hardware-backed where available and protected by Android Keystore. | Medium/high implementation effort; per-file encryption/decryption, streaming and key lifecycle/recovery work; can add I/O and processing latency. | Stronger defense-in-depth for exported/copied files or a broader threat model, but not currently required if originals remain app-private and device-locked. |
| (c) SQLCipher for Room | Encrypts Room database pages at rest with a database key that must be securely managed (preferably wrapped by Keystore). Does not encrypt image files by itself. | Highest ongoing dependency, migration, key-management and possible database-performance cost; separate file protection still needed. | More database-specific protection, but does not independently solve derived-file encryption and may exceed the current threat model. |

## Recommendation (not yet a final decision)

Prefer (a), app-private storage under Android credential-encrypted storage, as the simplest option matching the stated threat model. Keep `allowBackup` and export behavior explicitly reviewed so private evidence is not unintentionally copied to shared/cloud destinations. This is not a substitute for a user-selected strong screen lock.

**No encryption implementation choice is approved yet.** Confirm the recommendation with the client before P9. If accepted, record the final decision by changing this ADR's status and decision section.

## Retention lifecycle

Project data and derived crops/thumbnails persist until project deletion. An optional auto-delete policy may delete projects after N days and is OFF by default. Deletion must remove database rows and all associated derived files; this lifecycle will be implemented and tested in P9.
