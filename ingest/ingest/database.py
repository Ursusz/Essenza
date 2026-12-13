"""Loads the catalog into PostgreSQL. The schema belongs to the API (Flyway); run the API once first.

A perfume is linked to its Fragrantica id through the key of its catalog image
(catalog/{id}.webp), so a second run skips what is already loaded instead of duplicating it,
and a run with a new MODEL_VERSION only adds the new embeddings.
"""

from __future__ import annotations

import logging
import os
import re

import numpy as np
import psycopg
from pgvector.psycopg import register_vector

from essenza_ml.catalog import CatalogPerfume

log = logging.getLogger(__name__)

IMAGE_KEY = "catalog/{id}.webp"
IMAGE_KEY_RE = re.compile(r"^catalog/(\d+)\.webp$")
LAYERS = {"top_notes": "TOP", "middle_notes": "MIDDLE", "base_notes": "BASE"}
BATCH = 500


def connect() -> psycopg.Connection:
    """Autocommit, so every conn.transaction() block is a real transaction: an interrupted run
    keeps the batches already loaded (without it they would be savepoints of one outer transaction)."""
    url = os.environ.get("DATABASE_URL")
    if url:
        return psycopg.connect(url, autocommit=True)
    return psycopg.connect(
        host=os.environ.get("POSTGRES_HOST", "db"), port=int(os.environ.get("POSTGRES_PORT", "5432")),
        dbname=os.environ["POSTGRES_DB"], user=os.environ["POSTGRES_USER"],
        password=os.environ["POSTGRES_PASSWORD"], autocommit=True)


def image_key(fragrantica_id: int) -> str:
    return IMAGE_KEY.format(id=fragrantica_id)


def load_catalog(conn: psycopg.Connection, perfumes: list[CatalogPerfume], ids: np.ndarray,
                 embeddings: np.ndarray, model_version: str) -> dict:
    register_vector(conn)
    vectors = dict(zip(ids.tolist(), embeddings))
    loaded, embedded = existing_perfumes(conn, model_version)
    todo = [p for p in perfumes if p.fragrantica_id in vectors and p.fragrantica_id not in embedded]
    skipped = sum(p.fragrantica_id not in vectors for p in perfumes)
    log.info("%d perfumes already have %s embeddings, %d to load, %d without image",
             len(embedded), model_version, len(todo), skipped)

    brands = upsert_names(conn, "brand", {p.brand: p.row.get("country", "").strip()[:60] or None for p in todo})
    notes = upsert_names(conn, "fragrance_note", {name: None for p in todo for name, _ in perfume_notes(p)})

    new_perfumes = new_images = 0
    for start in range(0, len(todo), BATCH):
        with conn.transaction(), conn.cursor() as cursor:
            for perfume in todo[start:start + BATCH]:
                perfume_id = loaded.get(perfume.fragrantica_id)
                if perfume_id is None:
                    perfume_id = insert_perfume(cursor, perfume, brands[perfume.brand], notes)
                    new_perfumes += 1
                cursor.execute(
                    "INSERT INTO perfume_image (perfume_id, image_key, embedding, model_version, source) "
                    "VALUES (%s, %s, %s, %s, 'CATALOG') ON CONFLICT (image_key, model_version) DO NOTHING",
                    (perfume_id, image_key(perfume.fragrantica_id), vectors[perfume.fragrantica_id], model_version))
                new_images += 1
        log.info("%d/%d perfumes loaded", min(start + BATCH, len(todo)), len(todo))
    return {"perfumes": new_perfumes, "images": new_images, "without_image": skipped}


def load_catalog_without_embeddings(conn: psycopg.Connection, perfumes: list[CatalogPerfume]) -> int:
    """Catalog rows only (search, perfume pages, reviews); such perfumes can't be recognized from a photo.

    Perfumes are matched by brand and name, so the run can be repeated. Don't mix with a full run
    afterwards: that one finds perfumes through their image rows and would add these a second time.
    """
    known = {(brand.lower(), name.lower()) for brand, name in
             conn.execute("SELECT b.name, p.name FROM perfume p JOIN brand b ON b.id = p.brand_id")}
    todo = [p for p in perfumes if (p.brand.lower(), p.name[:200].lower()) not in known]
    log.info("%d perfumes already loaded, %d to load", len(perfumes) - len(todo), len(todo))
    brands = upsert_names(conn, "brand", {p.brand: p.row.get("country", "").strip()[:60] or None for p in todo})
    notes = upsert_names(conn, "fragrance_note", {name: None for p in todo for name, _ in perfume_notes(p)})
    for start in range(0, len(todo), BATCH):
        with conn.transaction(), conn.cursor() as cursor:
            for perfume in todo[start:start + BATCH]:
                insert_perfume(cursor, perfume, brands[perfume.brand], notes)
        log.info("%d/%d perfumes loaded", min(start + BATCH, len(todo)), len(todo))
    return len(todo)


def existing_perfumes(conn, model_version: str) -> tuple[dict[int, int], set[int]]:
    """Fragrantica id -> perfume id for every loaded perfume, and the ids that have this model's embedding."""
    loaded, embedded = {}, set()
    rows = conn.execute("SELECT perfume_id, image_key, model_version FROM perfume_image WHERE source = 'CATALOG'")
    for perfume_id, key, version in rows:
        match = IMAGE_KEY_RE.match(key)
        if match:
            loaded[int(match[1])] = perfume_id
            if version == model_version:
                embedded.add(int(match[1]))
    return loaded, embedded


def upsert_names(conn, table: str, names: dict[str, str | None]) -> dict[str, int]:
    """Inserts missing brands (with country) or notes; returns name -> id for all of them."""
    with conn.transaction(), conn.cursor() as cursor:
        if table == "brand":
            cursor.executemany("INSERT INTO brand (name, country) VALUES (%s, %s) ON CONFLICT (name) DO NOTHING",
                               list(names.items()))
        else:
            cursor.executemany("INSERT INTO fragrance_note (name) VALUES (%s) ON CONFLICT (name) DO NOTHING",
                               [(name,) for name in names])
    rows = conn.execute(f"SELECT name, id FROM {table} WHERE name = ANY(%s)", (list(names),))
    return dict(rows.fetchall())


def insert_perfume(cursor, perfume: CatalogPerfume, brand_id: int, notes: dict[str, int]) -> int:
    row = perfume.row
    cursor.execute(
        "INSERT INTO perfume (brand_id, name, release_year, description) VALUES (%s, %s, %s, %s) RETURNING id",
        (brand_id, perfume.name[:200], release_year(row.get("year", "")), row.get("description") or None))
    perfume_id = cursor.fetchone()[0]
    cursor.executemany(
        "INSERT INTO perfume_note (perfume_id, note_id, layer) VALUES (%s, %s, %s) ON CONFLICT DO NOTHING",
        [(perfume_id, notes[name], layer) for name, layer in perfume_notes(perfume)])
    return perfume_id


def perfume_notes(perfume: CatalogPerfume) -> list[tuple[str, str]]:
    notes = []
    for column, layer in LAYERS.items():
        for name in (perfume.row.get(column) or "").split(","):
            name = name.strip().lower()[:80]
            if name and (name, layer) not in notes:
                notes.append((name, layer))
    return notes


def release_year(value: str) -> int | None:
    value = value.strip()
    return int(value) if value.isdigit() and 1700 <= int(value) <= 2100 else None
