PROJECT HANDOFF — Iranian Plate Reader (Android) — SPEC v1.1 (consolidated)

DOCUMENT STATUS
This message replaces the phase order and per-phase prompts of spec v1.0. Where v1.0
conflicts with this message, THIS MESSAGE WINS. Save it as docs/SPEC_v1.1.md and record
"v1.0 + v1.1 overrides" in README, ROADMAP.md and CHANGELOG.md.
Terminology: "agent" = you, the coding agent. "Roadmap" = the phase plan below.

PRODUCT (unchanged)
Persian RTL Android app, on-device, offline-first. Input: user-picked video (Photo
Picker/SAF). Output: CSV (UTF-8 BOM) / XLSX + best images. Multiple vehicles per frame
stay separate; repeated observations merge into one Track; best plate crop and best
vehicle frame kept per Track; human review. Out of scope: fines, enforcement, face
recognition, blacklists, cloud processing, RTSP/multi-camera.

GLOBAL RULES
1. Inspect the repo before editing. Never regenerate the structure blindly.
2. One phase (or sub-step where marked) per turn, then STOP for approval.
3. Preserve raw model output and source PTS timestamps.
4. Never fabricate a plate reading; low confidence -> review queue.
5. Detector, tracker, OCR, fusion, UI are replaceable modules behind interfaces.
6. No inference in Activity/Composable; UI calls use cases.
7. Audit licenses separately: code, weights, datasets, fonts.
8. No plate text, images or private URIs in logs. No secrets in repo (.env.example).
9. Never claim a test passed unless you ran it; state what you could not run.
10. Never use README claims of candidate repos as product accuracy.
11. Never merge two Tracks only because OCR strings match.
12. No deleting important files or irreversible changes without approval.
13. Check current state of shared files before editing; report conflicts, don't overwrite.
14. PLACEHOLDERS (not decided): minSdk, target devices, accuracy targets, latency,
    peak RAM, tool versions. Propose, never assume.

ROADMAP (strict order)
P0 Repo structure + docs + build
P1 Persian RTL UI (mock data)
P2 Video import + decoder
P3 Data collection & labeling
P4 Model evaluation + license audit + conversion feasibility  -> GATE DECISION
P5 Vehicle detection + tracking
P6 Plate detector integration
P7 Persian OCR + plate-type parser
P8 Temporal fusion + best frame
P9 Database (Room) + review UI
P10 Export / reports
P11 Android optimization + QA on real devices
P12 Release candidate

FLOWCHART 1 — ROADMAP AND GATES (Mermaid)
flowchart TD
  P0[P0 Structure+Build] --> P1[P1 UI mock] --> P2[P2 Decoder]
  P2 --> P3[P3 Data collection] --> P4[P4 Model eval + license + conversion test]
  P4 --> G{Gate decision}
  G -- not authorized / wider scope --> FB[Fallback plan: other licensed model or train own on permitted data] --> P4
  G -- GO for owner personal/non-commercial scope --> P5[P5 Vehicle detect + track] --> P6[P6 Plate detector]
  P6 --> P7[P7 OCR + parser] --> P8[P8 Fusion + best frame]
  P8 --> P9[P9 Room + review UI] --> P10[P10 Export] --> P11[P11 QA devices] --> P12[P12 Release]
  (After EVERY phase: build + tests + report + STOP for client approval.)

FLOWCHART 2 — RUNTIME PIPELINE (Mermaid)
flowchart TD
  A[Video file via SAF] --> B[MediaExtractor/MediaCodec decode, keep PTS, handle rotation + VFR]
  B --> C[Frame sampler]
  C --> D[Vehicle detector]
  D --> E[Tracker: track_id per vehicle]
  E --> F[Plate detector in vehicle ROI + optional full-frame pass]
  F --> H{Plate-to-vehicle association clear?}
  H -- No --> R[Manual review queue]
  H -- Yes --> I[Crop + quality score]
  I --> J[Persian OCR: raw + N-best]
  J --> K[Plate-type parser: type + confidence]
  K --> L[Temporal fusion per Track]
  L --> M{Conflict or low confidence?}
  M -- Yes --> R
  M -- No --> N[Auto result]
  R --> O[Human correction/approval, audit trail]
  N --> P[Room DB]
  O --> P --> Q[CSV/XLSX + images export]

