"""Offline tools for the visual search. Run from the repository root:

    python -m essenza_ml embed-catalog [--half] [--limit N]  # dataset/embeddings/{model_version}.npz
    python -m essenza_ml search PHOTO [PHOTO ...]        # what the scan pipeline would answer
    python -m essenza_ml calibrate LABELS.csv            # accuracy and thresholds on a test set

LABELS.csv has the columns file,fragrantica_id; an empty id marks a perfume that is not in
the catalog (or not a perfume at all). Relative file paths are read from the CSV's folder.
"""

from __future__ import annotations

import argparse
import csv
import logging
import sys
import time
from pathlib import Path

import numpy as np

from . import config
from .catalog import cache_path, default_dataset_dir, embed_catalog, load_embeddings, read_catalog
from .search import CatalogIndex, Thresholds


def main() -> None:
    parser = argparse.ArgumentParser(prog="python -m essenza_ml")
    parser.add_argument("--dataset-dir", type=Path, default=default_dataset_dir())
    commands = parser.add_subparsers(dest="command", required=True)

    embed = commands.add_parser("embed-catalog", help="compute the catalog embeddings")
    embed.add_argument("--limit", type=int)
    embed.add_argument("--batch-size", type=int, default=64)
    embed.add_argument("--workers", type=int)
    embed.add_argument("--half", action="store_true",
                       help="float16 on a GPU/MPS: about 3x faster, cosine >= 0.9999 against float32")

    search = commands.add_parser("search", help="run the scan pipeline on photos")
    search.add_argument("photos", nargs="+", type=Path)
    search.add_argument("--top", type=int, default=5)
    search.add_argument("--save-crops", type=Path, help="folder for the bottle crops, to check the detector")
    add_threshold_arguments(search)

    calibrate = commands.add_parser("calibrate", help="measure accuracy and propose thresholds")
    calibrate.add_argument("labels", type=Path)
    calibrate.add_argument("--target-precision", type=float, default=0.95)
    add_threshold_arguments(calibrate)

    args = parser.parse_args()
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
    {"embed-catalog": run_embed, "search": run_search, "calibrate": run_calibrate}[args.command](args)


def add_threshold_arguments(parser: argparse.ArgumentParser) -> None:
    parser.add_argument("--tau-high", type=float, default=config.TAU_HIGH)
    parser.add_argument("--tau-low", type=float, default=config.TAU_LOW)
    parser.add_argument("--delta", type=float, default=config.DELTA)


def run_embed(args) -> None:
    from .embedding import Embedder

    perfumes = read_catalog(args.dataset_dir, args.limit)
    embedder = Embedder(config.device(), half=args.half)
    ids, _ = embed_catalog(perfumes, cache_path(args.dataset_dir), embedder=embedder,
                           batch_size=args.batch_size, workers=args.workers)
    print(f"{len(ids)} catalog embeddings in {cache_path(args.dataset_dir)}")


def load_index(dataset_dir: Path) -> tuple[CatalogIndex, dict]:
    ids, embeddings = load_embeddings(cache_path(dataset_dir))
    if not len(ids):
        sys.exit(f"No catalog embeddings in {cache_path(dataset_dir)}: run embed-catalog first.")
    names = {p.fragrantica_id: f"{p.brand} - {p.name}" for p in read_catalog(dataset_dir)}
    return CatalogIndex(ids, embeddings), names


def run_search(args) -> None:
    from .analysis import ScanAnalyzer

    index, names = load_index(args.dataset_dir)
    thresholds = Thresholds(args.tau_high, args.tau_low, args.delta)
    analyzer = ScanAnalyzer()
    if args.save_crops:
        args.save_crops.mkdir(parents=True, exist_ok=True)

    for photo in args.photos:
        started = time.monotonic()
        analysis = analyzer.analyze(photo.read_bytes(), ignore_quality=True)
        elapsed = time.monotonic() - started
        result = index.search(analysis.embedding, limit=args.top)
        decision = thresholds.decide(result.top, result.runner_up)
        quality = analysis.quality

        print(f"\n=== {photo.name}")
        print(f"quality: {', '.join(quality.issues) or 'OK'} (sharpness {quality.sharpness:.0f}, "
              f"brightness {quality.brightness:.0f}); bottle box: {analysis.box or 'not found, whole photo'}; "
              f"{elapsed:.2f} s")
        verdict = decision if quality.ok else f"REJECTED_QUALITY (would be {decision})"
        print(f"API status: {verdict}   s1 = {result.top:.3f}, s2 = {result.runner_up:.3f}")
        for rank, candidate in enumerate(result.candidates, start=1):
            print(f"  {rank}. {candidate.similarity:.3f}  {names.get(candidate.fragrantica_id, '?')}"
                  f"  [{candidate.fragrantica_id}]")
        if args.save_crops:
            analysis.crop.save(args.save_crops / f"{photo.stem}.crop.jpg", quality=90)


