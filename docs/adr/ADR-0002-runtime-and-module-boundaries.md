# ADR-0002: Runtime and replaceable module boundaries

- **Status:** Accepted for architecture; runtime remains provisional until P4.3/P11
- **Scope:** P0

## Decision

Keep Android UI, use cases, and processing engines separate. The `app` module owns the Activity, navigation, UI and composition root. `core` contains platform-independent models and replaceable media, detector, tracker, OCR, fusion, database, export and security interfaces/adapters. `feature` groups project, processing, review and export flows. UI calls use cases; no inference runs in Activity or Composable code.

Use ONNX Runtime as the initial mobile inference candidate because it shares a model format with the Python evaluation harness and supports the P4.3 converted-vs-reference comparison. Preserve a replaceable runtime boundary so LiteRT/TFLite can be evaluated without changing domain interfaces. Final selection depends on P4.3 numerical parity and P11 real-device benchmarks.

Do not add a dependency injection framework for the empty P0 app. A small manual composition root is sufficient until real modules and dependencies justify a DI container.

## Consequences

- Model/runtime integrations can be swapped behind typed interfaces.
- Raw outputs and source PTS timestamps remain in domain data.
- Runtime selection is not a claim of performance or production accuracy.
