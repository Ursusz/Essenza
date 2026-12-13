import numpy as np
import pytest

from essenza_ml.search import CatalogIndex, Thresholds


def unit(*values) -> np.ndarray:
    vector = np.array(values, dtype=np.float32)
    return vector / np.linalg.norm(vector)


@pytest.mark.parametrize("s1, s2, expected", [
    (0.95, 0.50, "MATCHED"),
    (0.85, 0.80, "MATCHED"),  # both bounds inclusive
    (0.90, 0.00, "MATCHED"),
    (0.95, 0.93, "AMBIGUOUS"),  # flanker: gap below delta
    (0.84, 0.10, "AMBIGUOUS"),
    (0.60, 0.10, "AMBIGUOUS"),
    (0.59, 0.10, "NOT_FOUND"),
    (0.00, 0.00, "NOT_FOUND"),
])
def test_decision_mirrors_the_api(s1, s2, expected):
    """Same cases as RecognitionPolicyTest in the API."""
    assert Thresholds(0.85, 0.60, 0.05).decide(s1, s2) == expected


def test_best_image_per_perfume_and_runner_up():
    ids = np.array([1, 1, 2, 3])
    embeddings = np.stack([unit(1, 0, 0), unit(1, 0.1, 0), unit(1, 1, 0), unit(0, 0, 1)])
    result = CatalogIndex(ids, embeddings).search(unit(1, 0, 0))
    assert [c.fragrantica_id for c in result.candidates] == [1, 2, 3]
    assert result.top == pytest.approx(1.0)
    assert result.runner_up == pytest.approx(result.candidates[1].similarity)


def test_runner_up_is_searched_beyond_the_neighbours_of_a_single_perfume():
    ids = np.array([1, 1, 2])
    embeddings = np.stack([unit(1, 0), unit(1, 0.05), unit(0, 1)])
    result = CatalogIndex(ids, embeddings).search(unit(1, 0), neighbours=2)
    assert [c.fragrantica_id for c in result.candidates] == [1]
    assert result.runner_up == pytest.approx(0.0, abs=1e-6)  # perfume 2 is orthogonal
