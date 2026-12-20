"""Indicateurs d'évaluation du moteur (Precision@K, Recall@K, NDCG@K, Diversity@K, Coverage, Novelty)."""

from __future__ import annotations

import math
from typing import Dict, List, Sequence, Set

from recommendation_engine.types import RecommendationCategory, RecommendationItem


def precision_at_k(recommended_ids: Sequence[str], relevant_ids: Set[str], k: int) -> float:
    if k <= 0:
        return 0.0
    top = recommended_ids[:k]
    if not top:
        return 0.0
    return sum(1 for cid in top if cid in relevant_ids) / len(top)


def recall_at_k(recommended_ids: Sequence[str], relevant_ids: Set[str], k: int) -> float:
    if not relevant_ids or k <= 0:
        return 0.0
    top = recommended_ids[:k]
    return sum(1 for cid in top if cid in relevant_ids) / len(relevant_ids)


def ndcg_at_k(recommended_ids: Sequence[str], relevant_ids: Set[str], k: int) -> float:
    if not relevant_ids or k <= 0:
        return 0.0
    dcg = 0.0
    for idx, cid in enumerate(recommended_ids[:k]):
        if cid in relevant_ids:
            dcg += 1.0 / math.log2(idx + 2.0)
    ideal_hits = min(k, len(relevant_ids))
    idcg = sum(1.0 / math.log2(idx + 2.0) for idx in range(ideal_hits))
    return (dcg / idcg) if idcg > 0.0 else 0.0


def evaluate_batch_by_category(
    items: Sequence[RecommendationItem],
    relevant_ids: Set[str],
    evaluated_ids: Set[str],
    catalog_size: int,
    k: int = 10,
) -> Dict[str, Dict[str, float]]:
    grouped: Dict[str, List[RecommendationItem]] = {
        cat.value: [] for cat in RecommendationCategory
    }
    for item in items:
        grouped.setdefault(item.category.value, []).append(item)

    report: Dict[str, Dict[str, float]] = {}
    for cat_key, cat_items in grouped.items():
        ids = [it.character_id for it in cat_items]
        feedback_rate = (
            sum(1 for cid in ids if cid in evaluated_ids) / len(ids) if ids else 0.0
        )
        coverage = (len(set(ids)) / catalog_size) if catalog_size > 0 else 0.0
        report[cat_key] = {
            "count": float(len(ids)),
            "precision_at_k": round(precision_at_k(ids, relevant_ids, k), 4),
            "recall_at_k": round(recall_at_k(ids, relevant_ids, k), 4),
            "ndcg_at_k": round(ndcg_at_k(ids, relevant_ids, k), 4),
            "coverage": round(coverage, 4),
            "feedback_rate": round(feedback_rate, 4),
        }
    return report
