# Device Test Plan

## Status

Not executable until at least one Android device or emulator is connected.
This document records the required manual and instrumented checks; it does not
claim that any of them passed.

## Live camera

1. Grant camera permission once and verify preview lifecycle.
2. Deny permission and verify a safe explanation with no crash.
3. Rotate the device and verify preview resumes.
4. Put the app in the background and foreground; verify resources stop/resume.
5. With the demo recognizer, verify that all detections are labeled fake.
6. Verify no private image or plate text is sent to a Cloud provider.
7. Test zoom range and unsupported-telephoto fallback; verify the selected
   lens where the device exposes that information.
8. Measure sampling, frame drops, peak memory, battery and thermal behavior
   during a sustained session on at least two real target devices.

## Video file

1. Select a short MP4 through SAF.
2. Verify metadata, rotation and PTS.
3. Pause, resume and cancel decoding.
4. Process a one-minute VFR/rotation fixture.
5. Reopen the app after process death and verify resume behavior.
6. Verify the original URI and evidence are not logged.

## Review and export

1. Edit one record's plate, violation and address.
2. Verify another record is unchanged.
3. Approve and reject records independently.
4. Export a selected set to ZIP.
5. Open the ZIP and verify CSV, JSON, XLSX, README and evidence.
6. Verify a missing evidence image is reported instead of silently exported.
7. Open the XLSX in an independent spreadsheet reader and inspect each embedded
   image and its association with the corresponding record.

## Recognition gate

The owner risk acceptance makes P4 GO for personal, non-commercial use on the owner's own devices. Real recognition claims still require measurement; any claim beyond that scope must remain clearly labeled as unverified or demo-only.
