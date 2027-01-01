#!/usr/bin/env python3
"""Fail CI if the committed tree accidentally includes local gitlinks or restricted files.

This checks Git tree metadata only. It never opens model files, secrets or user
media, never downloads anything, and never deletes or modifies a checkout.
"""
from __future__ import annotations

import subprocess
import sys
from pathlib import PurePosixPath

MODEL_SUFFIXES = {'.onnx', '.tflite', '.pt', '.pth', '.safetensors', '.ckpt', '.torchscript'}
CREDENTIAL_SUFFIXES = {'.jks', '.keystore', '.p12', '.pfx'}
LOCAL_CONFIG_NAMES = {'.env', 'local.properties'}


def violations(tree: bytes) -> list[tuple[str, str]]:
    """Parse NUL-delimited `git ls-tree -r -z HEAD`, including spaced filenames."""
    if tree and not tree.endswith(b'\0'):
        raise ValueError('incomplete Git tree listing')
    results = []
    for entry in tree.split(b'\0')[:-1]:
        try:
            header, raw_path = entry.split(b'\t', 1)
            mode, kind, object_id = header.split(b' ')
            if (not raw_path or len(object_id) != 40
                    or any(byte not in b'0123456789abcdefABCDEF' for byte in object_id)
                    or mode not in {b'100644', b'100755', b'120000', b'160000'}):
                raise ValueError('invalid tree entry')
            if (mode == b'160000') != (kind == b'commit') or kind not in {b'blob', b'commit'}:
                raise ValueError('unexpected tree object type')
        except ValueError as exc:
            raise ValueError('malformed Git tree listing') from exc
        path = raw_path.decode('utf-8', errors='surrogateescape')
        name = PurePosixPath(path.casefold())
        if mode == b'160000':
            results.append(('unexpected gitlink/nested checkout', path))
        elif name.suffix in MODEL_SUFFIXES:
            results.append(('restricted model binary', path))
        elif name.suffix in CREDENTIAL_SUFFIXES or name.name in LOCAL_CONFIG_NAMES:
            results.append(('local credential/config file', path))
        elif any(part in {'.gradle', '.kotlin', 'build', 'bin', '__pycache__'} for part in name.parts[:-1]):
            results.append(('generated build/cache path', path))
        elif name.parts[:2] in {('data-collection', 'private'), ('data', 'eval')}:
            results.append(('private data path', path))
    return results


def main() -> int:
    try:
        tree = subprocess.check_output(['git', 'ls-tree', '-r', '-z', 'HEAD'])
        problems = violations(tree)
    except (subprocess.CalledProcessError, OSError, ValueError) as exc:
        print(f'Repository hygiene could not complete ({type(exc).__name__})', file=sys.stderr)
        return 2
    for category, path in problems:
        # repr escapes newlines and control characters without reading file contents.
        print(f'BLOCKED: {category}: {path!r}', file=sys.stderr)
    if problems:
        print(f'{len(problems)} prohibited tree entries; review, do not delete local folders blindly.', file=sys.stderr)
        return 1
    print('Repository hygiene PASS: no unexpected gitlinks, restricted model binaries, named credentials, generated caches or private-data paths.')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
