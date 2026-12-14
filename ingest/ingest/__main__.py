"""Ingestion job: loads the catalog and its embeddings (design report, 7.1; component 12).

Run: docker compose --profile tools run --rm ingest [--limit N] [--upload-images]

1. Embeddings: read from dataset/embeddings/{MODEL_VERSION}.npz; the missing ones are computed
   here (on CPU in Docker; faster on the host with `python -m essenza_ml embed-catalog`).
2. Database: brands, perfumes, notes and perfume_image rows; already loaded perfumes are skipped.
3. Optional: catalog images to S3 (catalog/{id}.webp).
"""

from __future__ import annotations

import argparse
import logging
import sys
from pathlib import Path

import psycopg

from essenza_ml import config
from essenza_ml.catalog import cache_path, default_dataset_dir, embed_catalog, read_catalog

from .database import connect, load_catalog, load_catalog_without_embeddings

log = logging.getLogger("ingest")


def most_reviewed(dataset_dir: Path, limit: int | None) -> list:
    """With --limit: the N perfumes with the most reviews (the first CSV rows are obscure editions)."""
    perfumes = read_catalog(dataset_dir)
    if limit:
        perfumes = sorted(perfumes, key=lambda p: -int(p.row.get("rating_count") or 0))[:limit]
    return perfumes


def load_without_embeddings(args) -> None:
    perfumes = most_reviewed(args.dataset_dir, args.limit or 3000)
    try:
        with connect() as conn:
            added = load_catalog_without_embeddings(conn, perfumes)
    except psycopg.errors.UndefinedTable:
        sys.exit("The catalog tables do not exist yet: start the api once, Flyway creates them.")
    log.info("Database: %d new perfumes, without embeddings", added)


def main() -> None:
    parser = argparse.ArgumentParser(prog="python -m ingest")
    parser.add_argument("--dataset-dir", type=Path, default=default_dataset_dir())
    parser.add_argument("--limit", type=int, help="only the N perfumes with the most reviews")
    parser.add_argument("--upload-images", action="store_true", help="also upload the catalog images to S3")
    parser.add_argument("--no-embeddings", action="store_true",
                        help="load the most reviewed perfumes (--limit, default 3000) without embeddings: "
                             "everything works except recognition from a photo")
    parser.add_argument("--skip-db", action="store_true", help="only compute the embeddings")
    args = parser.parse_args()
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s %(message)s")

    if not (args.dataset_dir / "perfumes.csv").exists():
        sys.exit(f"{args.dataset_dir}/perfumes.csv not found (see dataset/README.md)")
    if args.no_embeddings:
        load_without_embeddings(args)
        return
    perfumes = most_reviewed(args.dataset_dir, args.limit)
    log.info("%d perfumes in the catalog, model %s", len(perfumes), config.MODEL_VERSION)

    ids, embeddings = embed_catalog(perfumes, cache_path(args.dataset_dir))
    if args.skip_db:
        return

    try:
        with connect() as conn:
            result = load_catalog(conn, perfumes, ids, embeddings, config.MODEL_VERSION)
    except psycopg.errors.UndefinedTable:
        sys.exit("The catalog tables do not exist yet: start the api once, Flyway creates them.")
    log.info("Database: %(perfumes)d new perfumes, %(images)d new embeddings, "
             "%(without_image)d perfumes without image skipped, %(refreshed)d refreshed", result)

    if args.upload_images:
        from .storage import upload_images

        log.info("S3: %d images uploaded", upload_images(perfumes))


if __name__ == "__main__":
    main()
