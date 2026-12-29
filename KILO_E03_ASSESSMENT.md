# E03 External Camera Compatibility Assessment (Read-Only)

## Current Camera Implementation
- Uses CameraX `ImageAnalysis` with `STRATEGY_KEEP_ONLY_LATEST`
- Output format: YUV_420_888
- Frame processing: `CameraFrameSource` extends `SingleUseFrameSource`
- Rotation handling: `image.imageInfo.rotationDegrees` passed through as `FramePacket.rotationDegrees`
- No explicit camera selection (uses default rear camera via CameraX)

## External Camera Support Status: NOT IMPLEMENTED

### What Would Be Needed
1. **Camera Enumeration**: Use `CameraManager.getCameraIdList()` to enumerate available cameras
2. **External Camera Detection**: Check `CameraCharacteristics.LENS_FACING` for `LENS_FACING_EXTERNAL` (Android 11+ / API 30+)
3. **Camera Selection**: Pass `CameraSelector` with external lens facing to CameraX `bindToLifecycle`
4. **USB Camera Permission**: Android 11+ supports USB cameras via Camera2 API; requires `CAMERA` permission and possibly USB host permission
5. **Rotation Handling**: External cameras may report different rotation degrees; current code passes through `rotationDegrees` from `ImageProxy`

### Current Code Assessment
- `CameraFrameSource` uses `ImageAnalysis.Builder()` without explicit `CameraSelector`
- Default camera selection is implicit (rear-facing)
- No camera enumeration or selection logic exists
- `LiveCameraPreview.kt` and `CameraProcessingViewModel.kt` would need updates for camera selection UI

### Prerequisites
- E01 (phone camera) must be verified first — external camera depends on base camera functionality
- E04-E06 remain gated behind E01
- Requires authorized physical phone with USB camera for enumeration testing

### Device Checklist for E03 Verification
1. Android 11+ device (API 30+) with USB OTG support
2. USB camera (UVC-compliant) connected via OTG adapter
3. Camera enumeration via `CameraManager.getCameraIdList()`
4. Verify `LENS_FACING_EXTERNAL` in `CameraCharacteristics`
5. Verify CameraX binds to external camera without crash
6. Verify frame rotation and cropping work with external camera
7. Verify preview and analysis pipeline produce valid frames
8. Test on at least 2 different USB camera models

### Conclusion
**NO USB camera support can be claimed without enumeration on an authorized phone.**
Current codebase uses CameraX with default rear camera. External camera support requires new camera selection logic and device testing. E01 prerequisite must be satisfied first.

## Test Evidence
- No external camera tests exist
- No USB camera enumeration code exists
- E01 (phone camera) not yet verified (blocked on physical device)
