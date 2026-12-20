"""Apprentissage progressif et idempotent du profil de préférences utilisateur."""

from __future__ import annotations

from typing import Dict, List, Tuple

from recommendation_engine.clustering import build_preference_clusters
from recommendation_engine.feature_extraction import ExtractedFeatures, normalize_weights
from recommendation_engine.types import (
    DEFAULT_GROUP_WEIGHTS,
    FeedbackType,
    UserInteractionState,
    UserProfile,
)


def _signal_strength(char_id: str, state: UserInteractionState) -> float:
    """Calcule un signal unique par couple (user, character) pour éviter tout double comptage."""
    signal = 0.0
    if char_id in state.favorites:
        signal = max(signal, 1.0)
    if char_id in state.ratings:
        rating = max(1, min(10, state.ratings[char_id]))
        rating_signal = (rating - 5.5) / 4.5  # [-1.0, +1.0]
        if signal > 0.0:
            signal = 0.55 * signal + 0.45 * rating_signal
        else:
            signal = rating_signal
    fb = state.feedback.get(char_id)
    if fb == FeedbackType.LIKE:
        signal = max(signal, 0.7) if signal >= 0.0 else 0.25
    elif fb == FeedbackType.DISLIKE:
        signal = min(signal, -0.8)
    elif fb == FeedbackType.NOT_INTERESTED:
        signal = min(signal, -0.6)
    return max(-1.0, min(1.0, signal))


def _maturity_level(interaction_count: int) -> int:
    if interaction_count < 3:
        return 1
    if interaction_count < 10:
        return 2
    if interaction_count < 25:
        return 3
    if interaction_count < 60:
        return 4
    return 5


def _merge_weighted(
    items: List[Tuple[ExtractedFeatures, float]],
) -> Dict[str, Dict[str, float]]:
    if not items:
        return {}
    accum: Dict[str, Dict[str, float]] = {}
    totals: Dict[str, float] = {}
    for feat, weight in items:
        w = abs(weight)
        for group, traits in feat.group_vectors.items():
            bucket = accum.setdefault(group, {})
            totals[group] = totals.get(group, 0.0) + w
            for key, value in traits.items():
                bucket[key] = bucket.get(key, 0.0) + value * w
    return {
        group: {k: v / (totals.get(group, 1.0) or 1.0) for k, v in traits.items()}
        for group, traits in accum.items()
    }


def build_user_profile(
    state: UserInteractionState,
    feature_map: Dict[str, ExtractedFeatures],
) -> UserProfile:
    """Reconstruit le profil à partir de l'état courant unique sans comptage multiple."""
    touched_ids = set(state.favorites) | set(state.ratings.keys()) | set(state.feedback.keys())
    positives: List[Tuple[str, ExtractedFeatures, float]] = []
    negatives: List[Tuple[ExtractedFeatures, float]] = []
    interaction_count = 0

    for char_id in sorted(touched_ids):
        feat = feature_map.get(char_id)
        if feat is None:
            continue
        interaction_count += 1
        signal = _signal_strength(char_id, state)
        if signal > 0.05:
            positives.append((char_id, feat, signal))
        elif signal < -0.05:
            negatives.append((feat, abs(signal)))

    pos_vectors = _merge_weighted([(f, w) for _, f, w in positives])
    neg_vectors = _merge_weighted(negatives)
    weights = normalize_weights(state.custom_group_weights or DEFAULT_GROUP_WEIGHTS)
    clusters = build_preference_clusters(positives) if len(positives) >= 2 else []
    consistency = 1.0 / max(1, len(clusters)) if clusters else (0.5 if positives else 0.0)

    return UserProfile(
        user_id=state.user_id,
        maturity_level=_maturity_level(interaction_count),
        interaction_count=interaction_count,
        group_weights=weights,
        positive_vectors=pos_vectors,
        negative_vectors=neg_vectors,
        clusters=clusters,
        profile_consistency=round(consistency, 4),
    )
