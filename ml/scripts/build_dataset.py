"""Builds train.csv, val.csv and test.csv from all sources. Uses only the Python standard library.

label 1 = scam, label 0 = not scam (genuine messages and ordinary advertising).
"""
import csv
import hashlib
import json
import random
import sys
import zipfile
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(Path(__file__).resolve().parent))
from text_cleaning import clean  # noqa: E402

DATA = ROOT / "data"
OUT = DATA / "built"
COLUMNS = ["text", "label", "lang", "group", "topic"]
SCAM = {"scam": 1, "safe": 0, "spam": 0}
INDIAN_LANGS = {"hinglish": "hi-rom", "hi": "hi", "en": "en-IN", "ta_en": "ta-rom", "te_en": "te-rom",
                "bn_en": "bn-rom", "mr_en": "mr-rom"}


def row(text, label, lang, group, topic):
    return {"text": clean(text), "label": label, "lang": lang, "group": group, "topic": topic}


def order(text):
    """A fixed, random-looking order, so that the split never changes between runs."""
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def read_csv(path):
    csv.field_size_limit(10**8)
    with open(path, encoding="utf-8", newline="") as file:
        return list(csv.DictReader(file))


def scam_shield(name):
    """English. Emails are left out because the app only sees short messages."""
    channels = {"sms", "chat"} if name == "train" else {"sms"}
    return [row(r["text"], SCAM[r["label"]], "en", "english_" + r["origin"], r["family"] or "unknown")
            for r in read_csv(DATA / "scam_shield" / f"{name}.csv") if r["channel"] in channels]


def pieces(text):
    text = text.lower()
    return {text[i:i + 5] for i in range(max(1, len(text) - 4))}


def similar_groups(rows, limit=0.5):
    """Puts near-identical messages together so that they cannot be split between train and test."""
    parent = list(range(len(rows)))

    def root(i):
        while parent[i] != i:
            i = parent[i]
        return i

    grams = [pieces(r["text"]) for r in rows]
    for i in range(len(rows)):
        for j in range(i):
            a, b = grams[i], grams[j]
            if min(len(a), len(b)) < limit * max(len(a), len(b)):
                continue
            common = len(a & b)
            if common >= limit * (len(a) + len(b) - common):
                parent[root(i)] = root(j)
    groups = defaultdict(list)
    for i, r in enumerate(rows):
        groups[root(i)].append(r)
    return list(groups.values())


def split(groups, train, val):
    """Splits whole groups, separately for each language and label."""
    parts = {"train": [], "val": [], "test": []}
    strata = defaultdict(list)
    for group in groups:
        strata[(group[0]["lang"], group[0]["label"])].append(group)
    for key in sorted(strata):
        members = sorted(strata[key], key=lambda g: order(min(r["text"] for r in g)))
        total = sum(len(g) for g in members)
        done = 0
        for group in members:
            share = done / total
            name = "train" if share < train else "val" if share < train + val else "test"
            parts[name] += group
            done += len(group)
    return parts


def indian_synthetic():
    rows = [row(r["text"], SCAM[r["label"]], INDIAN_LANGS[r["language"]], "indian_synthetic", r["topic"])
            for r in read_csv(DATA / "indian_scam_sms" / "synthetic_audited.csv")]
    return split(similar_groups(rows), 0.7, 0.1)


BANKS = ["SBI", "HDFC Bank", "ICICI Bank", "Axis Bank", "Indian Bank", "Canara Bank", "PNB", "IOB"]
NAMES = {
    "ta": ["கார்த்திக்", "பிரியா", "முருகன்", "லட்சுமி", "சுரேஷ்"],
    "te": ["రవి", "లక్ష్మి", "సురేష్", "అనిత", "వెంకట్"],
    "hi": ["राहुल", "प्रिया", "सुरेश", "अनिता", "विकास"],
}


def fill(text, lang, rng):
    """Links, phone numbers and codes become markers straight away, so no real one is ever made up."""
    return text.format(
        bank=rng.choice(BANKS),
        amt=rng.choice(["450", "999", "1,250", "2,499", "3,000", "5,000", "8,640", "12,500"]),
        link="<URL>", phone="<PHONE_NUMBER>", otp="<NUMBER>",
        name=rng.choice(NAMES[lang]),
        date=f"{rng.randint(1, 28):02d}-{rng.randint(1, 12):02d}-2026",
    )


