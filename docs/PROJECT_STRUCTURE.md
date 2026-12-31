# Project structure

Authoritative tree: [SPEC_v1.1.md](SPEC_v1.1.md) ("REPO STRUCTURE"). Names and P0–P12 numbering must match [ROADMAP.md](../ROADMAP.md) and [TASKS.md](../TASKS.md).

```
iran-plate-reader/
  app/src/main/java/com/example/iranplatereader/app/
    MainActivity.kt  media/  theme/  navigation/  di/
    ui/{dashboard,importvideo,processing,results,vehicledetail,reports,history,settings,about}/
  core/
    common/    model/    database/    media/    vision/
    tracking/  ocr/      fusion/      export/   security/
  feature/
    project/   processing/   review/   export/
  model-assets/
    manifest.json   detector/   vehicle/   recognizer/   labels/
  data-collection/                       # P3
    README.md  dataset_manifest.csv  labeling_guide.md  consent_and_license/
  benchmark/   scripts/   reports/
  tools/       export_onnx/   evaluate/   video_inspector/
  docs/
    adr/  ARCHITECTURE.md  DEVELOPMENT_GUIDE.md  PROJECT_STRUCTURE.md  DATA_SCHEMA.md
    MODEL_CARD.md  LICENSE_AUDIT.md  TEST_PLAN.md  SPEC_v1.1.md  SPEC_v1.2.md
    LEGACY_REFERENCE_REVIEW.md
  README.md ROADMAP.md TASKS.md CHANGELOG.md AGENT_HANDOFF.md
  PROJECT_STATUS.md TEST_REPORT.md NOTICE
```

Notes
- No `ui/models` screen: Model Manager is post-MVP. Only a minimal model-info section under `ui/settings` / `ui/about`.
- `MODEL_CARD.md` and `LICENSE_AUDIT.md` live under `docs/` (as in the spec tree), although the v1.1 "docs to maintain" list names them without a path.
- Empty folders hold a `.gitkeep` until real content arrives. The configured
  Gradle modules are `app` and the empty Kotlin/JVM `core:model` skeleton.
- Today the app module contains the demo screens, theme and initial media code;
  the `ui/` directories and the other `core/` and `feature/` subdirectories
  shown above are placeholders, not implemented modules. Dataset tooling and synthetic tests are under
  `data-collection/`; media test assets are synthetic.
