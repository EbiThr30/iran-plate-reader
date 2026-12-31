# Emulator setup

The local emulator was installed in `C:\Users\EbiThr\tools\android-sdk`.

Verified setup:

- Emulator: API 36.1
- Package: `system-images/android-36.1/google_apis/x86_64`
- AVD: `Pixel_7_API_36`
- Headless start:

```powershell
$env:ANDROID_HOME = "C:\Users\EbiThr\tools\android-sdk"
& "$env:ANDROID_HOME\emulator\emulator.exe" -avd Pixel_7_API_36 -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect
& "$env:ANDROID_HOME\platform-tools\adb.exe" wait-for-device
& "$env:ANDROID_HOME\platform-tools\adb.exe" devices -l
```

The boot state can be checked with:

```powershell
adb shell getprop sys.boot_completed
```
