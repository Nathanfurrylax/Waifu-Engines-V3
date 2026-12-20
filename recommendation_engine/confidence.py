"""Calcul de la confiance (distincte du score de compatibilité)."""

from __future__ import annotations

from recommendation_engine.feature_extraction import ExtractedFeatures
from recommendation_engine.types import UserProfile


def compute_confidence(
    features: ExtractedFeatures,
    similarity_coverage: float,
    profile: UserProfile,
) -> float:
    """Retourne un indice de confiance sur [0, 100], indépendant de la compatibilité."""
    completeness_term = features.completeness * 0.35
    trait_conf_term = features.average_confidence * 0.25
    coverage_term = max(0.0, min(1.0, similarity_coverage)) * 0.20
    user_maturity_term = min(1.0, profile.interaction_count / 15.0) * 0.20
    contradiction_penalty = min(0.25, len(features.contradictory_keys) * 0.06)

    raw = (
        completeness_term
        + trait_conf_term
        + coverage_term
        + user_maturity_term
        - contradiction_penalty
    )
    return round(max(0.0, min(100.0, raw * 100.0)), 1)
