# Legacy system reference review

> Current status: owner risk acceptance is SIGNED 2026-12-31 for personal,
> non-commercial use; the app is owner-enabled with a user-installed,
> SHA-pinned model and no bundled weights. Real accuracy, latency and RAM are
> NOT MEASURED. This legacy review remains reference-only and does not authorize
> new scope.

Status: **reference observations; some requirements are still unresolved**.
The user wants the new project to cover the previous system as well as the
existing requirements. Agreed changes to the earlier exclusions are recorded in
[SPEC_v1.2.md](SPEC_v1.2.md); remaining details must not be inferred.

## Evidence and limits

- Reviewed nine distinct supplied photographs; two were supplied twice.
- Reviewed sampled visual frames from the supplied approximately one-minute video,
  including the review dialog. Video audio and every intervening frame were not
  reviewed. Text in some photographs is obscured or not reliably legible.
- The reference video has an audio stream. It was not played or transcribed;
  audio behavior is not a stated product requirement, and the track may contain
  personal information.
- Visible screens demonstrate interface elements, not necessarily their actual
  behavior, APIs, accuracy, authorization model, or successful operation.
- The reference media contain sensitive information. Do not copy actual plate
  numbers, camera addresses, credentials, tokens, location identifiers, or images
  into source, documentation, tests, logs, or packaged assets. Use synthetic
  examples and separately approved, permissioned test data.

## Observed capabilities and traceability

| Reference evidence | Visible capability | Current plan / gap |
|---|---|---|
| Dashboard photo and video | Dashboard, camera/server/GPS status, counts and evidence panels | P1 covers a mock dashboard; live status and integrations are not specified. Displayed accuracy is not proof of actual accuracy. |
| Video review dialog | Vehicle image, plate crop/text, category and location fields, approve/reject controls | P9 covers human review and audit trail; category/location workflow and exact decision semantics need specification. |
| Report photos | Results table, plate/status/category/address/date filters, count and export action | P9–P10 cover review/export; filter fields, calendar, statuses and export schema need agreement. |
| General-settings photos | Night/touch/plate-identification and automatic-send switches; output, resolution, GPS and server settings | Some overlap with P1/P10/P11; device-specific settings and external sending are not specified. Labels alone do not establish behavior. |
| Camera-settings photo | Four directional camera configuration fields, apparently RTSP | RTSP and multi-camera are explicitly outside v1.1. Device capabilities, source security, concurrency and offline behavior are unresolved. |
| Categories photo | A list of violation categories with add/edit/delete and capture-mode information | Violation/enforcement functionality is explicitly outside v1.1; required rules and human decision process need clarification. |
| Vehicle-list photo | A separate vehicle list with type, plate and add action | The reference appears to describe a stolen-vehicle list; membership source, purpose, access and safeguards are unspecified. Blacklists are outside v1.1. |
| Account photo and side menu | Password-change fields and application lock | Authentication, lock behavior, recovery and access roles are not specified. |

These are observations, not a guarantee of feature completeness. Ask for clearer
screens or descriptions where labels, hidden workflows, notifications, data
formats, or functionality are not visible.

## User decisions recorded

- Android is the first target; PC support for Windows and/or Linux is intended
  later. PC architecture and delivery are not yet specified.
- The Android app must accept video files and support live capture with the
  phone's camera.
- Offline-first operation is preferred; server connectivity is not an immediate
  prerequisite.
- An officer decides whether a violation applies and assigns violation codes in
  batches. The deliverable is a ZIP with a text file referencing vehicle images,
  violation, address and time; Android save/share is manual. Exact text syntax
  and filenames remain to be agreed.
- The four external/network cameras are deferred until after the first Android release.

## Decisions needed before replanning

1. Actual Android device types and GPS interfaces; eventual PC operating systems
   and hardware. Android comes first.
2. Whether and how vehicle-list features are required; eventual authorized
   server and documented API.
3. The exact batch text syntax and filenames; define permissions, audit,
   retention and failure handling.
4. Preserve current offline file-processing, review, CSV/XLSX and image-export
   requirements, which have not been withdrawn.

After decisions, reconcile the specification, threat model and privacy policy;
revise the roadmap and phase gates together, and add acceptance tests for each
approved capability. Keep model/data licensing, P4 validation, human review and
real-device QA explicit. Never infer an existing system's performance or claim
feature parity from screenshots alone.
