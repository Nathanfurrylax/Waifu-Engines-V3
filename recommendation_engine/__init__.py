"""Package indépendant du moteur de recommandation Waifu Recommendation Engine."""

from recommendation_engine.engine import RecommendationEngine
from recommendation_engine.types import (
    CharacterRecord,
    FeedbackType,
    RecommendationBatch,
    RecommendationCategory,
    RecommendationItem,
    TraitEntry,
    TraitStatus,
    UserInteractionState,
)

__all__ = [
    "CharacterRecord",
    "FeedbackType",
    "RecommendationBatch",
    "RecommendationCategory",
    "RecommendationEngine",
    "RecommendationItem",
    "TraitEntry",
    "TraitStatus",
    "UserInteractionState",
]
