#!/usr/bin/env python3
"""Read public license declarations for governance review only.

This scanner never downloads weights or datasets, authenticates to gated
repositories, or sets a product approval. A declared code/model-card license
is evidence to review, not proof of weight or training-data permissions.
"""
from __future__ import annotations

import argparse
import concurrent.futures
import json
import re
from datetime import datetime, timezone
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.request import HTTPRedirectHandler, Request, build_opener

# Sources already referenced in the project's audit or supplied for review.
# Only official metadata API endpoints are contacted; artifact URLs, filenames
# and media are intentionally not gathered or emitted.
SOURCES = (
    ('model-card', 'Dibachain/Platrix'),
    ('model-card', 'hezarai/crnn-fa-license-plate-recognition-v2'),
    ('model-card', 'shalchianmh/Iran_license_plate_detection_YOLOv8m_onnx'),
    ('model-card', 'shahriarhd/iranian-car-plate-recognition-yolov8'),
    ('code-repository', 'AliAkrami1375/Platrix'),
    ('code-repository', 'hezarai/hezar'),
    ('code-repository', 'Megvii-BaseDetection/YOLOX'),
)
MAX_BYTES = 2 * 1024 * 1024


class NoRedirect(HTTPRedirectHandler):
    """Never follow a metadata response to another resource or artifact host."""
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def fetch_metadata(url: str, timeout: float) -> dict:
    # No tokens or user credentials are consulted. Limit reply size and reject
    # redirects; only public JSON metadata APIs selected by the caller are used.
    request = Request(url, headers={'Accept': 'application/json', 'User-Agent': 'license-governance-metadata/1.0'})
    with build_opener(NoRedirect()).open(request, timeout=timeout) as response:
        raw = response.read(MAX_BYTES + 1)
    if len(raw) > MAX_BYTES:
        raise ValueError('metadata response exceeds limit')
    data = json.loads(raw)
    if not isinstance(data, dict):
        raise ValueError('metadata is not an object')
    return data


def normalize_license(value: object) -> str | None:
    if not isinstance(value, str):
        return None
    value = value.strip().lower().replace('_', '-')
    return value if re.fullmatch(r'[a-z0-9][a-z0-9.+-]{0,80}', value) and value not in {'none', 'unknown', 'noassertion', 'n/a'} else None


def interpret(kind: str, repo: str, data: dict) -> dict:
    if kind == 'model-card':
        card = data.get('cardData')
        card = card if isinstance(card, dict) else {}
        license_id = normalize_license(card.get('license')) or normalize_license(data.get('license'))
    else:
        license_obj = data.get('license')
        license_obj = license_obj if isinstance(license_obj, dict) else {}
        license_id = normalize_license(license_obj.get('spdx_id'))
    # A tag (even MIT or Apache) can never settle the project's rights gate.
    # Unknown, custom and ambiguous declarations remain explicit review items.
    status = 'DECLARED' if license_id and license_id not in {'other', 'custom', 'see-license'} else 'NOT_ESTABLISHED'
    return {'kind': kind, 'source': repo, 'declared_license': license_id,
            'metadata_status': status, 'rights_decision': 'PENDING'}


def scan_source(kind: str, repo: str, timeout: float) -> dict:
    url = (f'https://huggingface.co/api/models/{repo}' if kind == 'model-card'
           else f'https://api.github.com/repos/{repo}')
    try:
        return interpret(kind, repo, fetch_metadata(url, timeout))
    except (HTTPError, URLError, TimeoutError, ValueError, OSError) as exc:
        # Do not turn unavailable metadata into a negative licensing decision,
        # and do not copy exception strings that may include private URLs.
        detail = f'HTTP {exc.code}' if isinstance(exc, HTTPError) else type(exc).__name__
        return {'kind': kind, 'source': repo, 'declared_license': None,
                'metadata_status': f'UNAVAILABLE ({detail})', 'rights_decision': 'PENDING'}


def markdown(results: list[dict]) -> str:
    def cell(v):
        return str(v or 'NOT FOUND').replace('|', '\\|').replace('\n', ' ')
    lines = ['# License declaration metadata scan', '',
             f'Generated: {datetime.now(timezone.utc).isoformat(timespec="seconds")}', '',
             'Publisher metadata only. No weights/datasets were downloaded or inspected. '
             'All rights decisions remain PENDING regardless of the declaration.', '',
             '| Source | Kind | Declared license | Metadata status | Rights decision |',
             '|---|---|---|---|---|']
    for r in results:
        lines.append('| ' + ' | '.join(cell(r[k]) for k in ('source','kind','declared_license','metadata_status','rights_decision')) + ' |')
    lines += ['', 'No artifact byte hash, training-data provenance, legal clearance, compatibility, '
              'recognition accuracy, latency or phone RAM was verified by this scan. '
              'The app model gate and `LICENSE_DECISION.md` are unchanged.', '']
    return '\n'.join(lines)


def main(argv=None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--report', type=Path, help='optional path for the metadata-only Markdown report')
    parser.add_argument('--timeout', type=float, default=12)
    args = parser.parse_args(argv)
    if not 0 < args.timeout <= 60:
        parser.error('timeout must be in (0, 60] seconds')
    with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:
        results = list(pool.map(lambda s: scan_source(*s, args.timeout), SOURCES))
    report = markdown(results)
    print(report)
    if args.report:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(report, encoding='utf-8')
    # Partial/unavailable scans are not silent successes.
    return int(any(r['metadata_status'].startswith('UNAVAILABLE') for r in results))


if __name__ == '__main__':
    raise SystemExit(main())
