# Roadmap

The current demo request selects [v1.1](docs/SPEC_v1.1.md); later
[v1.2 additions](docs/SPEC_v1.2.md) remain recorded but are parked for this
demo. See [docs/SCOPE_REGISTER.md](docs/SCOPE_REGISTER.md). The current work
plan is [docs/MASTER_PLAN.md](docs/MASTER_PLAN.md), and current evidence and
blockers are in [PROJECT_STATUS.md](PROJECT_STATUS.md).

Foundations from several phases coexist and are not accepted product features.
Parser, fusion, database and export writers exist, but no real inference or
connected review/export workflow exists. Model integration remains blocked by
the evaluation and license gate.

The following P0–P12 table and diagram describe the previous broader plan and
are retained for historical context; live camera, violation and ZIP additions
in the table do not alter the current demo scope.

| Phase | Name | Main folders | Gate / notes |
|---|---|---|---|
| P0 | Repo structure + docs + build | whole tree, `docs/adr/` | Versions proposed (0.3) and approved before any build config (0.4) |
| P1 | Persian RTL UI (mock data) | `app/.../ui/*` | Include mock phone-camera selection and officer/batch review; no Model Manager screen |
| P2 | Video import + decoder | `core/media`, `tools/video_inspector` | Also live phone camera; file rotation/VFR and PTS, camera permission/lifecycle tests |
| P3 | Data collection & labeling | `data-collection/` | Permissioned, labeled set; split by video |
| P4 | Model evaluation + license audit + conversion feasibility | `tools/evaluate`, `tools/export_onnx`, `benchmark/` | **GO / NO-GO gate** |
| P5 | Vehicle detection + tracking | `core/vision`, `core/tracking` | After GO |
| P6 | Plate detector integration | `core/vision`, `model-assets/detector` | Only numerically validated conversions |
| P7 | Persian OCR + plate-type parser | `core/ocr`, `model-assets/recognizer` | Separate formats: passenger / motorcycle / other |
| P8 | Temporal fusion + best frame | `core/fusion` | Never merge Tracks on OCR equality alone |
| P9 | Database (Room) + review UI | `core/database`, `feature/review` | Officer decisions, batch violation codes, audit trail; encryption ADR applied |
| P10 | Export / reports | `core/export`, `feature/export` | CSV / XLSX + images; manual batch ZIP with text and images, schema to be agreed |
| P11 | Android optimization + QA on real devices | all | >= 2 real devices |
| P12 | Release candidate | all | No certification / guaranteed-recognition claims |

## Gate behaviour

```mermaid
flowchart TD
  P0[P0 Structure+Build] --> P1[P1 UI mock] --> P2[P2 Decoder]
  P2 --> P3[P3 Data collection] --> P4[P4 Model eval + license + conversion test]
  P4 --> G{GO / NO-GO}
  G -- NO-GO --> FB[Fallback plan] --> P4
  G -- GO --> P5[P5 Vehicle detect + track] --> P6[P6 Plate detector]
  P6 --> P7[P7 OCR + parser] --> P8[P8 Fusion + best frame]
  P8 --> P9[P9 Room + review UI] --> P10[P10 Export] --> P11[P11 QA devices] --> P12[P12 Release]
```

Open question for the client: if the fallback is "train own model on permitted data", the loop in the spec returns to P4. That may also require extra P3 data collection first. To be decided at the gate and recorded in an ADR.

After the Android release, external multi-camera support and Windows/Linux are
intended later; their phases and server integration require separate planning.

## Placeholders (not decided)

minSdk, target devices, accuracy targets, per-frame latency, peak RAM and tool versions are placeholders. They are proposed in P0 step 0.3 (versions, minSdk, devices) or after a baseline with the client (accuracy, latency, RAM). They are never assumed.
