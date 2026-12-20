"""Exploration prioritaire (40 % direct / 35 % voisin / 25 % libre)."""

from __future__ import annotations

from typing import Dict, List, Optional

from recommendation_engine.types import DEFAULT_EXPLORATION_RATIOS, RecommendationCategory


def compute_category_quotas(
    limit: int,
    ratios: Optional[Dict[RecommendationCategory, float]] = None,
) -> Dict[RecommendationCategory, int]:
    if limit <= 0:
        return {cat: 0 for cat in RecommendationCategory}
    active = ratios or DEFAULT_EXPLORATION_RATIOS
    total_ratio = sum(active.values()) or 1.0
    quotas: Dict[RecommendationCategory, int] = {}
    remainders: List[tuple[float, RecommendationCategory]] = []

    used = 0
    for cat in (
        RecommendationCategory.DIRECT_SIMILARITY,
        RecommendationCategory.NEIGHBOR_DISCOVERY,
        RecommendationCategory.FREE_EXPLORATION,
    ):
        exact = (active.get(cat, 0.0) / total_ratio) * limit
        base = int(exact)
        quotas[cat] = base
        used += base
        remainders.append((exact - base, cat))

    for _, cat in sorted(remainders, key=lambda x: x[0], reverse=True):
        if used >= limit:
            break
        quotas[cat] += 1
        used += 1
    return quotas


def classify_candidate(
    content_sim: float,
    discovery_score: float,
    threshold_direct: float = 0.65,
) -> RecommendationCategory:
    if content_sim >= threshold_direct:
        return RecommendationCategory.DIRECT_SIMILARITY
    if content_sim >= 0.30 or discovery_score < 0.70:
        return RecommendationCategory.NEIGHBOR_DISCOVERY
    return RecommendationCategory.FREE_EXPLORATION
