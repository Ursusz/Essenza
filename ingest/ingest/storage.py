"""Uploads the catalog images to S3 as WebP (long side 800 px, transparency kept).

The originals take about 13 GB; Floci keeps S3 in memory by default, so they are not uploaded as-is.
"""

from __future__ import annotations

import io
import logging
import os
from concurrent.futures import ThreadPoolExecutor

import boto3
from PIL import Image

from essenza_ml.catalog import CatalogPerfume

from .database import image_key

log = logging.getLogger(__name__)

MAX_SIDE = 800


def upload_images(perfumes: list[CatalogPerfume], threads: int = 8) -> int:
    s3 = boto3.client("s3", endpoint_url=os.environ.get("AWS_ENDPOINT_URL"))
    bucket = os.environ.get("S3_BUCKET", "essenza-images")
    existing = set()
    for page in s3.get_paginator("list_objects_v2").paginate(Bucket=bucket, Prefix="catalog/"):
        existing.update(item["Key"] for item in page.get("Contents", []))
    todo = [p for p in perfumes if p.image_path and image_key(p.fragrantica_id) not in existing]
    log.info("%d catalog images in S3, %d to upload", len(existing), len(todo))

    def upload(perfume: CatalogPerfume) -> None:
        with Image.open(perfume.image_path) as image:
            image.thumbnail((MAX_SIDE, MAX_SIDE))
            buffer = io.BytesIO()
            image.save(buffer, "WEBP", quality=85)
        s3.put_object(Bucket=bucket, Key=image_key(perfume.fragrantica_id), Body=buffer.getvalue(),
                      ContentType="image/webp")

    with ThreadPoolExecutor(threads) as pool:
        for done, _ in enumerate(pool.map(upload, todo), start=1):
            if done % 1000 == 0:
                log.info("%d/%d images uploaded", done, len(todo))
    return len(todo)
