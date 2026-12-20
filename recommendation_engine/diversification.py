"""Diversification MMR (Maximal Marginal Relevance)."""

from __future__ import annotations

from collections.abc import Callable, Sequence
from typing import TypeVar

T = TypeVar("T")


def mmr_select(
    items: Sequence[T],
    relevance_fn: Callable[[T], float],
    similarity_fn: Callable[[T, T], float],
    limit: int,
    lambda_param: float = 0.72,
) -> list[T]:
    """Sélectionne jusqu'à `limit` éléments en équilibrant pertinence et diversité."""
    if limit <= 0 or not items:
        return []
    lam = max(0.0, min(1.0, lambda_param))
    remaining = list(items)
    selected: list[T] = []

    # Premier élément : pertinence maximale
    first_idx = max(range(len(remaining)), key=lambda i: relevance_fn(remaining[i]))
    selected.append(remaining.pop(first_idx))

    while remaining and len(selected) < limit:
        best_idx = 0
        best_mmr = float("-inf")
        for idx, candidate in enumerate(remaining):
            rel = relevance_fn(candidate)
            max_sim = max(similarity_fn(candidate, chosen) for chosen in selected)
            mmr_score = lam * rel - (1.0 - lam) * max_sim
            if mmr_score > best_mmr:
                best_mmr = mmr_score
                best_idx = idx
        selected.append(remaining.pop(best_idx))
    return selected
