# Decisions and gates

The user delegated ordinary project decisions to the integrator.

| Decision | Options and chosen approach | Status |
|---|---|---|
| Current scope | v1.1 demo vs later v1.2 extensions: follow the current master request, preserve but default-off and remove the later-scope features from navigation | Decided; implementation pending |
| Demo local storage | Credential-encrypted app-private storage vs app-managed file/database encryption: choose app-private storage with backups disabled, subject to the limitations and verification in ADR-0003 | Decided for demo; implementation and tests pending |
| Real recognition | GO vs NO-GO: preserve the recorded NO-GO because permitted data, cleared weights and validation evidence are absent | Blocked; do not infer GO from the demo |
| Application ID and release signing | Keep the existing placeholder and do not create or alter signing material during demo work | Deferred to release |

No decision above changes the fact that the current demo, device tests and
privacy/storage implementation are incomplete.
