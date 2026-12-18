# License audit

Status: partial. Font provenance is recorded below. P4.1 must still audit code,
model weights, datasets and transitive dependencies separately. A candidate
model without commercial-use rights for its weights is a NO-GO input for P4.

| Item | Kind (code/weights/dataset/font) | License | Commercial use | Provenance | Verdict |
|---|---|---|---|---|---|
| AndroidX CameraX camera-camera2, camera-lifecycle, camera-view 1.6.2 | Code | Apache License 2.0 | Permitted subject to license conditions | Each resolved Google Maven POM declares Apache 2.0; e.g. [camera-camera2 POM](https://dl.google.com/dl/android/maven2/androidx/camera/camera-camera2/1.6.2/camera-camera2-1.6.2.pom) | Direct artifact metadata checked; transitive dependencies and release notices still require P4/P12 audit |
| Vazirmatn Regular and Bold | Font | SIL OFL 1.1 | Bundling with software permitted; font must not be sold alone | [Upstream](https://github.com/rastikerdar/vazirmatn), commit `6e553e33489a8f9dfaccc76860a2e3f3c1e66de7`; local copies matched that revision by SHA-256 | Bundled unmodified with copyright and full license in app assets; available in About |
