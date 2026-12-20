"""Suite de tests unitaires du moteur de recommandation (exécutable avec Python standard)."""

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
from recommendation_engine.dynamic_threshold import compute_dynamic_threshold
from recommendation_engine.evaluation import evaluate_batch_by_category, ndcg_at_k, precision_at_k
from recommendation_engine.feature_extraction import extract_features
from recommendation_engine.preference_learning import build_user_profile
from recommendation_engine.similarity import compare_features


class TestRecommendationEngine(unittest.TestCase):
    def test_unknown_trait_never_penalizes_similarity_but_lowers_confidence(self) -> None:
        complete_a = CharacterRecord(
            character_id="a",
            name="A",
            traits=[
                TraitEntry("personality", "calm", TraitStatus.CONFIRMED, 1.0, 0.95),
                TraitEntry("archetype", "kuudere", TraitStatus.CONFIRMED, 1.0, 0.95),
                TraitEntry("appearance", "violet_hair", TraitStatus.CONFIRMED, 1.0, 0.95),
            ],
        )
        complete_b = CharacterRecord(
            character_id="b",
            name="B",
            traits=[
                TraitEntry("personality", "calm", TraitStatus.CONFIRMED, 1.0, 0.95),
                TraitEntry("archetype", "kuudere", TraitStatus.CONFIRMED, 1.0, 0.95),
                TraitEntry("appearance", "violet_hair", TraitStatus.CONFIRMED, 1.0, 0.95),
            ],
        )
        unknown_hair_b = CharacterRecord(
            character_id="b_unk",
            name="B unknown",
            traits=[
                TraitEntry("personality", "calm", TraitStatus.CONFIRMED, 1.0, 0.95),
                TraitEntry("archetype", "kuudere", TraitStatus.CONFIRMED, 1.0, 0.95),
                TraitEntry("appearance", "hair_color", TraitStatus.UNKNOWN, None, 0.0),
            ],
        )
        fa = extract_features(complete_a)
        fb_full = extract_features(complete_b)
        fb_unk = extract_features(unknown_hair_b)

        sim_full = compare_features(fa, fb_full)
        sim_unk = compare_features(fa, fb_unk)
        self.assertAlmostEqual(sim_full.score, 1.0, places=4)
        self.assertAlmostEqual(sim_unk.score, 1.0, places=4)
        self.assertLess(sim_unk.coverage, sim_full.coverage)

        profile = build_user_profile(UserInteractionState(user_id="u1", favorites={"a"}), {"a": fa})
        conf_full = compute_confidence(fb_full, sim_full.coverage, profile)
        conf_unk = compute_confidence(fb_unk, sim_unk.coverage, profile)
        self.assertLess(conf_unk, conf_full)

    def test_idempotent_profile_updates(self) -> None:
        c1 = CharacterRecord("c1", "One", traits=[TraitEntry("personality", "calm")])
        fmap = {"c1": extract_features(c1)}
        state = UserInteractionState(user_id="u1", ratings={"c1": 8})
        p1 = build_user_profile(state, fmap)
        state.ratings["c1"] = 9
        p2 = build_user_profile(state, fmap)
        self.assertEqual(p1.interaction_count, 1)
        self.assertEqual(p2.interaction_count, 1)

    def test_dynamic_threshold_never_empties_results(self) -> None:
        scores = [35.0, 32.0, 30.0, 25.0]
        threshold = compute_dynamic_threshold(scores, interaction_count=50, min_results=3)
        kept = [s for s in scores if s >= threshold]
        self.assertGreaterEqual(len(kept), 3)

        # Non-régression : un candidat d'exploration à score 15 ne doit pas être supprimé
        # lorsque le catalogue est restreint.
        small_scores = [80.0, 65.0, 15.0]
        small_threshold = compute_dynamic_threshold(
            small_scores, interaction_count=5, min_results=3
        )
        self.assertLessEqual(small_threshold, 15.0)

    def test_deduplication_and_explanations_and_multi_cluster(self) -> None:
        catalog = [
            CharacterRecord(
                "fav1",
                "Fav Calm",
                universe="u1",
                traits=[
                    TraitEntry("personality", "calm"),
                    TraitEntry("archetype", "kuudere"),
                ],
            ),
            CharacterRecord(
                "fav2",
                "Fav Hyper",
                universe="u2",
                traits=[
                    TraitEntry("personality", "energetic"),
                    TraitEntry("archetype", "genki"),
                ],
            ),
            CharacterRecord(
                "dup_fav1",
                "Dup",
                canonical_id="fav1",
                universe="u1",
                traits=[
                    TraitEntry("personality", "calm"),
                    TraitEntry("archetype", "kuudere"),
                ],
            ),
            CharacterRecord(
                "rejected",
                "No",
                universe="u3",
                traits=[
                    TraitEntry("personality", "arrogant"),
                    TraitEntry("archetype", "tsundere"),
                ],
            ),
            CharacterRecord(
                "cand1",
                "Cand Calm",
                universe="u1",
                traits=[
                    TraitEntry("personality", "calm"),
                    TraitEntry("archetype", "kuudere"),
                ],
            ),
            CharacterRecord(
                "cand2",
                "Cand Hyper",
                universe="u4",
                traits=[
                    TraitEntry("personality", "energetic"),
                    TraitEntry("archetype", "genki"),
                ],
            ),
            CharacterRecord(
                "cand3",
                "Cand New",
                universe="u5",
                traits=[
                    TraitEntry("personality", "mysterious"),
                    TraitEntry("archetype", "dandere"),
                    TraitEntry("appearance", "hair_color", TraitStatus.UNKNOWN, None, 0.0),
                ],
            ),
        ]
        state = UserInteractionState(
            user_id="u1",
            favorites={"fav1", "fav2"},
            feedback={"rejected": FeedbackType.NOT_INTERESTED},
        )
        engine = RecommendationEngine()
        batch = engine.recommend(catalog, state, limit=5)
        returned_ids = {item.character_id for item in batch.items}
        self.assertNotIn("fav1", returned_ids)
        self.assertNotIn("dup_fav1", returned_ids)
        self.assertNotIn("rejected", returned_ids)
        self.assertEqual(len(batch.items), 3)
        for item in batch.items:
            self.assertTrue(item.is_estimated)
            self.assertGreaterEqual(item.compatibility, 0.0)
            self.assertLessEqual(item.compatibility, 100.0)
            self.assertGreaterEqual(len(item.reasons), 1)
        cand3 = next(i for i in batch.items if i.character_id == "cand3")
        self.assertIn("appearance.hair_color", cand3.unknown_traits_ignored)

    def test_evaluation_metrics_per_category(self) -> None:
        self.assertAlmostEqual(precision_at_k(["a", "b", "c"], {"a", "c"}, 3), 2 / 3)
        self.assertGreater(ndcg_at_k(["a", "b"], {"a"}, 2), ndcg_at_k(["b", "a"], {"a"}, 2))
        engine = RecommendationEngine()
        catalog = [
            CharacterRecord("f", "F", universe="u1", traits=[TraitEntry("archetype", "kuudere")]),
            CharacterRecord("x", "X", universe="u1", traits=[TraitEntry("archetype", "kuudere")]),
            CharacterRecord("y", "Y", universe="u2", traits=[TraitEntry("archetype", "genki")]),
        ]
        batch = engine.recommend(catalog, UserInteractionState("u", favorites={"f"}), limit=2)
        report = evaluate_batch_by_category(batch.items, {"x"}, {"x", "y"}, len(catalog), k=2)
        self.assertIn(RecommendationCategory.DIRECT_SIMILARITY.value, report)
        self.assertIn(RecommendationCategory.FREE_EXPLORATION.value, report)


if __name__ == "__main__":
    unittest.main()
