"""Image embeddings with OpenCLIP (design report, 3.2): L2-normalised, padded to 1024 values."""

from __future__ import annotations

import numpy as np
import open_clip
import torch
from PIL import Image

from . import config


class Embedder:

    def __init__(self, device: str = "cpu"):
        self.device = device
        self.model, _, self.preprocess = open_clip.create_model_and_transforms(
            config.CLIP_MODEL, pretrained=config.CLIP_PRETRAINED, device=device,
            cache_dir=config.MODEL_CACHE)
        _drop_text_tower(self.model)
        self.model.eval()
        self.model_version = config.MODEL_VERSION

    @torch.inference_mode()
    def embed(self, images: list[Image.Image]) -> np.ndarray:
        """Embeds already prepared (square, RGB) images; returns float32 of shape (n, 1024)."""
        batch = torch.stack([self.preprocess(image) for image in images])
        return self.embed_tensors(batch)

    @torch.inference_mode()
    def embed_tensors(self, batch: torch.Tensor) -> np.ndarray:
        """Same as embed, for a batch already passed through self.preprocess (catalog loader)."""
        features = self.model.encode_image(batch.to(self.device)).float()
        features = torch.nn.functional.normalize(features, dim=-1)
        return pad_embeddings(features.cpu().numpy())


def _drop_text_tower(model: torch.nn.Module) -> None:
    """Only images are embedded: freeing the text encoder saves about 0.5 GB in the Lambda."""
    for name in ("transformer", "token_embedding", "ln_final", "text_projection", "positional_embedding"):
        if hasattr(model, name):
            setattr(model, name, None)


def pad_embeddings(vectors: np.ndarray) -> np.ndarray:
    """Zero-pads to EMBEDDING_DIMENSIONS; cosine similarity and norm stay the same."""
    count, width = vectors.shape
    if width > config.EMBEDDING_DIMENSIONS:
        raise ValueError(f"model gives {width} values, the column holds {config.EMBEDDING_DIMENSIONS}")
    padded = np.zeros((count, config.EMBEDDING_DIMENSIONS), dtype=np.float32)
    padded[:, :width] = vectors
    return padded
