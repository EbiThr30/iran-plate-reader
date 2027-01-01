# Data collection (P3)

For the Platrix vehicle-disjoint train/val/test workflow, follow the [private dataset guide](PELAK_DATA.md). The older recording manifest below is a separate format.

Status: tooling in progress. No permissioned, labeled dataset or measured
condition statistics have been provided, so P3 is not complete.

Keep actual video, images, annotations, completed manifests and consent records
outside the repository in a controlled location. The checked-in
`dataset_manifest.csv` is an empty schema template. The ignored `private/`
directory is available for local work, but access controls and backups remain
the operator's responsibility. Do not copy reference screenshots or recordings
into the dataset without documented authorization.

## Validation and splitting

The tool uses the Python 3 standard library. Run from the repository root:

```powershell
python .\data-collection\dataset_tool.py validate --manifest 'C:\dataset\manifest.csv' --root 'C:\dataset'
python .\data-collection\dataset_tool.py split --manifest 'C:\dataset\manifest.csv' --root 'C:\dataset' --output 'C:\dataset\split.csv' --seed 2026
python .\data-collection\dataset_tool.py validate --manifest 'C:\dataset\split.csv' --root 'C:\dataset'
python -m unittest discover -s .\data-collection\tests -v
```

Replace example paths with actual authorized locations. Both commands require
all media/annotation paths to resolve to files beneath the dataset root.
`validate` checks schema, references, hashes, basic annotation geometry, allowed
conditions and split consistency; it prints aggregate and per-split frame counts
per condition without printing plate text, URIs or file paths. `split` requires at least three
recordings, refuses existing assignments and existing output files, orders
recordings by a seeded stable hash and assigns roughly 70/15/15 by recording,
with at least one recording in validation and test. All videos and frames sharing
a recording ID stay together. Record Python version and seed with the
dataset. Check resulting condition distributions and rebalance deliberately if
needed without ever splitting the same source video across sets. Split assignment
uses a stable seed-and-recording hash ordering, and the output rows are
canonically ordered, so the same records and seed produce byte-for-byte identical
CSV output regardless of input row order. Validation reports frame, image-file,
video and recording counts plus controlled-condition counts. Approved permission
status is reported as a custodian assertion only; the tool does not verify the underlying
permission documents, and any non-approved status prevents validation and
splitting.

Checksums catch exact duplicate videos and identical frames shared across
different video IDs, but cannot detect re-encoded copies, adjacent clips from
the same recording, near duplicates, location/time correlation, or incorrect
labels. Duplicate annotation objects with the same type and box are rejected.
Group related footage manually and independently audit all splits.
The tool does not verify that an image is decodable, that annotation geometry
matches visible content, or that a license/permission is legally valid.
`permission_status=approved` is an assertion by the dataset custodian, not
proof; a qualified reviewer must inspect the referenced authorization and
license before data use. Never print or commit private data while doing so.

See [labeling_guide.md](labeling_guide.md) for the schema and annotation rules.
On Windows, `Get-FileHash -Algorithm SHA256 <video-path>` can compute the source
video checksum; record its lowercase hexadecimal value without sharing the path.
