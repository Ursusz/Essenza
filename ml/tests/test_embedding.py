import os

import numpy as np
import pytest
from PIL import Image

from essenza_ml import config
from essenza_ml.embedding import pad_embeddings


def test_padding_keeps_cosine_similarity_and_norm():
    rng = np.random.default_rng(1)
    vectors = rng.normal(size=(2, 768)).astype(np.float32)
    vectors /= np.linalg.norm(vectors, axis=1, keepdims=True)
    padded = pad_embeddings(vectors)
    assert padded.shape == (2, config.EMBEDDING_DIMENSIONS)
    assert np.linalg.norm(padded, axis=1) == pytest.approx([1, 1], abs=1e-6)
    assert padded[0] @ padded[1] == pytest.approx(vectors[0] @ vectors[1], abs=1e-6)


def test_wider_model_is_refused():
    with pytest.raises(ValueError):
        pad_embeddings(np.zeros((1, config.EMBEDDING_DIMENSIONS + 1), dtype=np.float32))


@pytest.mark.skipif(not os.environ.get("ESSENZA_MODEL_TESTS"), reason="loads the real models; set ESSENZA_MODEL_TESTS=1")
def test_real_model_gives_normalised_1024_vectors():
    from essenza_ml.embedding import Embedder

    embedding = Embedder("cpu").embed([Image.new("RGB", (300, 300), (120, 60, 30))])
    assert embedding.shape == (1, config.EMBEDDING_DIMENSIONS)
    assert np.linalg.norm(embedding[0]) == pytest.approx(1, abs=1e-5)
