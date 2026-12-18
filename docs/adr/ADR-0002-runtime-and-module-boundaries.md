# ADR-0002: Runtime and replaceable module boundaries

- **Status:** Accepted for architecture; runtime remains provisional until evaluation and Android benchmarking
- **Scope:** P0

## Decision

Keep Android UI, use cases, and processing engines separate. The `app` module owns the Activity, navigation, UI and composition root. `core` contains platform-independent models and replaceable media, detector, tracker, OCR, fusion, database, export and security interfaces/adapters. `feature` groups project, processing, review and export flows. UI calls use cases; no inference runs in Activity or Composable code.

Use ONNX Runtime as an initial mobile inference candidate because it can share a model format with a Python evaluation harness. Preserve a replaceable runtime boundary so LiteRT/TFLite can be evaluated without changing domain interfaces. Final selection requires numerical parity and real-device benchmarks; no runtime is integrated or selected yet.

Do not add a dependency injection framework to the skeleton. A small manual composition root is sufficient until real modules and dependencies justify a DI container. `core:model` is the first configured shared module; it contains no domain models yet.

## Consequences

- Model/runtime integrations can be swapped behind typed interfaces.
- Raw outputs and source PTS timestamps remain in domain data.
- Runtime selection is not a claim of performance or production accuracy.
