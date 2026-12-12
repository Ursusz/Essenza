import io

from PIL import Image

from essenza_ml.images import (WHITE, expand_box, flatten_on_white, open_photo, pad_to_square,
                               prepare_catalog_image, prepare_scan_crop)


def png_bytes(image: Image.Image) -> bytes:
    buffer = io.BytesIO()
    image.save(buffer, "PNG")
    return buffer.getvalue()


def catalog_png() -> Image.Image:
    """A red 'bottle' 40x100 in the middle of a 200x200 transparent canvas (RGB of the transparent pixels: black)."""
    image = Image.new("RGBA", (200, 200), (0, 0, 0, 0))
    image.paste(Image.new("RGBA", (40, 100), (200, 0, 0, 255)), (80, 50))
    return image


def test_transparent_pixels_become_white_not_black():
    flat = flatten_on_white(catalog_png())
    assert flat.mode == "RGB"
    assert flat.getpixel((5, 5)) == WHITE
    assert flat.getpixel((100, 100)) == (200, 0, 0)


def test_catalog_image_is_cropped_to_the_bottle_and_squared():
    prepared = prepare_catalog_image(catalog_png())
    width, height = prepared.size
    assert width == height
    assert height <= 110  # 100 px bottle plus the margin, not the 200 px canvas
    assert prepared.getpixel((width // 2, height // 2)) == (200, 0, 0)
    assert prepared.getpixel((0, height // 2)) == WHITE  # side padding


def test_catalog_image_without_alpha_is_kept_whole():
    prepared = prepare_catalog_image(Image.new("RGB", (100, 50), (10, 20, 30)))
    assert prepared.size == (100, 100)


def test_pad_to_square_keeps_the_whole_image_centred():
    padded = pad_to_square(Image.new("RGB", (50, 100), (0, 0, 255)))
    assert padded.size == (100, 100)
    assert padded.getpixel((0, 50)) == WHITE
    assert padded.getpixel((50, 50)) == (0, 0, 255)


def test_scan_crop_uses_the_box_or_the_whole_photo():
    photo = Image.new("RGB", (300, 200), (0, 255, 0))
    assert prepare_scan_crop(photo, (10, 10, 60, 110)).size == (100, 100)
    assert prepare_scan_crop(photo, None).size == (300, 300)


def test_expand_box_is_clamped_to_the_image():
    assert expand_box((0, 0, 100, 100), (120, 120), 0.1) == (0, 0, 110, 110)
    assert expand_box((50, 50, 60, 60), (200, 200), 0.5) == (45, 45, 65, 65)


def test_open_photo_applies_exif_rotation_and_returns_rgb():
    image = Image.new("RGB", (40, 20), (255, 0, 0))
    exif = Image.Exif()
    exif[0x0112] = 6  # Orientation: rotate 90° clockwise
    buffer = io.BytesIO()
    image.save(buffer, "JPEG", exif=exif.tobytes())
    photo = open_photo(buffer.getvalue())
    assert photo.mode == "RGB"
    assert photo.size == (20, 40)


def test_open_photo_flattens_transparent_png_on_white():
    photo = open_photo(png_bytes(catalog_png()))
    assert photo.mode == "RGB"
    assert photo.getpixel((5, 5)) == WHITE
