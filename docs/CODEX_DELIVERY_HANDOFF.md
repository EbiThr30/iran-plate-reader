# PR #19 review — NOT ACCEPTED / NOT MERGED

Review date: 2026-12-31. This is a read-only evidence review recorded on an independent documentation branch. It does not activate a model, authorize a release, or change main.

- Observed main: `21436426c7e5d3e34cca7021b0e060a3e9d55e31`; exact main [CI #155](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52868437258) passed 273 JVM, 58 Python, 45 synthetic emulator tests and 24 screenshots. That is the existing model-blocked engineering baseline, not evidence for PR #19.
- [PR #19](https://github.com/EbiThr30/iran-plate-reader/pull/19) was open at head `2074cc14fba9746a95740f172fd8993500c050c0`. Body referenced an earlier commit `dba63ab`; reviewed evidence relates to the actual head.
- The owner personal/non-commercial risk-acceptance record is documentary, not a publisher license or independent authorization of weight/data rights. The proposed PR replaces the hard rights block while upstream rights are still NOT VERIFIED. No approval or merge occurred.

## Exact PR CI evidence

| Run | Observed jobs/status | Qualification |
|---|---|---|
| [#174 push](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52874233451) | build-test-lint FAILED; dataset/local-agent passed; synthetic-emulator SKIPPED | Kotlin compile failed; unit test totals were zero. |
| [#175 PR](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52874239754) | build-test-lint FAILED; dataset/local-agent passed; synthetic-emulator SKIPPED | Kotlin compile failed; zero executed JVM tests. |
| [Runtime report](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52874239744) | report and guard jobs success | Actual model execution explicitly SKIP; no model asset, inference not measured. |
| [Artifact contract report](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52874239756) | report and guard jobs success | Actual artifact validation explicitly SKIP; no approved artifact exists in repo. |

## Guard and evidence review

- Main hard rights block remains intact. PR #19 changes model activation, installation and associated gate workflows; the prior hard block is not preserved on the proposed head. A consent preference is not independent rights clearance.
- The file-level comparison showed no added weight binary or dataset; this was a metadata-only observation, not an inspection of model bytes or a validation of content. Manifest was not listed among changed files.
- Other proposed runtime safeguards have not been independently demonstrated on this PR head: compilation failed and instrumentation did not run. Do not equate proposed guards or green reporting jobs with actual execution.
- No parent aggregator was specified or authorized; no submodule pin was changed.
- No new APK or post-merge suite exists because there was no merge. No model file was downloaded or executed.

## Outstanding status

Upstream weight and training/evaluation-data rights: NOT VERIFIED. Actual model, recognition accuracy, inference latency, physical-phone RAM and full S21 acceptance: NOT MEASURED. Model activation and production release remain BLOCKED. Existing offline nonidentifying synthetic phone QA remains available with the previously verified model-blocked candidate; see [PHONE_TEST.md](PHONE_TEST.md).

## خلاصه فارسی

- PR #19 روی SHA واقعی بررسی شد اما CI قرمز است.
- دو اجرا پیش از تست در کامپایل شکست خوردند؛ صفر تست JVM و Emulator SKIPPED.
- دو گزارش مدل فقط SKIP ثبت کرده‌اند؛ اجرای واقعی اثبات نشده.
- حقوق upstream وزن/داده NOT VERIFIED؛ پذیرش ریسک مالک جایگزین مجوز نیست.
- main دست‌نخورده، گیت محفوظ؛ هیچ وزن یا داده‌ای دریافت نشده است.
- نتیجه فعلی: عدم پذیرش این PR؛ تست فیزیکی S21 و اعتبارسنجی مستقل هنوز باز.
