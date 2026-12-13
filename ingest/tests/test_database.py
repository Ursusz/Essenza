from pathlib import Path

from essenza_ml.catalog import CatalogPerfume
from ingest.database import IMAGE_KEY_RE, image_key, perfume_notes, release_year


def perfume(**row) -> CatalogPerfume:
    return CatalogPerfume(611, "Coco Mademoiselle", "Chanel", row, Path("images/611.png"))


def test_image_key_links_the_perfume_to_its_fragrantica_id():
    assert image_key(611) == "catalog/611.webp"
    assert IMAGE_KEY_RE.match(image_key(611))[1] == "611"
    assert IMAGE_KEY_RE.match("uploads/611") is None


def test_notes_by_layer_trimmed_lowercased_without_duplicates():
    notes = perfume_notes(perfume(top_notes="Orange, bergamot,, orange", middle_notes="rose",
                                  base_notes=""))
    assert notes == [("orange", "TOP"), ("bergamot", "TOP"), ("rose", "MIDDLE")]


def test_same_note_can_be_in_two_layers():
    notes = perfume_notes(perfume(top_notes="musk", middle_notes="", base_notes="musk"))
    assert notes == [("musk", "TOP"), ("musk", "BASE")]


def test_release_year():
    assert release_year("2001") == 2001
    assert release_year("") is None
    assert release_year("0") is None
    assert release_year(" 1921 ") == 1921
