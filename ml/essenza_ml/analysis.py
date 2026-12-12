"""The scan analysis run by scan-processor: quality verdict, then the embedding of the bottle."""

from __future__ import annotations

from dataclasses import dataclass

import numpy as np
from PIL import Image

from . import config
from .detector import BottleDetector
from .embedding import Embedder
from .images import Box, open_photo, prepare_scan_crop
from .quality import QualityVerdict, check_quality


@dataclass(frozen=True)
class ScanAnalysis:
    quality: QualityVerdict
    box: Box | None  # where the bottle was found; None means the whole photo was used
    crop: Image.Image
    embedding: np.ndarray | None  # None when the photo was rejected for quality
    model_version: str

    def callback_body(self) -> dict:
        """Body of POST /internal/scans/{id}/analysis (ScanAnalysisRequest in the API)."""
        body = {"qualityIssues": self.quality.issues, "qualityScore": round(self.quality.sharpness, 2)}
        if self.embedding is not None:
            body["embedding"] = self.embedding.tolist()
            body["modelVersion"] = self.model_version
        return body


class ScanAnalyzer:

    def __init__(self, device: str | None = None):
        device = device or config.device()
        self.detector = BottleDetector(device)
        self.embedder = Embedder(device)

    def analyze(self, data: bytes, ignore_quality: bool = False) -> ScanAnalysis:
        """Raises PIL.UnidentifiedImageError when the bytes are not an image.
        ignore_quality computes the embedding even for a rejected photo (offline tools only)."""
        photo = open_photo(data)
        return self.analyze_image(photo, ignore_quality)

    def analyze_image(self, photo: Image.Image, ignore_quality: bool = False) -> ScanAnalysis:
        box = self.detector.find_bottle(photo)
        crop = prepare_scan_crop(photo, box)
        quality = check_quality(photo, photo.crop(box) if box else None)
        embedding = None
        if quality.ok or ignore_quality:
            embedding = self.embedder.embed([crop])[0]
        return ScanAnalysis(quality, box, crop, embedding, self.embedder.model_version)
