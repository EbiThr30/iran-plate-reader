# Scope register

The master request selects SPEC v1.1 and parks the later v1.2 additions. Existing
code is retained; an item is not considered parked until it is default-off and
inaccessible from normal navigation.

| Item | Current evidence | Status |
|---|---|---|
| Live camera | `MainActivity.kt` invokes `LiveCameraPreview()` on import | NOT PARKED |
| Model Manager screen | `Screen.MODELS` and `ModelManagerScreen()` are in navigation | NOT PARKED |
| Violation and address batch workflow | `app/ui/batch/BatchManagement.kt`; later scope in `SPEC_v1.2.md` | NOT VERIFIED |
| Violation, address and GPS persistence | Room and review foundations include later-scope fields | NOT VERIFIED |
| Additional ZIP JSON/session metadata | `core/export/ZipExporter.kt` implements the later export foundation | NOT VERIFIED |
| Fixed 0.7 review threshold | `FakeFusion` compares confidence with `0.7f`; `Entities.kt` has an AUTO_CONFIRMED invariant | NOT PARKED |

These are not permissions to process sensitive data. Parking, its feature flags,
navigation and export behavior need implementation and tests.
