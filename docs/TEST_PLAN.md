# Test plan

Status: stub. Per-phase test requirements from spec v1.1:

- P1: navigation, theme persistence.
- P2: metadata, PTS monotonicity, corrupt file, long video, rotation-metadata video, variable-frame-rate video; phone-camera permissions, lifecycle, timestamps and resource release.
- P4.3: converted vs reference model on golden images — decoded strings and logits within documented tolerance (CRNN/CTC decoding checked). No unvalidated conversion ships.
- P5: synthetic multi-vehicle, occlusion; ID switches, fragmentation.
- P6: golden-image detector tests, device benchmark.
- P7: per-plate-type parser tests (passenger, motorcycle, other), ambiguous characters, exact-plate benchmark.
- P8: repeated frames, contradictory OCR, two vehicles with same reading stay separate.
- P9: migration, repository, process-death recovery, officer decisions and batch-code audit.
- P10: CSV/XLSX round trip incl. empty and ambiguous results; manual ZIP export, record-to-image association and partial failures against the agreed text schema.
- P11: >= 2 real devices; airplane mode, low storage, backgrounding, process death, rotation, theme change during processing, export interruption.

Rule: a test is reported as passed only if it was actually run; state what could not be run.