def run_calibrate(args) -> None:
    from .analysis import ScanAnalyzer

    index, names = load_index(args.dataset_dir)
    analyzer = ScanAnalyzer()
    rows = []
    with open(args.labels, encoding="utf-8", newline="") as file:
        for row in csv.DictReader(file):
            path = Path(row["file"])
            path = path if path.is_absolute() else args.labels.parent / path
            label = int(row["fragrantica_id"]) if row["fragrantica_id"].strip() else None
            analysis = analyzer.analyze(path.read_bytes(), ignore_quality=True)
            result = index.search(analysis.embedding)
            rows.append((path.name, label, result, analysis.quality.ok))

    positives = [r for r in rows if r[1] is not None]
    negatives = [r for r in rows if r[1] is None]
    print(f"{len(positives)} photos of catalog perfumes, {len(negatives)} of other things; "
          f"{sum(not r[3] for r in rows)} would be rejected for quality")
    if positives:
        top1 = np.mean([r[2].candidates[0].fragrantica_id == r[1] for r in positives])
        top3 = np.mean([r[1] in [c.fragrantica_id for c in r[2].candidates] for r in positives])
        print(f"top-1 {top1:.0%}, top-3 {top3:.0%}")

    print("\nfile | expected | s1 | s2 | top-3")
    for name, label, result, _ in rows:
        top = ", ".join(f"{c.fragrantica_id} {c.similarity:.3f}" for c in result.candidates)
        print(f"{name} | {label or '-'} | {result.top:.3f} | {result.runner_up:.3f} | {top}")

    if positives:
        propose_thresholds(rows, args.target_precision)
    current = Thresholds(args.tau_high, args.tau_low, args.delta)
    print(f"\nWith tau_high={current.tau_high}, tau_low={current.tau_low}, delta={current.delta}:")
    report(rows, current)


def propose_thresholds(rows, target_precision: float) -> None:
    """tau_high and delta: most correct MATCHED results with precision >= target (on a tie, the higher
    tau_high); tau_low: best split between photos whose perfume is in the top 3 and the other photos."""
    best = None
    for tau_high in np.arange(0.50, 1.0, 0.01):
        for delta in np.arange(0.0, 0.21, 0.01):
            matched = [r for r in rows if r[2].top >= tau_high and r[2].top - r[2].runner_up >= delta]
            if not matched:
                continue
            correct = sum(r[2].candidates[0].fragrantica_id == r[1] for r in matched)
            precision = correct / len(matched)
            if precision >= target_precision and (best is None or correct > best[0]
                                                  or (correct == best[0] and tau_high > best[1])):
                best = (correct, round(float(tau_high), 2), round(float(delta), 2), precision)

    findable = [r[2].top for r in rows if r[1] in [c.fragrantica_id for c in r[2].candidates]]
    other = [r[2].top for r in rows if r[1] not in [c.fragrantica_id for c in r[2].candidates]]
    tau_low = max(np.arange(0.30, 1.0, 0.01), key=lambda t: (
        np.mean([s >= t for s in findable]) if findable else 0) + (np.mean([s < t for s in other]) if other else 0))

    if best:
        print(f"\nProposed: tau_high={best[1]}, delta={best[2]} ({best[0]} correct MATCHED, "
              f"precision {best[3]:.0%}), tau_low={round(float(tau_low), 2)}")
    else:
        print(f"\nNo tau_high/delta reaches {target_precision:.0%} precision; "
              f"proposed tau_low={round(float(tau_low), 2)}")


def report(rows, thresholds: Thresholds) -> None:
    counts = {}
    for _, label, result, _ in rows:
        status = thresholds.decide(result.top, result.runner_up)
        if status == "MATCHED":
            status += " correct" if result.candidates[0].fragrantica_id == label else " WRONG"
        counts[status] = counts.get(status, 0) + 1
    for status, count in sorted(counts.items()):
        print(f"  {status}: {count}")


if __name__ == "__main__":
    main()
