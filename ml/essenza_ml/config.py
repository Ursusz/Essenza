"""Model and quality settings. MODEL_VERSION must match between scan-processor and ingest."""

import os

# Stored with every embedding; the API compares only vectors of the same version.
MODEL_VERSION = os.environ.get("MODEL_VERSION", "siglip2-l16-384-v1")

# Image encoder behind MODEL_VERSION: the SigLIP2 ViT-L/16 image tower at 384 px, loaded from timm.
# Same weights and vectors as OpenCLIP "ViT-L-16-SigLIP2-384" (webli), but without the text tower:
# loading the whole OpenCLIP model peaks at about 5.2 GB, above the Lambda's 4096 MB.
# Chosen on 2026-12-13 over OpenCLIP ViT-L/14 (datacomp_xl, MODEL_VERSION clip-vitl14-v0).
# Dev set (281 photos): top-1 80% vs 69%, top-3 96% vs 83%. Test set (82 photos): top-1 68% vs 61%,
# top-3 84% vs 77%. The 384 px input keeps labels readable. Cost: about 3x the CPU time of ViT-L/14
# (2 threads in the Lambda image: 1.0-1.3 s per photo against 0.42 s; peak memory 3.0 GB).
# Changing the model or its input requires a new MODEL_VERSION.
IMAGE_MODEL = "vit_large_patch16_siglip_384.v2_webli"
IMAGE_SIZE = 384
IMAGE_MEAN = IMAGE_STD = (0.5, 0.5, 0.5)

# Width of perfume_image.embedding. SigLIP2 ViT-L/16 gives exactly 1024 values. A narrower model is
# zero-padded, which leaves cosine similarity and the L2 norm unchanged.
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
TAU_HIGH = 0.84
TAU_LOW = 0.83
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
