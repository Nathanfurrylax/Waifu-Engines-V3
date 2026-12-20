"""Seuil dynamique adaptatif évitant toute suppression totale des résultats."""

from __future__ import annotations

from collections.abc import Sequence


def compute_dynamic_threshold(
    scores: Sequence[float],
    interaction_count: int,
    min_results: int = 5,
    absolute_floor: float = 20.0,
) -> float:
    """Adapte le seuil à la distribution des scores et à la maturité du profil."""
    if not scores:
        return absolute_floor

    sorted_scores = sorted(scores, reverse=True)
    # Plus le profil est mature et riche en candidats, plus le seuil devient sélectif.
    maturity_factor = min(1.0, interaction_count / 20.0)
    quantile_idx = min(
        len(sorted_scores) - 1, int(len(sorted_scores) * (0.75 - 0.35 * maturity_factor))
    )
    base_threshold = sorted_scores[quantile_idx]

    # Plafond pour garantir au moins min_results lorsque le catalogue le permet.
    guarantee_idx = min(len(sorted_scores) - 1, max(0, min_results - 1))
    guarantee_threshold = sorted_scores[guarantee_idx]

    if len(sorted_scores) <= min_results:
        return round(max(0.0, guarantee_threshold), 2)

    chosen = min(max(absolute_floor, base_threshold), guarantee_threshold)
    return round(max(0.0, chosen), 2)
