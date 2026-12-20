"""Tests unitaires de la couche providers (exécutables avec Python standard)."""

import asyncio
import unittest

from providers.adapters.manual_adapter import ManualCharacterProvider
from providers.base import ProviderCharacterDTO
from providers.cache import TTLCache
from providers.deduplication import deduplicate_normalized
from providers.rate_limiter import SlidingWindowRateLimiter
from providers.registry import ProviderRegistry
from providers.validation import normalize_character_dto, validate_character_dto


class TestProviders(unittest.TestCase):
    def test_manual_provider_and_registry(self) -> None:
        provider = ManualCharacterProvider()
        dto = ProviderCharacterDTO(
            provider_code="manual",
            external_id="entry-1",
            name="Test  Character",
            universe="Fantasy",
            alt_names=["TC"],
        )
        ok, errors = validate_character_dto(dto)
        self.assertTrue(ok, errors)
        provider.add(dto)

        registry = ProviderRegistry()
        registry.register(provider)
        self.assertIsNotNone(registry.get("manual"))
        registry.disable("manual")
        self.assertIsNone(registry.get("manual"))
        registry.enable("manual")

        found = asyncio.run(provider.search("fantasy"))
        self.assertEqual(len(found), 1)
        self.assertTrue(asyncio.run(provider.health_check()))

    def test_deduplication_preserves_sources(self) -> None:
        rec_a = normalize_character_dto(
            ProviderCharacterDTO("src_a", "1", "Heroine A", universe="Sci-Fi")
        )
        rec_b = normalize_character_dto(
            ProviderCharacterDTO("src_b", "99", "heroine a", universe="sci-fi", description="Desc")
        )
        unique, dup_count = deduplicate_normalized([rec_a, rec_b])
        self.assertEqual(len(unique), 1)
        self.assertEqual(dup_count, 1)
        self.assertEqual(len(unique[0]["sources"]), 2)
        self.assertEqual(unique[0]["description"], "Desc")

    def test_cache_and_rate_limiter(self) -> None:
        cache = TTLCache(ttl_seconds=10.0)
        cache.set("k", "v")
        self.assertEqual(cache.get("k"), "v")

        limiter = SlidingWindowRateLimiter(max_requests=2, window_seconds=60.0)
        self.assertTrue(limiter.allow())
        self.assertTrue(limiter.allow())
        self.assertFalse(limiter.allow())


if __name__ == "__main__":
    unittest.main()
