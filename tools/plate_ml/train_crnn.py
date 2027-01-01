"""Private reader training from scratch. No test partition access in this module."""
from io import BytesIO
from pathlib import Path
import platform

import numpy as np
from fontTools.ttLib import TTFont
import onnx
from PIL import Image, ImageDraw, ImageFont, ImageFilter, __version__ as pillow_version
import torch
from torch import nn

from pelak_ml import LABELS, PASSENGER, crop, decode, digest, image, inference, require, session, target

BLANK = len(LABELS)
LETTERS = [c for c in LABELS[10:] if c in PASSENGER]
BATCH_REAL = 8


class Reader(nn.Module):
    def __init__(self):
        super().__init__()
        self.stem = nn.Sequential(
            nn.Conv2d(1, 32, 3, padding=1), nn.BatchNorm2d(32), nn.ReLU(), nn.MaxPool2d(2),
            nn.Conv2d(32, 64, 3, padding=1), nn.BatchNorm2d(64), nn.ReLU(), nn.MaxPool2d(2),
            nn.Conv2d(64, 96, (8, 2)), nn.BatchNorm2d(96), nn.ReLU())
        self.rnn = nn.LSTM(96, 96, bidirectional=True, batch_first=True)
        self.head = nn.Linear(192, BLANK + 1)

    def forward(self, gray):
        columns = self.stem(gray).squeeze(2).transpose(1, 2)
        return self.head(self.rnn(columns)[0])


def check_font(font):
    with TTFont(BytesIO(font)) as face:
        glyphs = face.getBestCmap()
        required = LETTERS + [chr(ord("۰") + i) for i in range(10)]
        require(glyphs and all(ord(c) in glyphs for c in required), "Incomplete font coverage")


def render(font, rng):
    text = "".join(str(rng.choice(LETTERS if k == 2 else list(LABELS[:10]))) for k in range(8))
    plate = Image.new("L", (384, 96), 245)
    draw = ImageDraw.Draw(plate)
    draw.rectangle((0, 0, 383, 95), outline=12, width=3)
    draw.rectangle((4, 4, 28, 91), fill=55)
    draw.line((292, 0, 292, 96), fill=20, width=3)
    face = ImageFont.truetype(BytesIO(font), int(rng.integers(49, 62)))
    for i, val in enumerate(text):
        glyph = chr(ord("۰") + int(val)) if val.isdigit() else val
        # Draw separately so the Persian letter cannot reorder neighboring digits.
        draw.text((50 + 43*i + int(rng.integers(-2, 3)), 46 + int(rng.integers(-4, 5))),
                  glyph, font=face, anchor="mm", fill=12)
    return plate.resize((128, 32), Image.Resampling.LANCZOS), text


def augment(plate, rng):
    transformed = plate.rotate(float(rng.uniform(-3, 3)), Image.Resampling.BILINEAR,
                               translate=tuple(map(int, rng.integers(-2, 3, 2))), fillcolor=130)
    transformed = transformed.filter(ImageFilter.GaussianBlur(float(rng.uniform(0, 1.15))))
    values = np.asarray(transformed) * rng.uniform(.55, 1.2) + rng.normal(0, rng.uniform(0, 12), (32, 128))
    return np.clip(values, 0, 255).astype(np.float32)/255


def step(net, optimizer, samples, rng, device):
    inputs = torch.from_numpy(np.stack([augment(im, rng) for im, _ in samples])[:, None]).to(device)
    ids = torch.tensor([[LABELS.index(c) for c in text] for _, text in samples], dtype=torch.long)
    optimizer.zero_grad(set_to_none=True)
    logits = net(inputs).log_softmax(2).transpose(0, 1)
    loss = nn.functional.ctc_loss(logits, ids.to(device), [31]*len(samples), [8]*len(samples), blank=BLANK)
    require(torch.isfinite(loss).item(), "Nonfinite loss")
    loss.backward()
    nn.utils.clip_grad_norm_(net.parameters(), 5., error_if_nonfinite=True)
    optimizer.step()
    return float(loss.detach().item())


@torch.no_grad()
def export(net, run):
    net.eval().cpu()
    blank = torch.zeros(1, 1, 32, 128)
    payload = BytesIO()
    torch.onnx.export(net, blank, payload, opset_version=17, input_names=["gray"], output_names=["logits"])
    raw = payload.getvalue()
    require(0 < len(raw) <= 16_000_000, "Reader exceeds app limit")
    onnx.checker.check_model(raw)
    ort = session(raw)
    require(len(ort.get_inputs()) == 1 and ort.get_inputs()[0].shape == [1, 1, 32, 128]
            and ort.get_inputs()[0].type == "tensor(float)", "Wrong input contract")
    for probe in (blank, torch.linspace(0, 1, blank.numel()).reshape_as(blank)):
        actual = inference(ort, probe.numpy(), (1, 31, 33))
        np.testing.assert_allclose(actual, net(probe).numpy()[0], atol=1e-5, rtol=1e-4)
    with (run/"candidate.onnx").open("xb") as out:
        out.write(raw)
    return dict(sha256=digest(raw), size=len(raw), opset=17, ort="1.22.0", alphabet=LABELS, blank=BLANK)


def real(root, row):
    im = image(root, row)
    return crop(im, target(im, row)), row["text"]


@torch.no_grad()
def validate(net, root, rows, device):
    net.eval()
    exact = 0
    for row in rows:
        plate, text = real(root, row)
        x = torch.from_numpy(np.array(plate, dtype=np.float32)[None, None]/255).to(device)
        exact += int(decode(net(x).cpu().numpy()[0]) == text)
    return exact


def train(root, run, seed, epochs, rows, val, font, grants):
    require(torch.cuda.is_available() and "GTX 1070" in torch.cuda.get_device_name(0)
            and torch.cuda.get_device_capability(0) == (6, 1), "Requires GTX 1070 with CUDA")
    check_font(font)
    device = torch.device("cuda:0")
    torch.manual_seed(seed)
    rng = np.random.default_rng(seed)
    net = Reader().to(device)
    optimizer = torch.optim.AdamW(net.parameters(), lr=1e-3)
    history, best, weights = [], -1, None
    for epoch in range(1, epochs+1):
        net.train()
        order = rng.permutation(len(rows))
        losses = []
        for offset in range(0, len(rows), BATCH_REAL):
            samples = [real(root, rows[i]) for i in order[offset:offset+BATCH_REAL]]
            synthetic = [render(font, rng) for _ in range(len(samples))]
            losses.append(step(net, optimizer, samples + synthetic, rng, device))
        exact = validate(net, root, val, device)
        history.append(dict(epoch=epoch, train_loss=float(np.mean(losses)), val_exact=exact))
        if exact > best:
            best, best_epoch = exact, epoch
            weights = {k: v.detach().cpu().clone() for k, v in net.state_dict().items()}
    net.load_state_dict(weights)
    return dict(export=export(net, run), seed=seed, history=history, selected_epoch=best_epoch,
                real_frames_per_epoch=len(rows), generated_frames_per_epoch=len(rows), val_frames=len(val),
                approvals=grants, font_sha256=digest(font), trainer_sha256=digest(Path(__file__).read_bytes()),
                python=platform.python_version(), numpy=np.__version__, pillow=pillow_version, onnx=onnx.__version__,
                torch=torch.__version__, cuda=torch.version.cuda, gpu=torch.cuda.get_device_name(0))
