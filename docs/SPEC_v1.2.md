# Specification v1.2 — user-approved scope changes

This document records the user's decisions on 2026-12-18 and overrides
[SPEC_v1.1.md](SPEC_v1.1.md) only where explicitly stated. All other v1.1
requirements, privacy constraints, validation gates, and acceptance criteria
remain in force, except that the user later requested continuous development.
Report and validate each phase without pausing solely to request the next phase;
do not bypass technical GO/NO-GO gates or decisions that require user input.
Implementation remains in progress.

## Product and platforms

- Deliver Android first, offline-first. Windows and/or Linux PC support is
  intended later; its architecture and delivery phase are not decided.
- Support both user-selected video files and live capture from the Android
  device's camera. The four external/network cameras shown in the legacy
  reference are deferred, not required for the first Android release.
- Preserve the existing review, CSV/XLSX and image-export requirements; they
  have not been withdrawn. Offline use must not depend on a server.

## Officer-reviewed violation workflow

- Recognize vehicles and plates from the camera or video. The officer decides
  whether each vehicle should receive a violation and applies violation codes
  in a batch workflow. The system must not make or submit a violation decision
  in place of the officer.
- Support manual Android save/share of a ZIP containing a text file and vehicle
  images; the text references the images and records violation, address and
  time for each item. The exact text syntax, filenames and schema remain to be
  agreed. Do not invent compatibility with a receiving system.
- Preserve the original OCR and evidence alongside corrections and decisions.
  Keep low-confidence or ambiguous results reviewable; never fabricate or
  silently coerce a reading.
- Rules for selection, correction, authorization, audit, retention, export
  security and failures need detailed acceptance criteria before implementation.
  Do not auto-submit or claim a legally valid fine based on a model output.

## Phase impacts

- P1: mock the added source selection and officer review/batch flow without
  pretending camera processing or violation submission works.
- P2: add live phone-camera capture alongside the existing file decoder;
  document timestamp behavior and test permissions, lifecycle and resource
  release on real devices. Preserve file PTS and existing rotation/VFR tests.
- P3–P8: keep the dataset/license/GO-NO-GO gate, model validation and tracking
  invariants; evaluate authorized live-camera scenarios as well as file input.
- P9: add officer decisions, violation codes and batch operations with original
  evidence and audit history. Finalize the privacy/encryption decision first.
- P10: implement the agreed batch format and destination in addition to
  CSV/XLSX/images; test escaping, evidence association, partial failures and
  round trips against the approved contract.
- P11–P12: validate file and live capture, review and exports on at least two
  real devices; update privacy, security and operator documentation.

External multi-camera, server integration and PC support require separate
planning and requirements; the user's reference does not establish their API,
device capabilities, performance or authorization. See
[LEGACY_REFERENCE_REVIEW.md](LEGACY_REFERENCE_REVIEW.md).
