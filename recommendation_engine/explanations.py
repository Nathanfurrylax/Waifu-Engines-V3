"""Génération d'explications vérifiables pour chaque recommandation."""

from __future__ import annotations

from typing import Dict, List, Optional

from recommendation_engine.types import RecommendationCategory, RecommendationReason

_GROUP_LABELS: Dict[str, str] = {
    "personality": "Personnalité",
    "appearance_style": "Apparence & style",
    "archetype": "Archétype",
    "behavior": "Comportement & capacités",
    "universe_atmosphere": "Univers & ambiance",
    "narrative_role": "Rôle narratif",
}


def build_reasons(
    group_scores: Dict[str, float],
    category: RecommendationCategory,
    cluster_index: Optional[int] = None,
    max_reasons: int = 4,
) -> List[RecommendationReason]:
    ordered = sorted(group_scores.items(), key=lambda kv: kv[1], reverse=True)
    reasons: List[RecommendationReason] = []
    for group, sim in ordered[:max_reasons]:
        label = _GROUP_LABELS.get(group, group)
        reasons.append(
            RecommendationReason(
                trait=group,
                similarity=round(sim, 4),
                detail=f"{label} compatible (estimation {round(sim * 100)}%)",
            )
        )
    if not reasons:
        if category == RecommendationCategory.FREE_EXPLORATION:
            reasons.append(
                RecommendationReason(
                    trait="exploration",
                    similarity=0.0,
                    detail="Suggestion d'exploration pour découvrir de nouveaux archétypes",
                )
            )
        else:
            reasons.append(
                RecommendationReason(
                    trait="cold_start",
                    similarity=0.0,
                    detail="Profil encore léger : suggestion initiale prudente",
                )
            )
    if cluster_index is not None:
        reasons.append(
            RecommendationReason(
                trait="cluster",
                similarity=1.0,
                detail=f"Rattaché à votre groupe de préférences #{cluster_index + 1}",
            )
        )
    return reasons
