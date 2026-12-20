"""Calculs de similarité (pondérée, Jaccard, cosinus) sans pénaliser les traits inconnus."""

from __future__ import annotations

import math
from dataclasses import dataclass
from typing import Dict, List, Optional

from recommendation_engine.feature_extraction import ExtractedFeatures, normalize_weights
from recommendation_engine.types import DEFAULT_GROUP_WEIGHTS


@dataclass(frozen=True)
class SimilarityResult:
    score: float  # [0, 1]
    coverage: float  # part de poids effectivement comparable [0, 1]
    group_scores: Dict[str, float]
    ignored_groups: List[str]


def cosine_similarity_dict(vec_a: Dict[str, float], vec_b: Dict[str, float]) -> float:
    if not vec_a or not vec_b:
        return 0.0
    dot = sum(val * vec_b.get(k, 0.0) for k, val in vec_a.items())
    norm_a = math.sqrt(sum(val * val for val in vec_a.values()))
    norm_b = math.sqrt(sum(val * val for val in vec_b.values()))
    if norm_a == 0.0 or norm_b == 0.0:
        return 0.0
    return max(0.0, min(1.0, dot / (norm_a * norm_b)))


def weighted_jaccard_similarity(vec_a: Dict[str, float], vec_b: Dict[str, float]) -> float:
    keys = set(vec_a.keys()) | set(vec_b.keys())
    if not keys:
        return 0.0
    inter = sum(min(vec_a.get(k, 0.0), vec_b.get(k, 0.0)) for k in keys)
    union = sum(max(vec_a.get(k, 0.0), vec_b.get(k, 0.0)) for k in keys)
    if union == 0.0:
        return 0.0
    return max(0.0, min(1.0, inter / union))


def compare_features(
    features_a: ExtractedFeatures,
    features_b: ExtractedFeatures,
    group_weights: Optional[Dict[str, float]] = None,
) -> SimilarityResult:
    """Compare deux fiches en ignorant strictement tout groupe absent ou inconnu d'un côté."""
    weights = normalize_weights(group_weights or DEFAULT_GROUP_WEIGHTS)
    weighted_sum = 0.0
    comparable_weight = 0.0
    group_scores: Dict[str, float] = {}
    ignored_groups: List[str] = []

    for group, weight in weights.items():
        if weight <= 0.0:
            continue
        vec_a = features_a.group_vectors.get(group)
        vec_b = features_b.group_vectors.get(group)
        if not vec_a or not vec_b:
            ignored_groups.append(group)
            continue
        cos_val = cosine_similarity_dict(vec_a, vec_b)
        jac_val = weighted_jaccard_similarity(vec_a, vec_b)
        blended = 0.6 * cos_val + 0.4 * jac_val
        group_scores[group] = round(blended, 4)
        weighted_sum += weight * blended
        comparable_weight += weight

    score = (weighted_sum / comparable_weight) if comparable_weight > 0.0 else 0.0
    return SimilarityResult(
        score=max(0.0, min(1.0, score)),
        coverage=max(0.0, min(1.0, comparable_weight)),
        group_scores=group_scores,
        ignored_groups=ignored_groups,
    )


def compare_vector_dicts(
    group_vectors_a: Dict[str, Dict[str, float]],
    group_vectors_b: Dict[str, Dict[str, float]],
    group_weights: Optional[Dict[str, float]] = None,
) -> SimilarityResult:
    """Variante directe utilisée pour comparer un profil appris à une fiche candidate."""
    fake_a = ExtractedFeatures("a", group_vectors_a, set(group_vectors_a.keys()), [], [], 1.0, 1.0)
    fake_b = ExtractedFeatures("b", group_vectors_b, set(group_vectors_b.keys()), [], [], 1.0, 1.0)
    return compare_features(fake_a, fake_b, group_weights)
