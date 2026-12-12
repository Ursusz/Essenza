"""Model and quality settings. MODEL_VERSION must match between scan-processor and ingest."""

import os

# Stored with every embedding; the API compares only vectors of the same version.
MODEL_VERSION = os.environ.get("MODEL_VERSION", "clip-vitl14-v0")

# OpenCLIP model behind MODEL_VERSION. Changing either value requires a new MODEL_VERSION.
# ViT-L/14 was chosen over the ViT-B/32 of the design report: on flankers (same bottle, different
# label) B/32 left the right perfume second, 0.001 behind; L/14 ranked it first. About 0.15 s on CPU.
CLIP_MODEL = "ViT-L-14"
CLIP_PRETRAINED = "datacomp_xl_s13b_b90k"

# Width of perfume_image.embedding. ViT-L/14 gives 768 values; the rest is zero padding,
# which leaves cosine similarity and the L2 norm unchanged.
EMBEDDING_DIMENSIONS = 1024

# Where model weights are cached (baked into the Docker images at build time).
MODEL_CACHE = os.environ.get("ESSENZA_MODEL_CACHE") or None

# Quality thresholds, design report Table 3.1 (initial values, to be calibrated).
MIN_SHORT_SIDE = 480
MIN_SHARPNESS = 100.0  # variance of the Laplacian, measured on the bottle region
MIN_BRIGHTNESS = 50.0
MAX_BRIGHTNESS = 220.0
SHARPNESS_SIDE = 512  # the region is resized to this long side, so the threshold does not depend on resolution

# Bottle detector: open-vocabulary, queried with text. Below the minimum score the whole photo is used.
DETECTOR_MODEL = "google/owlvit-base-patch32"
DETECTOR_QUERY = "a photo of a perfume bottle"
DETECTOR_MIN_SCORE = 0.05
CROP_MARGIN = 0.08

# Recognition parameters mirrored from api/src/main/resources/application.yml, used by the offline tools.
NEIGHBOURS = 20
TAU_HIGH = 0.85
TAU_LOW = 0.62
DELTA = 0.02


def device() -> str:
    """ESSENZA_DEVICE if set, otherwise the best available device (cpu in Lambda)."""
    import torch

    wanted = os.environ.get("ESSENZA_DEVICE")
    if wanted:
        return wanted
    if torch.cuda.is_available():
        return "cuda"
    if torch.backends.mps.is_available():
        return "mps"
    return "cpu"