REPO STRUCTURE (create in P0 step 0.2, before any dependency)
iran-plate-reader/
  app/src/main/java/.../app/{MainActivity.kt,navigation/,di/,ui/{dashboard,importvideo,processing,results,vehicledetail,reports,history,settings,about}/}
  core/{common,model,database,media,vision,tracking,ocr,fusion,export,security}/
  feature/{project,processing,review,export}/
  model-assets/{manifest.json,detector/,vehicle/,recognizer/,labels/}
  data-collection/{README.md,dataset_manifest.csv,labeling_guide.md,consent_and_license/}   # P3
  benchmark/{scripts/,reports/}
  tools/{export_onnx/,evaluate/,video_inspector/}
  docs/{adr/,ARCHITECTURE.md,PROJECT_STRUCTURE.md,DATA_SCHEMA.md,MODEL_CARD.md,LICENSE_AUDIT.md,TEST_PLAN.md,SPEC_v1.1.md}
  README.md ROADMAP.md TASKS.md CHANGELOG.md AGENT_HANDOFF.md PROJECT_STATUS.md TEST_REPORT.md NOTICE
Note: no ui/models screen (Model Manager is post-MVP); only a minimal model-info
section under settings/about. Names in ROADMAP.md and TASKS.md must match these folders
and the P0-P12 numbering exactly.

PHASE PROMPTS
P0 — Repo structure + docs + build. Steps in this order:
 0.1 Inspect existing repo/environment; report findings.
 0.2 Create the folder tree and doc stubs above (empty modules, no dependencies). Write
     ROADMAP.md and TASKS.md using P0-P12 names above, and PROJECT_STRUCTURE.md.
 0.3 PROPOSE (do not apply): Kotlin, AGP, Gradle, Compose, ONNX Runtime Mobile versions,
     minSdk, target devices, runtime choice (ONNX vs TFLite) with reasons. STOP and wait.
 0.4 After approval: Gradle Kotlin DSL, Compose, navigation, lint, unit-test infra, pinned
     versions, CI, ADRs (including data policy: derived files deleted with project,
     retention period, Room/file encryption decision). Build the empty app.
 Accept: documented build command succeeds; tree matches this spec. STOP.

P1 — Persian RTL UI only. Compose + Vazirmatn (bundle font, record license in NOTICE).
 Screens: Dashboard, Video Import, Processing, Results, Vehicle Detail, Reports/Export,
 History, Settings (with minimal model-info), About. Themes: System/Light/Dark/Scheduled
 with user-configurable times; NO default hours (07:00-19:00 is only an example in docs).
 Mock repositories, clearly marked demo data. Theme change must not restart processing
 or lose form state. Tests: navigation, theme persistence. STOP.

P2 — Video import + decoder. SAF/Photo Picker, metadata, MediaExtractor/MediaCodec
 (or justified Media3). Stream frames; never load full video. Preserve PTS. Cancel,
 pause/resume checkpoints, clear unsupported-codec errors. Tests: metadata, PTS
 monotonicity, corrupt file, long video, ROTATION METADATA video, VARIABLE FRAME RATE
 video. Frame preview + progress. No detection. STOP.

P3 — Data collection & labeling. Define labeling_guide.md and dataset_manifest.csv
 (source, license, consent/permission, conditions: day/night/rain, distance, angle,
 plate type incl. motorcycle/non-passenger, blur). Build scripts for dataset validation
 and train/val/test split by video (no frame leakage across splits). No model work.
 Accept: documented, permissioned, labeled set with stats per condition. STOP.

