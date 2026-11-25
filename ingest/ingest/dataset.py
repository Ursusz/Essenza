"""Build the local catalog dataset: the Kaggle Fragrantica dataset, one transparent
PNG per perfume, and dataset/perfumes.csv linking every perfume to its image.

Run from the repository root:
    python3 ingest/ingest/dataset.py all                 # every step below
    python3 ingest/ingest/dataset.py kaggle              # download the Kaggle CSVs
    python3 ingest/ingest/dataset.py images [--limit N] [--rate 2]
    python3 ingest/ingest/dataset.py build               # write dataset/perfumes.csv

Every step can be re-run: existing files are skipped, so an interrupted image
download continues where it stopped.
"""

from __future__ import annotations

import argparse
import csv
import io
import re
import sys
import time
import unicodedata
import urllib.error
import urllib.request
import zipfile
from pathlib import Path

KAGGLE_URL = (
    "https://www.kaggle.com/api/v1/datasets/download/"
    "olgagmiufana1/fragrantica-com-fragrance-dataset?datasetVersionNumber=3"
)
IMAGE_URL = "https://fimgs.net/mdimg/perfume/o.{id}.png"
USER_AGENT = "Essenza-dataset/0.1 (university project, non-commercial)"
DEFAULT_DIR = Path(__file__).resolve().parents[2] / "dataset"

PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"
ID_RE = re.compile(r"-(\d+)\.html$")
# In the raw file the gender is glued to the brand: "9am Afnanfor women".
GENDER_SUFFIX_RE = re.compile(r"\s*for (women and men|women|men)$")

OUTPUT_FIELDS = [
    "fragrantica_id", "name", "brand", "country", "gender", "year",
    "rating_value", "rating_count", "top_notes", "middle_notes", "base_notes",
    "accords", "perfumers", "description", "url", "image_file",
]


def perfume_id(url: str) -> str | None:
    match = ID_RE.search(url.strip())
    return match.group(1) if match else None


def http_get(url: str, accept: str) -> bytes:
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT, "Accept": accept})
    with urllib.request.urlopen(request, timeout=60) as response:
        return response.read()


# --- Kaggle -----------------------------------------------------------------

def download_kaggle(root: Path, force: bool) -> None:
    out = root / "kaggle"
    targets = [out / "fra_cleaned.csv", out / "fra_perfumes.csv"]
    if not force and all(t.exists() for t in targets):
        print("kaggle: already downloaded, skipping (use --force to download again)")
        return
    out.mkdir(parents=True, exist_ok=True)
    print("kaggle: downloading archive ...")
    archive = http_get(KAGGLE_URL, "application/zip")
    with zipfile.ZipFile(io.BytesIO(archive)) as zf:
        for member in zf.namelist():
            name = Path(member).name  # never trust paths inside the archive
            if name.endswith(".csv"):
                (out / name).write_bytes(zf.read(member))
                print(f"kaggle: wrote {out / name}")


def read_cleaned(root: Path) -> list[dict[str, str]]:
    # fra_cleaned.csv is Windows-1252 and semicolon-separated, with decimal commas.
    with open(root / "kaggle" / "fra_cleaned.csv", encoding="cp1252", newline="") as f:
        return list(csv.DictReader(f, delimiter=";"))


def read_raw(root: Path) -> dict[str, dict[str, str]]:
    with open(root / "kaggle" / "fra_perfumes.csv", encoding="utf-8", newline="") as f:
        rows = csv.DictReader(f)
        return {pid: row for row in rows if (pid := perfume_id(row["url"]))}


# --- Images -----------------------------------------------------------------

def fetch_image(pid: str, image_dir: Path) -> str:
    """Download one image. Returns ok, missing, blocked, not_png or error."""
    status = "error"
    for attempt in range(1, 4):
        try:
            data = http_get(IMAGE_URL.format(id=pid), "image/png")
        except urllib.error.HTTPError as e:
            if e.code == 404:
                return "missing"
            status = "blocked" if e.code in (403, 429) else "error"
            time.sleep((30 if status == "blocked" else 5) * attempt)
            continue
        except (urllib.error.URLError, TimeoutError, ConnectionError):
            status = "error"
            time.sleep(5 * attempt)
            continue
        if not data.startswith(PNG_SIGNATURE):
            return "not_png"
        part = image_dir / f"{pid}.png.part"
        part.write_bytes(data)
        part.replace(image_dir / f"{pid}.png")
        return "ok"
    return status


