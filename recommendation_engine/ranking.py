"""Calcul du score de compatibilité normalisé [0, 100]."""

from __future__ import annotations

from typing import Dict, Optional

from recommendation_engine.types import DEFAULT_SCORE_COEFFS, ScoreBreakdown


def compute_compatibility(
    content_sim: float,
    embedding_sim: float,
    preference_score: float,
    discovery_score: float,
    coeffs: Optional[Dict[str, float]] = None,
) -> tuple[float, ScoreBreakdown]:
    active = coeffs or DEFAULT_SCORE_COEFFS
    total = sum(active.get(k, 0.0) for k in ("C", "E", "P", "D")) or 1.0
    c = max(0.0, min(1.0, content_sim))
    e = max(0.0, min(1.0, embedding_sim))
    p = max(0.0, min(1.0, preference_score))
    d = max(0.0, min(1.0, discovery_score))

    weighted = (
        active.get("C", 0.35) * c
        + active.get("E", 0.20) * e
        + active.get("P", 0.30) * p
        + active.get("D", 0.15) * d
    ) / total
    breakdown = ScoreBreakdown(
        content=round(c, 4),
        embedding=round(e, 4),
        preference=round(p, 4),
        discovery=round(d, 4),
    )
    return round(max(0.0, min(100.0, weighted * 100.0)), 1), breakdown
