"""Image embeddings (design report, 3.2): SigLIP2 image tower, L2-normalised, padded to 1024 values."""

from __future__ import annotations

import numpy as np
import timm
import torch
from PIL import Image
from torchvision import transforms

from . import config


class Embedder:

    def __init__(self, device: str = "cpu", half: bool = False):
        """half: float16 weights, for building the catalog on a GPU/MPS (cosine >= 0.9999 against float32,
        about 3x faster). Scans use float32 on the CPU."""
        self.device = device
        self.dtype = torch.float16 if half else torch.float32
        # num_classes=0 drops the classifier: the model returns the pooled image embedding.
        self.model = timm.create_model(config.IMAGE_MODEL, pretrained=True, num_classes=0,
                                       cache_dir=config.MODEL_CACHE)
        self.model.to(device=device, dtype=self.dtype).eval()
        # The same input as OpenCLIP: the (already square) image resized to IMAGE_SIZE, no centre crop.
        # timm's own transform would crop to 90% of the image.
        self.preprocess = transforms.Compose([
            transforms.Resize((config.IMAGE_SIZE, config.IMAGE_SIZE),
                              interpolation=transforms.InterpolationMode.BICUBIC, antialias=True),
            transforms.ToTensor(),
            transforms.Normalize(config.IMAGE_MEAN, config.IMAGE_STD),
        ])
        self.model_version = config.MODEL_VERSION

    @torch.inference_mode()
    def embed(self, images: list[Image.Image]) -> np.ndarray:
        """Embeds already prepared (square, RGB) images; returns float32 of shape (n, 1024)."""
        batch = torch.stack([self.preprocess(image.convert("RGB")) for image in images])
        return self.embed_tensors(batch)

    @torch.inference_mode()
    def embed_tensors(self, batch: torch.Tensor) -> np.ndarray:
        """Same as embed, for a batch already passed through self.preprocess (catalog loader)."""
        features = self.model(batch.to(self.device, self.dtype)).float()
        features = torch.nn.functional.normalize(features, dim=-1)
        return pad_embeddings(features.cpu().numpy())


def pad_embeddings(vectors: np.ndarray) -> np.ndarray:
    """Zero-pads to EMBEDDING_DIMENSIONS; cosine similarity and norm stay the same."""
    count, width = vectors.shape
    if width > config.EMBEDDING_DIMENSIONS:
        raise ValueError(f"model gives {width} values, the column holds {config.EMBEDDING_DIMENSIONS}")
    padded = np.zeros((count, config.EMBEDDING_DIMENSIONS), dtype=np.float32)
    padded[:, :width] = vectors
    return padded
