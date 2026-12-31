# Screenshot testing

## Test locations

- JVM Compose screenshots: `app/src/test/java/com/example/iranplatereader/app/ui/ScreenshotTests.kt`
- Emulator screenshots: `app/src/androidTest`
- Baselines: `screenshots/baselines`
- Current screenshots and diffs: `screenshots/current`, `screenshots/diff`

## Record intentional baselines

```powershell
.\tools\run-screenshots.ps1 -Mode record
```

The result is written under `app/build/outputs/roborazzi` and also exposed through the
Gradle Roborazzi report. Review every changed image before accepting it.

## Verify

```powershell
.\tools\run-screenshots.ps1 -Mode verify
```

Verification fails on an image difference above the configured threshold. The report is copied
to `screenshots/report.html`.

## Compare

```powershell
.\tools\run-screenshots.ps1 -Mode compare
```

Use compare for diagnosis. Compare output is not acceptance.

## Add a screen

1. Navigate to the screen in a Compose test.
2. Assert the required semantic title or state.
3. Capture the root with `captureRoboImage("screen_name.png")`.
4. Record and inspect the baseline.
5. Add the test to the normal JVM test suite.
