"""Extraction et normalisation des caractéristiques avec gestion stricte des données inconnues."""

from __future__ import annotations

from dataclasses import dataclass
from typing import Dict, List, Set

from recommendation_engine.types import (
    CATEGORY_TO_WEIGHT_GROUP,
    DEFAULT_GROUP_WEIGHTS,
    CharacterRecord,
    TraitStatus,
)


@dataclass
class ExtractedFeatures:
    character_id: str
    group_vectors: Dict[str, Dict[str, float]]
    observed_groups: Set[str]
    unknown_keys: List[str]
    contradictory_keys: List[str]
    completeness: float
    average_confidence: float


def map_category_to_group(category: str) -> str:
    return CATEGORY_TO_WEIGHT_GROUP.get(category.strip().lower(), "universe_atmosphere")


def normalize_weights(raw_weights: Dict[str, float]) -> Dict[str, float]:
    positive = {k: max(0.0, float(v)) for k, v in raw_weights.items() if v is not None}
    total = sum(positive.values())
    if total <= 0.0:
        return dict(DEFAULT_GROUP_WEIGHTS)
    return {k: v / total for k, v in positive.items()}


def extract_features(character: CharacterRecord) -> ExtractedFeatures:
    """Transforme une fiche en vecteurs pondérés par groupe sans jamais pénaliser les inconnus."""
    group_vectors: Dict[str, Dict[str, float]] = {}
    observed_groups: Set[str] = set()
    unknown_keys: List[str] = []
    contradictory_keys: List[str] = []
    confidences: List[float] = []

    for trait in character.traits:
        key = f"{trait.category.strip().lower()}.{trait.normalized_value()}"
        if trait.status in (TraitStatus.UNKNOWN, TraitStatus.ABSENT):
            unknown_keys.append(key)
            continue

        if trait.status == TraitStatus.CONTRADICTORY:
            contradictory_keys.append(key)

        eff = trait.effective_weight()
        if eff is None or eff <= 0.0:
            unknown_keys.append(key)
            continue

        group = map_category_to_group(trait.category)
        observed_groups.add(group)
        bucket = group_vectors.setdefault(group, {})
        bucket[key] = max(bucket.get(key, 0.0), eff)
        confidences.append(max(0.0, min(1.0, trait.confidence)))

    total_groups = len(DEFAULT_GROUP_WEIGHTS)
    completeness = len(observed_groups) / total_groups if total_groups else 0.0
    avg_conf = sum(confidences) / len(confidences) if confidences else 0.0

    return ExtractedFeatures(
        character_id=character.character_id,
        group_vectors=group_vectors,
        observed_groups=observed_groups,
        unknown_keys=sorted(set(unknown_keys)),
        contradictory_keys=sorted(set(contradictory_keys)),
        completeness=round(completeness, 4),
        average_confidence=round(avg_conf, 4),
    )
