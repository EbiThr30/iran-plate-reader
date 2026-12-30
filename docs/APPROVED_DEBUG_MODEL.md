> **PENDING — the workflow below is historical guidance, not authorization.**
> The current app and build reject activation/staging until a separately reviewed
> model/data rights decision. See LICENSE_DECISION.md.

# Approved model in a private debug APK

The normal APK does **not** contain model weights. A licensed and cleared copy of
the **exact existing** model can be included in a private debug APK without
committing the binary to Git. Release variants do not include this generated
folder and still cannot open the Debug model.

## Clearance comes first

The [card at the pinned revision](https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8/raw/7f974565b3eee64b2b1ec21ee37a6c471237a6/README.md)
marks the model MIT, but does not document the initial checkpoint lineage or
the training/evaluation-data permissions. The [project model gate](MODEL_GATE_DECISION.md)
remains active. A SHA match establishes identity, not permission or quality.
Do not enable bundling until the weight, upstream rights, data permissions,
and the intended private distribution scope are documented and approved.

After clearance, prepare a **public** UTF-8 notice with attribution and any
required notices and permissions. Do not copy confidential contract text or
personal information into this file. It must include the exact SHA and actual
reference lines; placeholders below are descriptive, not approval:

```text
sha256=548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd
weights-rights-reference=<documented reference for this binary and its upstream checkpoint>
dataset-rights-reference=<documented reference covering the training/evaluation data>
```

With JDK 17 and Android SDK configured, build from PowerShell:

```powershell
. .\scripts\env.ps1
.\gradlew.bat :app:assembleDebug "-PlpiApprovedModel=C:\approved\iran_lpr_yolov8_640.onnx" "-PlpiPublicModelNotice=C:\approved\PUBLIC-NOTICE.txt"
```

Without both local options, Gradle does not put weights in the APK. With
them, Gradle rejects the wrong binary, missing evidence-reference fields, or
oversized inputs. The build check is not a legal review; verify the evidence
outside the build. The debug app checks the bytes again, then caches a valid
bundled file in app-private storage on first use; it never downloads a model.
A regular debug APK still supports selecting the approved pinned model from
the device. For distribution, record the exact revision and APK SHA-256.

## Accuracy comes from measurement

Freeze authorized held-out videos by recording before any tuning. Record plate
passage and text ground truth separately; count misses, extra tracks,
duplicates and wrong text, without counting manual corrections as OCR hits.
Use the Factory kit's `evals/ACCURACY_PROTOCOL.md` and `scripts/quality.py`
for daytime, nighttime, and all mandatory groups. Compare threshold/sampling
choices on a separate development split before testing the final model once
on the held-out split. Record Android runtime, thermal behavior, and room for
evidence/ZIP files in a long-video test. Synthetic decoding and a low rate on
a different benchmark do not establish this app's error rate.
