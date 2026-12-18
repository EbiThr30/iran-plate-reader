# License audit

Status: partial. Font provenance is recorded below. P4.1 must still audit code,
model weights, datasets and transitive dependencies separately. A candidate
model without commercial-use rights for its weights is a NO-GO input for P4.

| Item | Kind (code/weights/dataset/font) | License | Commercial use | Provenance | Verdict |
|---|---|---|---|---|---|
| Vazirmatn Regular and Bold | Font | SIL OFL 1.1 | Bundling with software permitted; font must not be sold alone | [Upstream](https://github.com/rastikerdar/vazirmatn), commit `6e553e33489a8f9dfaccc76860a2e3f3c1e66de7`; local copies matched that revision by SHA-256 | Bundled unmodified with copyright and full license in app assets; available in About |
