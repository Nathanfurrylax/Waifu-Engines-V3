"""Détection de plusieurs groupes de goûts (multi-profils) chez un même utilisateur."""

from __future__ import annotations

from typing import Dict, List, Tuple

from recommendation_engine.feature_extraction import ExtractedFeatures
from recommendation_engine.similarity import compare_vector_dicts
from recommendation_engine.types import PreferenceCluster


def _average_vectors(
    items: List[Tuple[str, ExtractedFeatures, float]],
) -> Dict[str, Dict[str, float]]:
    accum: Dict[str, Dict[str, float]] = {}
    weight_sums: Dict[str, float] = {}
    for _, feat, weight in items:
        for group, traits in feat.group_vectors.items():
            target = accum.setdefault(group, {})
            weight_sums[group] = weight_sums.get(group, 0.0) + weight
            for key, value in traits.items():
                target[key] = target.get(key, 0.0) + value * weight

    result: Dict[str, Dict[str, float]] = {}
    for group, traits in accum.items():
        denom = weight_sums.get(group, 1.0) or 1.0
        result[group] = {k: v / denom for k, v in traits.items()}
    return result


def build_preference_clusters(
    positive_items: List[Tuple[str, ExtractedFeatures, float]],
    similarity_threshold: float = 0.42,
    max_clusters: int = 4,
) -> List[PreferenceCluster]:
    """Regroupe les personnages appréciés par similarité gloutonne déterministe."""
    if not positive_items:
        return []

    raw_clusters: List[List[Tuple[str, ExtractedFeatures, float]]] = []
    for item in positive_items:
        _, feat, _ = item
        best_idx = -1
        best_sim = -1.0
        for idx, cluster_items in enumerate(raw_clusters):
            centroid = _average_vectors(cluster_items)
            sim = compare_vector_dicts(feat.group_vectors, centroid).score
            if sim > best_sim:
                best_sim = sim
                best_idx = idx
        if best_idx >= 0 and (best_sim >= similarity_threshold or len(raw_clusters) >= max_clusters):
            raw_clusters[best_idx].append(item)
        else:
            raw_clusters.append([item])

    clusters: List[PreferenceCluster] = []
    for idx, items in enumerate(raw_clusters):
        centroid = _average_vectors(items)
        archetype_hint = None
        arch_bucket = centroid.get("archetype")
        if arch_bucket:
            archetype_hint = max(arch_bucket.items(), key=lambda kv: kv[1])[0].split(".", 1)[-1]
        clusters.append(
            PreferenceCluster(
                cluster_index=idx,
                member_ids=[char_id for char_id, _, _ in items],
                group_vectors=centroid,
                archetype_hint=archetype_hint,
            )
        )
    return clusters
