"""Image loading and the preprocessing that makes catalog images and scans comparable.

Catalog images are studio PNGs with a transparent background; scans are real photos.
Both end up as a tight crop of the bottle, padded to a square with a white background.
"""

from __future__ import annotations

import io

from PIL import Image, ImageOps

WHITE = (255, 255, 255)
ALPHA_THRESHOLD = 8
CATALOG_MARGIN = 0.04

Box = tuple[int, int, int, int]  # left, top, right, bottom


def open_photo(data: bytes) -> Image.Image:
    """Decodes an uploaded photo (JPEG, PNG, WebP), applies the EXIF rotation, returns RGB."""
    image = Image.open(io.BytesIO(data))
    image = ImageOps.exif_transpose(image)
    if image.mode in ("RGBA", "LA", "P"):
        return flatten_on_white(image.convert("RGBA"))
    return image.convert("RGB")


def flatten_on_white(image: Image.Image) -> Image.Image:
    """RGBA to RGB on white. A plain convert("RGB") would drop the alpha channel and expose
    whatever colour the transparent pixels hold, usually black."""
    background = Image.new("RGB", image.size, WHITE)
    background.paste(image, mask=image.getchannel("A"))
    return background


def prepare_catalog_image(image: Image.Image) -> Image.Image:
    """Catalog PNG: crop to the visible bottle (alpha bounding box), white background, square."""
    if image.mode != "RGBA":
        image = image.convert("RGBA")
    alpha = image.getchannel("A").point(lambda value: 255 if value > ALPHA_THRESHOLD else 0)
    box = alpha.getbbox()
    if box is not None:
        image = image.crop(expand_box(box, image.size, CATALOG_MARGIN))
    return pad_to_square(flatten_on_white(image))


def prepare_scan_crop(image: Image.Image, box: Box | None) -> Image.Image:
    """Scan photo: crop to the detected bottle (whole photo when none was found), square."""
    if box is not None:
        image = image.crop(box)
    return pad_to_square(image)


def pad_to_square(image: Image.Image) -> Image.Image:
    """Pads with white so the model's centre crop does not cut off the cap or the base."""
    width, height = image.size
    side = max(width, height)
    if width == height:
        return image
    square = Image.new("RGB", (side, side), WHITE)
    square.paste(image, ((side - width) // 2, (side - height) // 2))
    return square


def expand_box(box: Box, size: tuple[int, int], margin: float) -> Box:
    """Grows the box by margin (fraction of its own size) on every side, clamped to the image."""
    left, top, right, bottom = box
    dx = (right - left) * margin
    dy = (bottom - top) * margin
    width, height = size
    return (max(0, int(left - dx)), max(0, int(top - dy)),
            min(width, int(right + dx)), min(height, int(bottom + dy)))
