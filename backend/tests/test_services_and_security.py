"""Tests d'intégration et de sécurité des services backend (isolation multi-utilisateurs, RGPD, Discord link)."""

import unittest

from backend.app.repositories.interfaces import StoredEvent
from backend.app.repositories.memory_repo import InMemoryRepository
from backend.app.services.core_services import (
    CatalogService,
    DiscordLinkService,
    InteractionService,
    RecommendationService,
)
from recommendation_engine.types import CharacterRecord, FeedbackType, TraitEntry, TraitStatus


class TestBackendServicesAndSecurity(unittest.TestCase):
    def setUp(self) -> None:
        self.repo = InMemoryRepository()
        self.repo.save_character(
            CharacterRecord(
                "c1", "Hero A", slug="hero-a", universe="Fantasy",
                traits=[
                    TraitEntry("personality", "calm", TraitStatus.CONFIRMED, 1.0, 0.9),
                    TraitEntry("archetype", "kuudere", TraitStatus.CONFIRMED, 1.0, 0.9),
                    TraitEntry("appearance", "hair_color", TraitStatus.UNKNOWN, None, 0.0),
                ],
            )
        )
        self.repo.save_character(
            CharacterRecord(
                "c2", "Hero B", slug="hero-b", universe="Sci-Fi",
                traits=[
                    TraitEntry("personality", "calm", TraitStatus.CONFIRMED, 1.0, 0.9),
                    TraitEntry("archetype", "genki", TraitStatus.CONFIRMED, 1.0, 0.9),
                    TraitEntry("appearance", "blue_hair", TraitStatus.CONFIRMED, 1.0, 0.9),
                ],
            )
        )
        self.repo.save_character(
            CharacterRecord(
                "c3", "Hero C", slug="hero-c", universe="Fantasy",
                traits=[
                    TraitEntry("personality", "energetic", TraitStatus.CONFIRMED, 1.0, 0.9),
                    TraitEntry("archetype", "tsundere", TraitStatus.CONFIRMED, 1.0, 0.9),
                ],
            )
        )
        self.catalog = CatalogService(self.repo)
        self.interactions = InteractionService(self.repo)
        self.recs = RecommendationService(self.repo)
        self.discord = DiscordLinkService(self.repo, ttl_seconds=60.0)

    def test_strict_user_isolation_favorites_ratings_feedback_history(self) -> None:
        self.interactions.add_favorite("user_a", "c1")
        self.interactions.rate("user_a", "c1", 9)
        self.interactions.send_feedback("user_a", "c2", FeedbackType.DISLIKE)
        self.recs.get_or_refresh("user_a", limit=5, force_refresh=True)

        self.assertEqual([c.character_id for c in self.interactions.list_favorites("user_a")], ["c1"])
        self.assertEqual(self.interactions.list_favorites("user_b"), [])
        self.assertEqual(self.repo.list_ratings("user_b"), {})
        self.assertEqual(self.repo.list_feedback("user_b"), {})
        self.assertEqual(self.recs.get_history("user_b"), [])
        self.assertEqual(len(self.recs.get_history("user_a")), 1)

    def test_rating_validation_and_idempotent_events(self) -> None:
        with self.assertRaises(ValueError):
            self.interactions.rate("user_a", "c1", 0)
        with self.assertRaises(ValueError):
            self.interactions.rate("user_a", "c1", 11)

        ev1 = self.interactions.rate("user_a", "c1", 7)
        ev2 = self.interactions.rate("user_a", "c1", 9)
        self.assertEqual(ev1, "rating_created")
        self.assertEqual(ev2, "rating_updated")
        self.assertEqual(self.repo.list_ratings("user_a")["c1"], 9)

        self.assertTrue(self.repo.append_event(StoredEvent("user_a", "view", idempotency_key="k1")))
        self.assertFalse(self.repo.append_event(StoredEvent("user_a", "view", idempotency_key="k1")))

    def test_compare_characters_marks_unknown_not_penalized(self) -> None:
        comparison = self.catalog.compare_characters("c1", "c2")
        self.assertIsNotNone(comparison)
        assert comparison is not None
        self.assertTrue(comparison["is_estimated"])
        by_cat = {row["category"]: row["relation"] for row in comparison["details"]}
        self.assertEqual(by_cat["personality"], "match")
        self.assertEqual(by_cat["archetype"], "different")
        self.assertEqual(by_cat["appearance"], "unknown_not_penalized")
        self.assertIn("appearance.hair_color", comparison["unknown_traits"])

    def test_discord_link_code_single_use_and_expiry(self) -> None:
        code, expires_at = self.discord.generate_link_code("user_a", now_ts=1000.0)
        self.assertIsNotNone(code)
        self.assertEqual(expires_at, 1060.0)

        # Code expiré refusé
        expired_code, _ = self.discord.generate_link_code("user_a", now_ts=1000.0)
        self.assertIsNone(self.discord.verify_link_code(expired_code, "disc_9", now_ts=1200.0))

        # Usage unique valide puis refusé en réutilisation
        linked = self.discord.verify_link_code(code, "disc_1", now_ts=1020.0)
        self.assertEqual(linked, "user_a")
        self.assertEqual(self.discord.resolve_user("disc_1"), "user_a")
        self.assertIsNone(self.discord.verify_link_code(code, "disc_2", now_ts=1025.0))

    def test_gdpr_delete_user_data_cascades(self) -> None:
        self.interactions.add_favorite("user_del", "c1")
        self.interactions.rate("user_del", "c1", 8)
        self.recs.get_or_refresh("user_del", limit=3, force_refresh=True)
        code, _ = self.discord.generate_link_code("user_del", now_ts=10.0)
        self.discord.verify_link_code(code, "disc_del", now_ts=20.0)

        self.repo.delete_user_data("user_del")
        self.assertEqual(self.interactions.list_favorites("user_del"), [])
        self.assertEqual(self.repo.list_ratings("user_del"), {})
        self.assertEqual(self.recs.get_history("user_del"), [])
        self.assertIsNone(self.discord.resolve_user("disc_del"))


if __name__ == "__main__":
    unittest.main()
