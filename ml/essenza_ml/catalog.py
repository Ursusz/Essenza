"""The local catalog dataset (dataset/perfumes.csv + dataset/images/) and its embeddings.

Embeddings are cached in dataset/embeddings/{model_version}.npz, so they are computed once
(fast on a GPU or Apple MPS) and then loaded into PostgreSQL by ingest without recomputing.
"""

from __future__ import annotations

import csv
import logging
import os
import time
from dataclasses import dataclass
from pathlib import Path

import numpy as np
import torch
from PIL import Image
from torch.utils.data import DataLoader, Dataset

from . import config
from .embedding import Embedder
from .images import prepare_catalog_image

log = logging.getLogger(__name__)

SAVE_EVERY_BATCHES = 40


@dataclass(frozen=True)
class CatalogPerfume:
    fragrantica_id: int
    name: str
    brand: str
    row: dict  # the full CSV row (notes, year, description, ...)
    image_path: Path | None


def default_dataset_dir() -> Path:
    return Path(os.environ.get("DATASET_DIR") or Path(__file__).resolve().parents[2] / "dataset")


def read_catalog(dataset_dir: Path, limit: int | None = None) -> list[CatalogPerfume]:
    perfumes = []
    with open(dataset_dir / "perfumes.csv", encoding="utf-8", newline="") as file:
        for row in csv.DictReader(file):
            image = dataset_dir / row["image_file"] if row["image_file"] else None
            perfumes.append(CatalogPerfume(int(row["fragrantica_id"]), row["name"].strip(),
                                           row["brand"].strip(), row,
                                           image if image and image.exists() else None))
            if limit and len(perfumes) >= limit:
                break
    return perfumes


def cache_path(dataset_dir: Path, model_version: str = config.MODEL_VERSION) -> Path:
    return dataset_dir / "embeddings" / f"{model_version}.npz"


def load_embeddings(path: Path) -> tuple[np.ndarray, np.ndarray]:
    """Returns (fragrantica ids, embeddings); empty arrays when the cache does not exist."""
    if not path.exists():
        return np.zeros(0, dtype=np.int64), np.zeros((0, config.EMBEDDING_DIMENSIONS), dtype=np.float32)
    with np.load(path) as data:
        if str(data["model_version"]) != config.MODEL_VERSION:
            raise ValueError(f"{path} holds {data['model_version']}, expected {config.MODEL_VERSION}")
        return data["ids"], data["embeddings"]


def save_embeddings(path: Path, ids: np.ndarray, embeddings: np.ndarray) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    temporary = path.with_name(path.stem + ".tmp.npz")
    np.savez(temporary, ids=ids, embeddings=embeddings, model_version=config.MODEL_VERSION)
    temporary.replace(path)


class _CatalogImages(Dataset):

    def __init__(self, perfumes: list[CatalogPerfume], preprocess):
        self.perfumes = perfumes
        self.preprocess = preprocess

    def __len__(self):
        return len(self.perfumes)

    def __getitem__(self, index):
        perfume = self.perfumes[index]
        try:
            with Image.open(perfume.image_path) as image:
                tensor = self.preprocess(prepare_catalog_image(image))
            return perfume.fragrantica_id, tensor, True
        except Exception as error:  # a corrupt file must not stop 24k images
            log.warning("Skipping image %s: %s", perfume.image_path, error)
            return perfume.fragrantica_id, torch.zeros(3, config.IMAGE_SIZE, config.IMAGE_SIZE), False


def embed_catalog(perfumes: list[CatalogPerfume], cache: Path, embedder: Embedder | None = None,
                  batch_size: int = 64, workers: int | None = None) -> tuple[np.ndarray, np.ndarray]:
    """Computes the missing catalog embeddings and stores them in the cache; resumable."""
    ids, embeddings = load_embeddings(cache)
    done = set(ids.tolist())
    todo = [p for p in perfumes if p.image_path is not None and p.fragrantica_id not in done]
    log.info("Catalog embeddings: %d cached, %d to compute", len(done), len(todo))
    if not todo:
        return ids, embeddings

    embedder = embedder or Embedder(config.device())
    workers = workers if workers is not None else min(8, os.cpu_count() or 1)
    loader = DataLoader(_CatalogImages(todo, embedder.preprocess), batch_size=batch_size,
                        num_workers=workers, persistent_workers=False)
    new_ids, new_vectors = [ids], [embeddings]
    started = time.monotonic()
    for number, (batch_ids, tensors, valid) in enumerate(loader, start=1):
        vectors = embedder.embed_tensors(tensors)[valid.numpy()]
        new_ids.append(batch_ids.numpy()[valid.numpy()].astype(np.int64))
        new_vectors.append(vectors)
        if number % SAVE_EVERY_BATCHES == 0 or number == len(loader):
            ids, embeddings = np.concatenate(new_ids), np.concatenate(new_vectors)
            new_ids, new_vectors = [ids], [embeddings]
            save_embeddings(cache, ids, embeddings)
            log.info("%d/%d images (%.0f s)", min(number * batch_size, len(todo)), len(todo),
                     time.monotonic() - started)
    return ids, embeddings
