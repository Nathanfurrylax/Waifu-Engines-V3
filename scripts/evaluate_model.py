"""Utilitaire CLI d'évaluation hors ligne du moteur de recommandation."""

from __future__ import annotations

import json
import sys

from recommendation_engine.evaluation import evaluate_batch_by_category
from recommendation_engine.types import RecommendationBatch


def summarize_batch(
    batch: RecommendationBatch, relevant_ids: set[str], evaluated_ids: set[str], catalog_size: int
) -> str:
    report = evaluate_batch_by_category(
        items=batch.items,
        relevant_ids=relevant_ids,
        evaluated_ids=evaluated_ids,
        catalog_size=catalog_size,
        k=10,
    )
    return json.dumps(
        {
            "model_version": batch.model_version,
            "embedding_version": batch.embedding_version,
            "threshold_applied": batch.threshold_applied,
            "allocation": batch.allocation,
            "metrics_by_category": report,
        },
        indent=2,
        ensure_ascii=False,
    )


if __name__ == "__main__":
    print(
        "Connectez un export de session et de vérité terrain pour évaluer un modèle. "
        "Voir docs/TESTING.md.",
        file=sys.stderr,
    )
