"""Finds the perfume bottle in a scan photo, so the embedding sees the bottle and not the shelf or the hand.

Uses OWL-ViT, an open-vocabulary detector queried with the text "a photo of a perfume bottle"
(about 0.1 s on CPU). COCO detectors were tried first: they have no perfume class and label
rectangular bottles as "cell phone", without the cap, or miss them.
"""

from __future__ import annotations

import math

import torch
from PIL import Image
from transformers import OwlViTForObjectDetection, OwlViTProcessor

from . import config
from .images import Box, expand_box


class BottleDetector:

    def __init__(self, device: str = "cpu"):
        self.device = device
        self.processor = OwlViTProcessor.from_pretrained(config.DETECTOR_MODEL, cache_dir=config.MODEL_CACHE)
        self.model = OwlViTForObjectDetection.from_pretrained(
            config.DETECTOR_MODEL, cache_dir=config.MODEL_CACHE).eval().to(device)
        self.queries = [[config.DETECTOR_QUERY]]

    @torch.inference_mode()
    def find_bottle(self, photo: Image.Image) -> Box | None:
        """Box of the most likely bottle (with a margin), or None when nothing scores high enough."""
        inputs = self.processor(text=self.queries, images=photo, return_tensors="pt").to(self.device)
        outputs = self.model(**inputs)
        result = self.processor.post_process_grounded_object_detection(
            outputs=outputs, target_sizes=[(photo.height, photo.width)],
            threshold=config.DETECTOR_MIN_SCORE, text_labels=self.queries)[0]

        best, best_rank = None, 0.0
        for box, score in zip(result["boxes"].tolist(), result["scores"].tolist()):
            box = _clamp(box, photo.size)
            if box is None:
                continue
            rank = score * _centrality(box, photo.size)
            if rank > best_rank:
                best, best_rank = box, rank
        return expand_box(best, photo.size, config.CROP_MARGIN) if best else None


def _clamp(box, size) -> Box | None:
    left, top, right, bottom = (int(round(value)) for value in box)
    left, top = max(0, left), max(0, top)
    right, bottom = min(size[0], right), min(size[1], bottom)
    return (left, top, right, bottom) if right - left > 8 and bottom - top > 8 else None


def _centrality(box, size) -> float:
    """1 for a box centred in the photo, 0.5 for one centred in a corner: on a shelf, the bottle in the middle."""
    left, top, right, bottom = box
    dx = ((left + right) / 2 - size[0] / 2) / (size[0] / 2)
    dy = ((top + bottom) / 2 - size[1] / 2) / (size[1] / 2)
    return 1 - 0.5 * min(1.0, math.hypot(dx, dy) / math.sqrt(2))
