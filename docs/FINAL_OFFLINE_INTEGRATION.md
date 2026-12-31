# Offline integration from main 40923c1

PR #22 was already merged at this base. The older PR status in the historical logs is superseded. Existing owner installation, private storage, manual review, and offline permission boundaries remain in place.

## Integration decisions

- Reused the five launcher resources from #23 (also in #24). The base had no manifest icon. Kept the Glass theme and existing dashboard counts and routes.
- Ported Dot offline QA changes for theme persistence, video dismissal, error feedback, and local-only export picker requests. A document provider can independently sync. Choose a known on-device destination.
- Adapted #17 and Dot QA hygiene checks to this workflow. Untracked 23 gitlinks, 38 bin copies with corresponding source paths, two Kotlin error logs and one build report. The original inventory is available with `git ls-tree -r 40923c1`.
- Reviewed the historical Codex, Claude, Kilo and integration branches. Kept the newer main Room and cancellation safeguards. #20 covers historical evidence only. Excluded both feat branches containing model or auto-install work.
- Conflicting OCR detections cannot silently resolve by score. Review presentation isolates digits, letter and region. Search accepts Persian, Arabic and ASCII digits. Stored plate text and export values remain unchanged.

## Owner procedure

1. Use an authorized personal device and a build verified against this branch. Check the APK digest against its CI artifact. Do not remove existing data to solve signing mismatches.
2. If authorized, transfer your own iran_lpr_yolov8_640.onnx locally. Verify SHA-256 548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd. Do not commit or distribute it.
3. Open بیشتر → مدیریت مدل → انتخاب مدل آفلاین. The app checks the file and probes a blank frame before installing. A rejected file must stay rejected. The probe confirms runtime compatibility only.
4. Start a fresh camera session or reselect an authorized synthetic clip. Verify glyph order, review corrections and local exports against known input. Follow [phone checks](PHONE_TEST.md) for offline operation, permission denial, backgrounding, process recovery, physical memory and latency. No owner installation or physical-device acceptance was performed here.

## Evidence

Local checks passed for 70 Python tests, source model contract, repository hygiene, shell syntax and diff whitespace. Local Gradle could not retrieve its distribution. Consult Android CI for the exact revision before approving. Synthetic coverage alone cannot establish real recognition accuracy.
