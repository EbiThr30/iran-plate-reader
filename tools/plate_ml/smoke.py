"""One disposable CPU update and ONNX parity check using synthetic data only."""
import argparse
from pathlib import Path
import tempfile
import numpy as np
import torch

from train_crnn import Reader, render, step, export, check_font
from pelak_ml import digest

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("font", type=Path)
    args = parser.parse_args()
    font = args.font.read_bytes()
    check_font(font)
    torch.set_num_threads(2)
    torch.manual_seed(21)
    rng = np.random.default_rng(21)
    model = Reader()
    print("Synthetic CPU only, font SHA-256", digest(font))
    original = model.head.weight.detach().clone()
    print("CTC loss", step(model, torch.optim.AdamW(model.parameters()),
                           [render(font, rng) for _ in range(4)], rng, torch.device("cpu")))
    if torch.equal(original, model.head.weight):
        raise RuntimeError("No parameter update")
    with tempfile.TemporaryDirectory() as dest:
        report = export(model, Path(dest))
        print("PASS CPU step, ONNX checker, ORT blank and ramp parity. Bytes", report["size"])
