import numpy as np
from PIL import Image

from essenza_ml.quality import check_quality, laplacian_variance


def noise(size, low=60, high=200, seed=0) -> Image.Image:
    """Random texture: very sharp, mid brightness."""
    rng = np.random.default_rng(seed)
    pixels = rng.integers(low, high, size=(size[1], size[0], 3), dtype=np.uint8)
    return Image.fromarray(pixels)


def test_sharp_photo_of_good_size_passes():
    verdict = check_quality(noise((800, 600)))
    assert verdict.ok
    assert verdict.issues == []


def test_small_photo_is_low_resolution():
    assert "LOW_RESOLUTION" in check_quality(noise((640, 400))).issues


def test_flat_photo_is_blurry():
    verdict = check_quality(Image.new("RGB", (800, 600), (128, 128, 128)))
    assert verdict.issues == ["BLURRY"]
    assert verdict.sharpness < 1


def test_dark_and_bright_photos():
    assert "TOO_DARK" in check_quality(noise((800, 600), 0, 40)).issues
    assert "TOO_BRIGHT" in check_quality(noise((800, 600), 230, 256)).issues


def test_sharpness_is_measured_on_the_bottle_region():
    blurred_background = Image.new("RGB", (800, 600), (128, 128, 128))
    sharp_bottle = noise((200, 400))
    verdict = check_quality(blurred_background, sharp_bottle)
    assert "BLURRY" not in verdict.issues


def test_sharpness_does_not_depend_much_on_resolution():
    small, large = noise((400, 400)), noise((400, 400)).resize((1600, 1600), Image.Resampling.NEAREST)
    assert abs(laplacian_variance(small) - laplacian_variance(large)) / laplacian_variance(small) < 0.5
