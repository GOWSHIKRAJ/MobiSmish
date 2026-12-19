"""Downloads the public datasets (both CC BY 4.0) at fixed versions and records their checksums."""
import hashlib
import json
import urllib.request
from pathlib import Path

DATA = Path(__file__).resolve().parent.parent / "data"
SOURCES = {
    "rasheq/scam-shield-sms": ("scam_shield", ["train.csv", "val.csv", "test.csv"]),
    "Ridham115/indian-scam-sms-synthetic-audited": ("indian_scam_sms", ["data/synthetic_audited.csv"]),
}


def get(url):
    request = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    with urllib.request.urlopen(request, timeout=120) as response:
        return response.read()


record_path = DATA / "sources.json"
record = json.loads(record_path.read_text()) if record_path.exists() else {}
for dataset, (folder, files) in SOURCES.items():
    revision = record.get(dataset, {}).get("revision") or json.loads(
        get(f"https://huggingface.co/api/datasets/{dataset}"))["sha"]
    entry = {"revision": revision, "licence": "CC BY 4.0", "sha256": {}}
    (DATA / folder).mkdir(parents=True, exist_ok=True)
    for name in files:
        content = get(f"https://huggingface.co/datasets/{dataset}/resolve/{revision}/{name}")
        target = DATA / folder / Path(name).name
        target.write_bytes(content)
        entry["sha256"][target.name] = hashlib.sha256(content).hexdigest()
        print(target, round(len(content) / 1e6, 2), "MB")
    record[dataset] = entry
record_path.write_text(json.dumps(record, indent=2))
