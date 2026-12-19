# Scope register

The master request selects SPEC v1.1 and parks the later v1.2 additions. Existing
code is retained; an item is not considered parked until it is default-off and
inaccessible from normal navigation.

| Item | Current evidence | Status |
|---|---|---|
| Live camera | `MainActivity.kt` calls `LiveCameraPreview()` only when the default-off policy is enabled | PARKED IN DEFAULT UI |
| Model Manager screen | Navigation entry and route require the default-off policy | PARKED IN DEFAULT UI |
| Violation and address batch workflow | Sample batch controls require the default-off policy; `app/ui/batch/BatchManagement.kt` remains present | PARTIAL: default UI parked, other entry points unverified |
| Violation, address and GPS persistence | Room and review foundations include later-scope fields | NOT VERIFIED |
| Additional ZIP JSON/session metadata | `core/export/ZipExporter.kt` implements the later export foundation | NOT VERIFIED |
| Fixed 0.7 review threshold | `FakeFusion` now takes an optional draft threshold and otherwise requires review; `Entities.kt` retains an AUTO_CONFIRMED invariant | PARTIAL: settings and historical invariant unresolved |

These are not permissions to process sensitive data. Parking, its feature flags,
navigation and export behavior need implementation and tests.
