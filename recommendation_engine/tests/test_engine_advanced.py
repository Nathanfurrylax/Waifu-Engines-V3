"""Tests unitaires avancés du moteur : quotas 40/35/25, MMR, multi-clusters, pénalité négative et poids."""

import unittest

from recommendation_engine import (
    CharacterRecord,
    FeedbackType,
    RecommendationCategory,
    RecommendationEngine,
    TraitEntry,
    TraitStatus,
    UserInteractionState,
)
from recommendation_engine.confidence import compute_confidence
from recommendation_engine.diversification import mmr_select
from recommendation_engine.exploration import compute_category_quotas
from recommendation_engine.feature_extraction import extract_features
from recommendation_engine.preference_learning import build_user_profile


class TestRecommendationEngineAdvanced(unittest.TestCase):
    def test_default_exploration_quotas_40_35_25(self) -> None:
        quotas = compute_category_quotas(20)
        self.assertEqual(quotas[RecommendationCategory.DIRECT_SIMILARITY], 8)
        self.assertEqual(quotas[RecommendationCategory.NEIGHBOR_DISCOVERY], 7)
        self.assertEqual(quotas[RecommendationCategory.FREE_EXPLORATION], 5)
        self.assertEqual(sum(quotas.values()), 20)

    def test_mmr_prefers_diversity_over_near_duplicates(self) -> None:
        items = [
            ("a1", 0.95, "group_a"),
            ("a2", 0.94, "group_a"),
            ("b1", 0.85, "group_b"),
        ]
        selected = mmr_select(
            items,
            relevance_fn=lambda x: x[1],
            similarity_fn=lambda x, y: 1.0 if x[2] == y[2] else 0.0,
            limit=2,
            lambda_param=0.65,
        )
        self.assertEqual([x[0] for x in selected], ["a1", "b1"])

    def test_multi_profile_clustering_detects_two_tastes(self) -> None:
        c_calm = CharacterRecord(
            "f1",
            "Calm",
            traits=[
                TraitEntry("personality", "calm"),
                TraitEntry("archetype", "kuudere"),
            ],
        )
        c_hyper = CharacterRecord(
            "f2",
            "Hyper",
            traits=[
                TraitEntry("personality", "energetic"),
                TraitEntry("archetype", "genki"),
            ],
        )
        fmap = {c.character_id: extract_features(c) for c in (c_calm, c_hyper)}
        profile = build_user_profile(UserInteractionState("u", favorites={"f1", "f2"}), fmap)
        self.assertEqual(len(profile.clusters), 2)

    def test_negative_feedback_penalizes_similar_candidate(self) -> None:
        catalog = [
            CharacterRecord(
                "fav", "Fav", universe="u1", traits=[TraitEntry("personality", "kind")]
            ),
            CharacterRecord(
                "bad", "Bad", universe="u2", traits=[TraitEntry("personality", "cruel")]
            ),
            CharacterRecord(
                "like_fav", "Good", universe="u1", traits=[TraitEntry("personality", "kind")]
            ),
            CharacterRecord(
                "like_bad", "Bad2", universe="u2", traits=[TraitEntry("personality", "cruel")]
            ),
        ]
        state = UserInteractionState("u", favorites={"fav"}, feedback={"bad": FeedbackType.DISLIKE})
        batch = RecommendationEngine().recommend(catalog, state, limit=2)
        scores = {i.character_id: i.compatibility for i in batch.items}
        self.assertGreater(scores["like_fav"], scores["like_bad"])

    def test_contradictory_trait_lowers_confidence(self) -> None:
        clean = CharacterRecord(
            "a",
            "Clean",
            traits=[
                TraitEntry("personality", "calm", TraitStatus.CONFIRMED, 1.0, 0.9),
                TraitEntry("archetype", "kuudere", TraitStatus.CONFIRMED, 1.0, 0.9),
            ],
        )
        contradicted = CharacterRecord(
            "b",
            "Mixed",
            traits=[
                TraitEntry("personality", "calm", TraitStatus.CONTRADICTORY, 1.0, 0.9),
                TraitEntry("archetype", "kuudere", TraitStatus.CONFIRMED, 1.0, 0.9),
            ],
        )
        f_clean = extract_features(clean)
        f_contra = extract_features(contradicted)
        profile = build_user_profile(UserInteractionState("u", favorites={"a"}), {"a": f_clean})
        self.assertLess(
            compute_confidence(f_contra, 1.0, profile),
            compute_confidence(f_clean, 1.0, profile),
        )


if __name__ == "__main__":
    unittest.main()