P4 — Model evaluation + licenses + conversion feasibility (Python, outside Android).
 4.1 Audit candidates: code license, weights license, dataset terms, provenance,
     transitive deps -> LICENSE_AUDIT.md. 4.2 Evaluate detector and OCR separately, then
     end-to-end on the P3 test split: precision, recall, character accuracy, exact-plate,
     latency, failure cases, broken down by condition. -> MODEL_CARD.md.
 4.3 Conversion feasibility: export to ONNX/TFLite and compare with reference on golden
     images (decoded strings AND logits, documented tolerance; CRNN/CTC decoding checked).
 4.4 Write a gate recommendation (authorized or not authorized) and, if needed, a fallback plan. Do NOT choose
     accuracy targets yourself; propose a draft range for client approval. STOP at gate.

P5 — Vehicle detection + tracking (after GO). VehicleDetector and Tracker interfaces
 (ByteTrack/BoT-SORT swappable). Independent detection per object; no shared bbox/crop;
 states: active/lost/reappeared; measure ID switches and fragmentation. Synthetic
 multi-vehicle tests, occlusion test. STOP.

P6 — Plate detector. PlateDetector interface; convert only if numerically validated
 (P4.3). Run in vehicle ROI + optional full-frame pass; plate-to-vehicle association by
 geometry, overlap, orientation, temporal consistency; ambiguous -> review flag.
 Preprocessing, NMS, coordinate scaling, crop, debug overlay, CPU fallback, golden-image
 tests, benchmark on real device. STOP.

P7 — OCR + plate-type parser. PlateRecognizer interface; keep raw output; normalize
 Persian/Arabic/Latin digits and letters; configurable grammar with SEPARATE formats for
 passenger, motorcycle and other types, returning type + confidence + validation status +
 N-best. Never force an invalid string into a valid plate. Unit tests per type and
 ambiguous characters; exact-plate benchmark. STOP.

P8 — Temporal fusion + best frame. Per-Track observations (timestamp, crop path, raw OCR,
 N-best, confidence, quality). Weighted voting, conflict detection, quality score
 (sharpness, size, blur, exposure, occlusion, perspective, confidences; weights in
 config). Separate best plate crop and best vehicle frame. Tests: repeated frames,
 contradictory OCR, two vehicles with same reading stay separate. STOP.

P9 — Room + review UI. Entities/DAOs/migrations for projects, frames, tracks,
 observations, results, export jobs. Review screen with correction/approval; keep original
 OCR plus edit audit trail. Process death must not corrupt data. Delete project removes
 crops/thumbnails. Apply the encryption ADR. Tests: migration, repository, recovery. STOP.

P10 — Export. CSV (UTF-8 BOM) and XLSX per agreed schema, selected fields only, optional
 images/ZIP, SAF destination, correct escaping of Persian text, ISO-8601 + ms timestamps.
 Round-trip tests incl. empty/ambiguous results. STOP.

P11 — Android optimization + QA on >=2 real devices. FPS, total time, peak RAM,
 battery/thermal, app size, crash rate; airplane mode, low storage, backgrounding,
 process death, rotation, theme change during processing, export interruption.
 TEST_REPORT.md with device details. No silent accuracy loss. STOP.

P12 — Release candidate. Versioning, privacy notice, open-source notices, model cards,
 user guide (Persian), dev guide, no secrets/personal data packaged, signing steps
 without keys, release checklist. No claims of certification or guaranteed recognition.
 STOP for final review.

PER-PHASE REPORT FORMAT
Phase/goal/progress %; folders and files created/modified/deleted (with reasons); exact
build command; tests actually run + results; known issues/limits; next tasks by priority;
PROJECT HANDOFF block (Project Name, Current Version, Current Status, Architecture,
Completed/Pending Modules, Files Created/Modified, Technical Decisions, Dependencies,
Known Issues, Tests Performed, Next Tasks, Acceptance Criteria). Update README,
CHANGELOG, TASKS, TEST_REPORT, PROJECT_STATUS, AGENT_HANDOFF. Then STOP.

START NOW: P0 steps 0.1 to 0.3 only, then wait for approval of versions.