def written(lang):
    """The project's own examples. All versions of one sentence stay in the same part."""
    rng = random.Random(f"written-{lang}")
    groups = []
    for number, line in enumerate(open(DATA / "written" / f"{lang}.txt", encoding="utf-8"), 1):
        if not line.strip() or line.startswith("#"):
            continue
        fields = [part.strip() for part in line.split("|", 2)]
        if len(fields) != 3 or fields[0] not in ("scam", "safe"):
            raise ValueError(f"{lang}.txt line {number} is not 'label | topic | text'")
        versions = {fill(fields[2], lang, rng) for _ in range(4)}
        groups.append([row(v, SCAM[fields[0]], lang, "written_synthetic", fields[1]) for v in sorted(versions)])
    parts = split(groups, 0.5, 0.1)
    for name in ("val", "test"):  # one version each, so repeated sentences do not inflate the score
        seen, kept = set(), []
        owner = {r["text"]: i for i, g in enumerate(groups) for r in g}
        for r in parts[name]:
            if owner[r["text"]] not in seen:
                seen.add(owner[r["text"]])
                kept.append(r)
        parts[name] = kept
    return parts


def collected():
    """Real messages collected by the team. These are only ever used for testing."""
    rows = []
    folder = DATA / "real"
    for path in sorted(folder.glob("*.txt")):
        for number, line in enumerate(open(path, encoding="utf-8-sig"), 1):
            if not line.strip() or line.startswith("#"):
                continue
            fields = [part.strip() for part in line.split("|", 2)]
            if len(fields) != 3 or fields[0] not in ("scam", "safe"):
                raise ValueError(f"{path.name} line {number} is not 'label | language | text'")
            rows.append(row(fields[2], SCAM[fields[0]], fields[1], "real_collected", "collected"))
    return rows


def unique(rows, forbidden=frozenset()):
    """Drops repeats, texts used in another part, and texts that appear with both labels."""
    labels = defaultdict(set)
    for r in rows:
        labels[r["text"].lower()].add(r["label"])
    seen, kept = set(forbidden), []
    for r in rows:
        key = r["text"].lower()
        if r["text"] and len(labels[key]) == 1 and key not in seen:
            seen.add(key)
            kept.append(r)
    return kept


def main():
    parts = {name: scam_shield(name) for name in ("train", "val", "test")}
    for source in [indian_synthetic()] + [written(lang) for lang in ("hi", "ta", "te")]:
        for name in parts:
            parts[name] += source[name]
    parts["test"] += collected()

    parts["test"] = unique(parts["test"])
    test_texts = {r["text"].lower() for r in parts["test"]}
    parts["val"] = unique(parts["val"], test_texts)
    parts["train"] = unique(parts["train"], test_texts | {r["text"].lower() for r in parts["val"]})
    random.Random(42).shuffle(parts["train"])

    OUT.mkdir(parents=True, exist_ok=True)
    summary = {}
    for name, rows in parts.items():
        with open(OUT / f"{name}.csv", "w", encoding="utf-8", newline="") as file:
            writer = csv.DictWriter(file, COLUMNS)
            writer.writeheader()
            writer.writerows(rows)
        counts = Counter((r["group"], r["lang"], "scam" if r["label"] else "not scam") for r in rows)
        summary[name] = {" / ".join(key): count for key, count in sorted(counts.items())}
        print(f"\n{name}: {len(rows)} messages, {sum(r['label'] for r in rows)} scam")
        for key, count in summary[name].items():
            print(f"  {count:6}  {key}")
    (OUT / "summary.json").write_text(json.dumps(summary, indent=2), encoding="utf-8")

    with zipfile.ZipFile(ROOT / "mobismish_data.zip", "w", zipfile.ZIP_DEFLATED) as archive:
        for name in ("train.csv", "val.csv", "test.csv", "summary.json"):
            archive.write(OUT / name, name)
        archive.write(ROOT / "scripts" / "text_cleaning.py", "text_cleaning.py")
    print("\nWrote", ROOT / "mobismish_data.zip")


if __name__ == "__main__":
    main()
