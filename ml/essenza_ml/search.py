"""In-memory copy of the API's visual search and decision, for the offline tools.

Mirrors PerfumeImageSearchRepository (N nearest images, best score per perfume, top 3, s2)
and RecognitionPolicy, so thresholds can be tried without the database.
"""

from __future__ import annotations

from dataclasses import dataclass

import numpy as np

from . import config

EPSILON = 1e-9


@dataclass(frozen=True)
class Candidate:
    fragrantica_id: int
    similarity: float


@dataclass(frozen=True)
class SearchResult:
    candidates: list[Candidate]
    runner_up: float  # s2

    @property
    def top(self) -> float:
        return self.candidates[0].similarity if self.candidates else 0.0


@dataclass(frozen=True)
class Thresholds:
    tau_high: float = config.TAU_HIGH
    tau_low: float = config.TAU_LOW
    delta: float = config.DELTA

    def decide(self, s1: float, s2: float) -> str:
        if s1 >= self.tau_high - EPSILON and s1 - s2 >= self.delta - EPSILON:
            return "MATCHED"
        if s1 >= self.tau_low - EPSILON:
            return "AMBIGUOUS"
        return "NOT_FOUND"


class CatalogIndex:

    def __init__(self, ids: np.ndarray, embeddings: np.ndarray):
        self.ids = ids
        self.embeddings = embeddings

    def search(self, embedding: np.ndarray, neighbours: int = config.NEIGHBOURS, limit: int = 3) -> SearchResult:
        similarities = self.embeddings @ embedding
        nearest = np.argsort(-similarities)[:neighbours]
        best: dict[int, float] = {}
        for index in nearest:
            perfume = int(self.ids[index])
            best[perfume] = max(best.get(perfume, -1.0), float(similarities[index]))
        ranked = sorted(best.items(), key=lambda item: (-item[1], item[0]))
        candidates = [Candidate(perfume, similarity) for perfume, similarity in ranked[:limit]]
        if len(candidates) >= 2:
            runner_up = candidates[1].similarity
        elif candidates:
            others = similarities[self.ids != candidates[0].fragrantica_id]
            runner_up = float(others.max()) if others.size else 0.0
        else:
            runner_up = 0.0
        return SearchResult(candidates, runner_up)
