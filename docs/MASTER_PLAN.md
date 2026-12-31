# Demo master plan — initial draft

This plan is derived from the initial traceability baseline and must be refined
after the W1 audits. The integrator owns shared build, manifest, navigation,
dependency wiring and MainActivity files. Work packages use isolated worktrees,
exclusive paths and tests; high-risk work receives independent review.

| Wave / WP | Goal and owned paths | Inputs / dependencies | Acceptance and risk |
|---|---|---|---|
| W0 hygiene | Integrator: Git hygiene, `docs/AGENT_PROTOCOL.md`, scope and traceability | Existing baseline and authorized pre-existing images | Preserve working files; prove B0 fixes or report blocked; establish honest test baseline |
| W1 audits | Isolated reports under `docs/audit/` | SPEC v1.1, current code and installed dependencies | Independently verify spec, UX, dependency and test gaps; no fabricated evidence |
| W2 EMU | `tools/emulator/` | Installed AVD; exclusive emulator lock | Two stable full runs, no manual action, 30 min uptime; otherwise UNSTABLE |
| W2 DOMAIN | `core/model/`, `core/common/` | Existing contracts, W1 audit | Domain invariants, safe errors and redaction tests; preserve callers |
| W2 DB | `core/database/` | DOMAIN and agreed storage policy | Migration, recovery, audit trail and derived-file deletion; privacy/data-loss risk |
| W2 PARSER | `core/ocr/` | DOMAIN | Separate type grammars, normalization, ambiguity and invalid-input tests |
| W2 FUSION | `core/fusion/` | DOMAIN, PARSER | Independent tracks, conflicting observations and best-evidence tests |
| W2 EXPORT | `core/export/` | DOMAIN, schema | Persian CSV/XLSX round trips, escaping, evidence association; independent review |
| W2 MEDIA | `core/media/`, assigned media files | Current decoder contracts | PTS, rotation, VFR, cancellation and corrupt-input checks |
| W2 FAKES | `core/vision/`, `core/tracking/` | DOMAIN | Deterministic synthetic fixtures explicitly marked DEMO |
| W3 UI-SYSTEM | Assigned UI system package | W1 UX audit | Tokens, components, accessibility, bidi, font-scale and screenshot checks |
| W3 UI-A/B/C | Disjoint screen packages | UI-SYSTEM and domain contracts | All requested states; verified screenshot evidence and accessibility |
| W4 PIPELINE/WIRING | `feature/processing/` and assigned feature packages | W2/W3 | Synthetic import-to-review-to-export integration, never real recognition |
| W4 E2E | Assigned test paths | Pipeline, UI and emulator lock | Execute full workflow and inspect exported data, no assertion retries |
| W5 SHOWCASE | Integrator: `screenshots/demo/`, `docs/DEMO.md`, report | W4, stable emulator | Inspect every capture; record walkthrough; accurately report unavailable checks |
| W6 recognition | Documentation only | Authorized data and model gate | Not authorized for a wider scope until separate validated licensing, data and device evidence; owner risk acceptance covers personal/non-commercial use |

Each package must state its exact owned paths, interfaces, tests, acceptance,
risks, and dependencies in its dispatch brief. A row is not a completion claim.