def download_images(root: Path, limit: int | None, rate: float) -> None:
    rows = read_cleaned(root)
    # Most rated first, so a partial download already covers the popular perfumes.
    rows.sort(key=lambda r: -int(r["Rating Count"] or 0))
    ids = [pid for r in rows if (pid := perfume_id(r["url"]))]
    if limit:
        ids = ids[:limit]

    image_dir = root / "images"
    image_dir.mkdir(parents=True, exist_ok=True)
    missing_file = root / "images_missing.txt"
    known_missing = set(missing_file.read_text().split()) if missing_file.exists() else set()
    todo = [p for p in ids if p not in known_missing and not (image_dir / f"{p}.png").exists()]
    print(f"images: {len(ids)} perfumes, {len(ids) - len(todo)} already done or missing, "
          f"{len(todo)} to download at most {rate:g}/s")

    counts: dict[str, int] = {}
    blocked_in_a_row = 0
    started = time.monotonic()
    interval = 1.0 / rate
    for n, pid in enumerate(todo, 1):
        t0 = time.monotonic()
        status = fetch_image(pid, image_dir)
        counts[status] = counts.get(status, 0) + 1
        if status == "missing":
            with open(missing_file, "a") as f:
                f.write(pid + "\n")
        elif status != "ok":
            print(f"images: {pid} -> {status}")

        blocked_in_a_row = blocked_in_a_row + 1 if status == "blocked" else 0
        if blocked_in_a_row >= 5:
            print("images: the server keeps refusing (403/429), stopping. Re-run later to continue.")
            break

        if n % 250 == 0 or n == len(todo):
            elapsed = time.monotonic() - started
            eta_min = (len(todo) - n) * elapsed / n / 60
            print(f"images: {n}/{len(todo)} {counts} ~{eta_min:.0f} min left", flush=True)
        time.sleep(max(0.0, interval - (time.monotonic() - t0)))
    print(f"images: finished {counts}")


# --- Linking ----------------------------------------------------------------

def _key(text: str) -> str:
    text = unicodedata.normalize("NFKD", text).encode("ascii", "ignore").decode()
    text = re.sub(r"[^0-9a-z]", "", text.lower())
    # URLs spell umlauts the German way ("Eyüp" -> "Eyuep"); fold both sides alike.
    return text.replace("ae", "a").replace("oe", "o").replace("ue", "u")


def split_name_brand(raw_name: str, brand_segment: str) -> tuple[str, str] | None:
    """'Light Blue Dolce&Gabbanafor women' + 'Dolce-Gabbana' -> ('Light Blue', 'Dolce&Gabbana')."""
    words = GENDER_SUFFIX_RE.sub("", raw_name.strip()).split()
    target = _key(brand_segment)
    for k in range(1, len(words)):
        if _key(" ".join(words[-k:])) == target:
            return " ".join(words[:-k]), " ".join(words[-k:])
    return None


def build(root: Path) -> None:
    raw = read_raw(root)
    image_dir = root / "images"
    out_rows = []
    for row in read_cleaned(root):
        pid = perfume_id(row["url"])
        if not pid:
            continue
        raw_row = raw.get(pid)
        url = raw_row["url"] if raw_row else row["url"]
        brand_segment = url.split("/perfume/")[1].split("/")[0]
        parsed = split_name_brand(raw_row["Name"], brand_segment) if raw_row else None
        name, brand = parsed or (row["Perfume"].replace("-", " ").title(),
                                 brand_segment.replace("-", " "))
        image = image_dir / f"{pid}.png"
        out_rows.append({
            "fragrantica_id": pid,
            "name": name,
            "brand": brand,
            "country": row["Country"],
            "gender": row["Gender"],
            "year": row["Year"] if row["Year"].isdigit() else "",
            "rating_value": row["Rating Value"].replace(",", "."),
            "rating_count": row["Rating Count"],
            "top_notes": row["Top"],
            "middle_notes": row["Middle"],
            "base_notes": row["Base"],
            "accords": ", ".join(a for i in range(1, 6) if (a := row[f"mainaccord{i}"])),
            "perfumers": "; ".join(p for p in (row["Perfumer1"], row["Perfumer2"])
                                   if p and p != "unknown"),
            "description": raw_row["Description"] if raw_row else "",
            "url": url,
            "image_file": f"images/{pid}.png" if image.exists() else "",
        })

    out = root / "perfumes.csv"
    with open(out, "w", encoding="utf-8", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=OUTPUT_FIELDS)
        writer.writeheader()
        writer.writerows(out_rows)
    with_image = sum(1 for r in out_rows if r["image_file"])
    print(f"build: wrote {out} with {len(out_rows)} perfumes, {with_image} with an image")


def main(argv: list[str] | None = None) -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("step", choices=["all", "kaggle", "images", "build"])
    parser.add_argument("--dir", type=Path, default=DEFAULT_DIR, help="dataset folder")
    parser.add_argument("--limit", type=int, help="download images only for the N most rated perfumes")
    parser.add_argument("--rate", type=float, default=2.0, help="max image requests per second")
    parser.add_argument("--force", action="store_true", help="download the Kaggle archive again")
    args = parser.parse_args(argv)

    root = args.dir.resolve()
    root.mkdir(parents=True, exist_ok=True)
    if args.step in ("all", "kaggle"):
        download_kaggle(root, args.force)
    if args.step in ("all", "images"):
        download_images(root, args.limit, args.rate)
    if args.step in ("all", "build"):
        build(root)


if __name__ == "__main__":
    sys.exit(main())
