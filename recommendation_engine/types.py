"""Types et modèles de données indépendants du moteur de recommandation."""

from __future__ import annotations

from dataclasses import dataclass, field
from enum import Enum


class TraitStatus(str, Enum):
    CONFIRMED = "confirmed"
    ESTIMATED = "estimated"
    UNKNOWN = "unknown"
    ABSENT = "absent"
    CONTRADICTORY = "contradictory"


class FeedbackType(str, Enum):
    LIKE = "like"
    NEUTRAL = "neutral"
    DISLIKE = "dislike"
    NOT_INTERESTED = "not_interested"


class RecommendationCategory(str, Enum):
    DIRECT_SIMILARITY = "direct_similarity"
    NEIGHBOR_DISCOVERY = "neighbor_discovery"
    FREE_EXPLORATION = "free_exploration"


DEFAULT_GROUP_WEIGHTS: dict[str, float] = {
    "personality": 0.25,
    "appearance_style": 0.20,
    "archetype": 0.20,
    "behavior": 0.15,
    "universe_atmosphere": 0.10,
    "narrative_role": 0.10,
}

CATEGORY_TO_WEIGHT_GROUP: dict[str, str] = {
    "personality": "personality",
    "temperament": "personality",
    "appearance": "appearance_style",
    "style": "appearance_style",
    "archetype": "archetype",
    "relational": "behavior",
    "abilities": "behavior",
    "universe": "universe_atmosphere",
    "species": "universe_atmosphere",
    "role": "narrative_role",
}

DEFAULT_SCORE_COEFFS: dict[str, float] = {
    "C": 0.35,  # Similarité structurelle des caractéristiques
    "E": 0.20,  # Similarité sémantique (embeddings)
    "P": 0.30,  # Correspondance avec le profil appris
    "D": 0.15,  # Potentiel de découverte
}

DEFAULT_EXPLORATION_RATIOS: dict[RecommendationCategory, float] = {
    RecommendationCategory.DIRECT_SIMILARITY: 0.40,
    RecommendationCategory.NEIGHBOR_DISCOVERY: 0.35,
    RecommendationCategory.FREE_EXPLORATION: 0.25,
}


@dataclass(frozen=True)
class TraitEntry:
    category: str
    value: str
    status: TraitStatus = TraitStatus.CONFIRMED
    intensity: float | None = 1.0
    confidence: float = 0.8
    source: str = "manual"

    def normalized_value(self) -> str:
        return self.value.strip().lower().replace(" ", "_")

    def effective_weight(self) -> float | None:
        """Retourne le poids effectif ou None si le trait ne doit pas participer."""
        if self.status in (TraitStatus.UNKNOWN, TraitStatus.ABSENT):
            return None
        base_intensity = 1.0 if self.intensity is None else max(0.0, min(1.0, self.intensity))
        conf = max(0.0, min(1.0, self.confidence))
        status_factor = {
            TraitStatus.CONFIRMED: 1.0,
            TraitStatus.ESTIMATED: 0.75,
            TraitStatus.CONTRADICTORY: 0.35,
        }.get(self.status, 1.0)
        return base_intensity * conf * status_factor


@dataclass
class CharacterRecord:
    character_id: str
    name: str
    slug: str = ""
    description: str = ""
    universe: str | None = None
    work_type: str | None = None
    traits: list[TraitEntry] = field(default_factory=list)
    canonical_id: str | None = None

    def effective_id(self) -> str:
        return self.canonical_id or self.character_id

    def primary_archetype(self) -> str | None:
        for trait in self.traits:
            if trait.category.lower() == "archetype" and trait.status not in (
                TraitStatus.UNKNOWN,
                TraitStatus.ABSENT,
            ):
                return trait.normalized_value()
        return None


@dataclass
class UserInteractionState:
    user_id: str
    favorites: set[str] = field(default_factory=set)
    ratings: dict[str, int] = field(default_factory=dict)  # character_id -> 1..10
    feedback: dict[str, FeedbackType] = field(default_factory=dict)
    seen_in_session: set[str] = field(default_factory=set)
    custom_group_weights: dict[str, float] | None = None


@dataclass
class PreferenceCluster:
    cluster_index: int
    member_ids: list[str]
    group_vectors: dict[str, dict[str, float]]
    archetype_hint: str | None = None


@dataclass
class UserProfile:
    user_id: str
    maturity_level: int
    interaction_count: int
    group_weights: dict[str, float]
    positive_vectors: dict[str, dict[str, float]]
    negative_vectors: dict[str, dict[str, float]]
    clusters: list[PreferenceCluster] = field(default_factory=list)
    profile_consistency: float = 0.5


@dataclass(frozen=True)
class ScoreBreakdown:
    content: float
    embedding: float
    preference: float
    discovery: float


@dataclass(frozen=True)
class RecommendationReason:
    trait: str
    similarity: float
    detail: str


@dataclass(frozen=True)
class RecommendationItem:
    character_id: str
    slug: str
    compatibility: float
    confidence: float
    category: RecommendationCategory
    score_breakdown: ScoreBreakdown
    reasons: list[RecommendationReason]
    unknown_traits_ignored: list[str]
    model_version: str
    embedding_version: str
    is_estimated: bool = True
    cluster_index: int | None = None


@dataclass(frozen=True)
class RecommendationBatch:
    items: list[RecommendationItem]
    threshold_applied: float
    mmr_lambda: float
    allocation: dict[str, int]
    model_version: str
    embedding_version: str
