from pathlib import Path

from essenza_ml.catalog import CatalogPerfume
from ingest.database import (IMAGE_KEY_RE, catalog_rating, clean_description, image_key, perfume_notes,
                             release_year)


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


def test_catalog_rating_is_the_fragrantica_average_and_votes():
    assert catalog_rating(perfume(rating_value="4.01", rating_count="154")) == (4.01, 154)
    assert catalog_rating(perfume(rating_value="3.987", rating_count="29858.0")) == (3.99, 29858)


def test_catalog_rating_missing_or_out_of_range():
    assert catalog_rating(perfume(rating_value="", rating_count="")) == (None, None)
    assert catalog_rating(perfume(rating_value="4.2", rating_count="0")) == (None, None)
    assert catalog_rating(perfume(rating_value="7", rating_count="10")) == (None, None)


def test_description_gets_back_the_spaces_around_the_name_and_brand():
    row = {"name": "Cedar Malaki", "brand": "Chopard",
           "description": "Cedar MalakibyChopardis a fragrance for women and men. This is a new fragrance."
                          "Cedar Malakiwas launched in 2023. The nose behind this fragrance is Alberto Morillas."}
    assert clean_description(perfume(**row)) == (
        "Cedar Malaki by Chopard is a fragrance for women and men. This is a new fragrance. "
        "Cedar Malaki was launched in 2023. The nose behind this fragrance is Alberto Morillas.")


def test_empty_description_is_null():
    assert clean_description(perfume(description="  ")) is None
