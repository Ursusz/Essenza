"""Photo quality check with OpenCV (design report, Table 3.1). Cheap: runs before the model."""

from __future__ import annotations

from dataclasses import dataclass, field

import cv2
import numpy as np
from PIL import Image

from . import config


@dataclass(frozen=True)
class QualityVerdict:
    issues: list[str] = field(default_factory=list)  # values of the API's QualityIssue enum
    sharpness: float = 0.0  # sent to the API as qualityScore
    brightness: float = 0.0

    @property
    def ok(self) -> bool:
        return not self.issues


def check_quality(photo: Image.Image, bottle: Image.Image | None = None) -> QualityVerdict:
    """Resolution and brightness are measured on the whole photo, sharpness on the bottle region
    (the whole photo when no bottle was found), so a blurred background does not reject a sharp bottle."""
    issues = []
    if min(photo.size) < config.MIN_SHORT_SIDE:
        issues.append("LOW_RESOLUTION")

    sharpness = laplacian_variance(bottle if bottle is not None else photo)
    if sharpness < config.MIN_SHARPNESS:
        issues.append("BLURRY")

    brightness = float(np.asarray(photo.convert("L"), dtype=np.float32).mean())
    if brightness < config.MIN_BRIGHTNESS:
        issues.append("TOO_DARK")
    elif brightness > config.MAX_BRIGHTNESS:
        issues.append("TOO_BRIGHT")

    return QualityVerdict(issues, sharpness, brightness)


def laplacian_variance(image: Image.Image) -> float:
    """Variance of the Laplacian on a grey copy resized to a fixed long side."""
    grey = image.convert("L")
    scale = config.SHARPNESS_SIDE / max(grey.size)
    if scale != 1:
        size = (max(1, round(grey.width * scale)), max(1, round(grey.height * scale)))
        grey = grey.resize(size, Image.Resampling.BILINEAR)
    pixels = np.asarray(grey, dtype=np.uint8)
    return float(cv2.Laplacian(pixels, cv2.CV_64F).var())
