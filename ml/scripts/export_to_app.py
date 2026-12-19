"""Copies the trained model into the Android app and writes the files used to check the Kotlin code.

Run after placing the Colab results in ml/output/model. Uses only the Python standard library.
"""
import csv
import json
import random
import shutil
import struct
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(Path(__file__).resolve().parent))
from text_cleaning import clean  # noqa: E402

MODEL = ROOT / "output" / "model"
APP = ROOT.parent / "app" / "src"
ASSETS = APP / "main" / "assets" / "model"
CHECKS = APP / "sharedTest" / "resources"


def escape(text):
    return text.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t")


def write_lines(path, lines):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("".join(line + "\n" for line in lines), encoding="utf-8", newline="\n")
    print(path.relative_to(ROOT.parent), len(lines), "lines")


def write_vocabulary(vocab):
    """Sorted pieces in the layout Tokenizer.kt reads: count, starts, ids, scores, letters."""
    control = {"<s>", "<pad>", "</s>", "<unk>", "<mask>"}  # a message must never produce these
    rows = sorted((piece.encode("utf-16-be"), i, score)
                  for i, (piece, score) in enumerate(vocab) if piece not in control)
    starts = [0]
    for piece, _, _ in rows:
        starts.append(starts[-1] + len(piece) // 2)
    data = struct.pack(f">i{len(starts)}i{len(rows)}i{len(rows)}f", len(rows), *starts,
                       *(i for _, i, _ in rows), *(score for _, _, score in rows))
    (ASSETS / "vocabulary.bin").write_bytes(data + b"".join(piece for piece, _, _ in rows))
    print("vocabulary.bin", len(rows), "pieces")


def main():
    ASSETS.mkdir(parents=True, exist_ok=True)
    shutil.copy(MODEL / "mobismish.onnx", ASSETS / "mobismish.onnx")

    tokenizer = json.loads((MODEL / "tokenizer.json").read_text(encoding="utf-8"))["model"]
    assert tokenizer["type"] == "Unigram" and tokenizer["unk_id"] == 3
    write_vocabulary(tokenizer["vocab"])

    settings = json.loads((MODEL / "model_settings.json").read_text())
    details = json.loads((ROOT / "results" / "training_details.json").read_text())
    write_lines(ASSETS / "settings.properties", [
        f"prefix={settings['prefix'].strip()}",
        f"maxTokens={settings['max_tokens']}",
        f"likelyScamFrom={details['e5_cutoff']!r}",
        f"suspiciousFrom={settings['suspicious_from']!r}",
        f"scamFrom={settings['scam_from']!r}",
    ])

    checks = json.loads((MODEL / "app_checks.json").read_text(encoding="utf-8"))
    write_lines(CHECKS / "model_checks.tsv",
                [f"{escape(c['text'])}\t{' '.join(map(str, c['ids']))}\t{c['score']!r}" for c in checks])

    # Raw messages with the cleaned text that Python produces.
    csv.field_size_limit(10**8)
    raw = []
    for path in (ROOT / "data/scam_shield/test.csv", ROOT / "data/indian_scam_sms/synthetic_audited.csv"):
        with open(path, encoding="utf-8", newline="") as file:
            texts = [r["text"] for r in csv.DictReader(file)]
        raw += random.Random(1).sample(texts, 300)
    raw += [
        "Call +91 98765 43210 or 9876543210.", "OTP 123456, see bit.ly/ab, mail a.b@c.com",
        "acc\u200bount bl\u200cocked 𝐚𝐜𝐜𝐨𝐮𝐧𝐭 ①②③④⑤ ½ ﬁn", "మీ అప్‌డేట్ http://sbi-kyc.xyz/అ?x=1 చూడండి",
        "क़लम ख़बर फ़ोन ९८७६५४३२१० १२३४५६", "உங்கள்\u00a0கணக்கு\u2003ரூ.5,000\u3000WWW.Example.com/A.b, ok",
        "a/c XX1234 12-12-2026 10:30 1 2 3 4 5 6 7 8 9 0 1", "பெயர்@example.com sbi.co.in@evil.com", "  \n\t ",
    ]
    write_lines(CHECKS / "cleaning_checks.tsv", [f"{escape(t)}\t{clean(t)}" for t in raw])


if __name__ == "__main__":
    main()
