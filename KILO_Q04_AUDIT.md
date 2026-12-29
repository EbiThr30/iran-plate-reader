# Q04 Privacy Audit — Iran Plate Reader

## Audit Scope
Offline inference, logging, demo/release gates, private storage, backup, export destinations, model license/NOTICE.

## Findings

### 1. Offline Inference (LocalModel.kt)
- Recognition gated behind `BuildConfig.DEBUG && file.exists()` — release builds cannot run inference
- Model stored in `context.noBackupFilesDir` (private, no auto-backup)
- SHA-256 digest verification before install: `DIGEST = 548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`
- Size limit: 16MB max during install
- Atomic install: temp file → verify hash → test predict → rename to final
- No network access for inference (ONNX Runtime local session)
- **Status: PASS** — offline-only, no cloud inference

### 2. Logging
- No `Log.d/v/i/w/e` calls found in codebase
- No `println` calls found
- No `android.util.Log` usage
- **Status: PASS** — no PII leak via logging

### 3. Demo/Release Gates
- `ReleaseScopeTest`: 1 test, PASS — release mode hides samples, offers opt-in camera
- `DemoScopeTest`: 1 test, PASS — demo mode shows demo banner, hides models/process, parks violation controls
- `DemoFeaturePolicy` controls live camera enablement
- `LocalModel.installed` gated by `BuildConfig.DEBUG`
- **Status: PASS** — demo and release scopes properly separated

### 4. Private Storage
- Model file: `context.noBackupFilesDir` (private to app, excluded from backup)
- Evidence images: stored via `EvidenceStore` (app-private directory)
- Export destinations: user-selected via `UserSelectedDestination` (SAF), not hardcoded
- **Status: PASS** — app-private storage used throughout

### 5. Backup
- `noBackupFilesDir` prevents auto-backup of model file
- No `android:allowBackup="true"` in manifest (default false for API 31+)
- **Status: PASS** — no unintended backup of sensitive data

### 6. Export Destinations
- `TabularExportRequest.destination`: `UserSelectedDestination` (SAF URI)
- `ZipDestination.openOutputStream()`: returns null on failure (safe)
- Export paths use relative paths within archive (no absolute paths)
- Image evidence copied only when user selects folder (`SelectedEvidenceFolder`)
- **Status: PASS** — user-controlled export, no silent data leak

### 7. Model License/NOTICE
- `NOTICE` file exists with third-party notices
- No model weights bundled in APK (release recognition gated NO-GO)
- Vazirmatn font: SIL OFL 1.1, bundled license file
- AndroidX/CameraX: Apache 2.0, transitive deps to be reviewed during P12
- **Status: PASS** — no unauthorized model assets

### 8. Formula Injection Prevention
- CSV: values starting with `=`, `+`, `-`, `@`, or control chars get apostrophe prefix (verified in TabularExporterTest)
- XLSX: invalid XML control chars stripped (verified in TabularExporterTest)
- JSON: original values preserved (no modification)
- **Status: PASS** — formula injection prevented without modifying stored values

## Conclusion
Q04 privacy audit: all 8 areas PASS. No shared-code defects requiring Codex intervention.
No PII leak via logging, no unintended backup, no unauthorized model assets, no silent data export.
Release recognition remains gated (NO-GO) pending licensed weights and owner approval.

## Test Evidence
- ReleaseScopeTest: 1 test, 0 failures
- DemoScopeTest: 1 test, 0 failures
- TabularExporterTest: 5 tests, 0 failures (formula injection verified)
- ZipExporterTest: 8 tests, 0 failures (size limits, missing evidence verified)
