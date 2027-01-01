# Moving capture protocol

Use the S21 checklist on a permissioned, controlled route. A passenger operates the phone. Record measured speed near 30 km/h, camera mount, distance, angle, light and the app version. Make a separate calibration set for these comparisons. Never adjust thresholds on the frozen test passages.

1. With the camera stopped, select the existing 2, 5 or 10 samples/s cap. Begin at 10 for motion. CameraX keeps the latest frame and permits one inference at a time. Record observed cadence separately. At 30 km/h a vehicle travels about 0.83 m per 100 ms. A short visible interval or slow inference can prevent collecting five observations.
2. Compare matched passages with auto and the existing short request (2 ms and ISO 400 clamped to supported ranges). Record actual duration, ISO and AE in the sensor display. This is the latest capture result, not a timestamp match to a stored frame. Unknown fields must stay unknown. Check restoration on stop/restart. Report dark or blurred frames separately.
3. Independently assign each original review card to exactly one labeled passage. Preserve unresolved matches. Count distinct source timestamps in the review detail. Observed counts stored detections. Eligible applies the existing eight-slot vote confidence gate. Usable also requires stored, parser-valid, unchanged OCR. This is an OCR proxy, not evidence that the plate was read correctly.
4. For a missed passage count zero. For split tracks count the union of usable timestamps across attributed tracks, never their blind sum. Use independent ground truth to distinguish two vehicles from two tracks of the same vehicle. If attribution is unknown, mark the evaluation blocked. Report the distribution and zero count per condition before changing sampling, evidence or recognition parameters.
5. The existing unique spatial association, ambiguity rejection, quality selection and voting remain in place. Voting considers up to ten quality-ranked reads from fifteen recent eligible reads, needs at least five and can corroborate an observed valid candidate only. Every result needs human review. Thresholds have not been retuned.

No physical moving-pass measurements are available in this checkout.

### Calibration counts

Run `python benchmark/scripts/moving_frames.py PRIVATE.json` once per camera
setting on the separate calibration set. Supply a pre-registered roster,
an independently counted total of original cards and one entry per card.
Use opaque, globally unique IDs. For each passage use one source clock.
Copy only qualifying observation timestamps converted exactly to nanoseconds
from the original evidence. Never infer timestamps from a displayed count.
An unreadable card has an empty list. A missed passage stays on the roster.

```json
{"passages":{"p1":["day",true],"p2":["night",false]},
 "card_count":1,"tracks":{"t1":{"passage":"p1","usable_ns":[100,200]}}}
```

The boolean marks the moving cohort. Unresolved attribution, duplicate keys,
a card count mismatch or an absent cohort block completion (exit 2).
The histogram includes zero and deduplicates timestamps across split tracks.
The tool cannot verify roster completeness, timing or the reviewer's decisions.
Exit 0 describes complete input only. It never authorizes release or tuning.
