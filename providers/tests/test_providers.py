"""Tests unitaires de la couche providers (exécutables avec Python standard)."""

import asyncio
import unittest

from providers import (
    AniListCharacterProvider,
    JikanCharacterProvider,
    ProviderRegistry,
    WaifuPicsProvider,
    build_default_registry,
)
from providers.adapters.manual_adapter import ManualCharacterProvider
from providers.base import ProviderCharacterDTO
from providers.cache import TTLCache
from providers.deduplication import deduplicate_normalized
from providers.rate_limiter import SlidingWindowRateLimiter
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

    def test_default_registry_contains_all_three_free_apis(self) -> None:
        registry = build_default_registry()
        codes = {p.metadata.code for p in registry.list_enabled()}
        self.assertTrue({"manual", "anilist", "jikan", "waifu_pics"}.issubset(codes))

    def test_anilist_adapter_parsing_and_cache(self) -> None:
        calls = 0

        def fake_post(url: str, body: dict) -> dict:
            nonlocal calls
            calls += 1
            self.assertEqual(url, "https://graphql.anilist.co")
            return {
                "data": {
                    "Page": {
                        "characters": [
                            {
                                "id": 127691,
                                "name": {"full": "Frieren", "alternative": ["フリーレン"]},
                                "description": "~!Spoiler!~ An <b>elven</b> mage.",
                                "gender": "Female",
                                "siteUrl": "https://anilist.co/character/127691",
                                "image": {"large": "https://s4.anilist.co/file/frieren.jpg"},
                                "media": {
                                    "nodes": [
                                        {
                                            "title": {
                                                "english": "Frieren: Beyond Journey's End",
                                                "romaji": "Sousou no Frieren",
                                            },
                                            "format": "TV",
                                        }
                                    ]
                                },
                            }
                        ]
                    }
                }
            }

        provider = AniListCharacterProvider(post_json=fake_post)
        res1 = asyncio.run(provider.search("Frieren"))
        res2 = asyncio.run(provider.search("Frieren"))
        self.assertEqual(calls, 1)
        self.assertEqual(len(res1), 1)
        self.assertEqual(len(res2), 1)
        self.assertEqual(res1[0].name, "Frieren")
        self.assertEqual(res1[0].universe, "Frieren: Beyond Journey's End")
        self.assertNotIn("Spoiler", res1[0].description)
        self.assertNotIn("<b>", res1[0].description)
        self.assertEqual(res1[0].primary_image_url, "https://s4.anilist.co/file/frieren.jpg")

    def test_jikan_adapter_parsing(self) -> None:
        def fake_get(url: str) -> dict:
            self.assertTrue(url.startswith("https://api.jikan.moe/v4/"))
            return {
                "data": [
                    {
                        "mal_id": 165629,
                        "name": "Violet Evergarden",
                        "nicknames": ["Auto Memory Doll"],
                        "about": "Former soldier learning the meaning of love.",
                        "url": "https://myanimelist.net/character/165629",
                        "images": {"jpg": {"image_url": "https://cdn.myanimelist.net/violet.jpg"}},
                    }
                ]
            }

        provider = JikanCharacterProvider(get_json=fake_get)
        res = asyncio.run(provider.search("Violet"))
        self.assertEqual(len(res), 1)
        self.assertEqual(res[0].external_id, "165629")
        self.assertEqual(res[0].name, "Violet Evergarden")
        self.assertEqual(res[0].alt_names, ["Auto Memory Doll"])

    def test_waifu_pics_sfw_allow_list_and_many(self) -> None:
        def fake_post(url: str, body: dict) -> dict:
            self.assertEqual(url, "https://api.waifu.pics/many/sfw/waifu")
            return {
                "files": [
                    "https://i.waifu.pics/sample1.jpg",
                    "https://i.waifu.pics/sample2.png",
                ]
            }

        def fake_get(url: str) -> dict:
            self.assertTrue(url.startswith("https://api.waifu.pics/sfw/"))
            return {"url": "https://i.waifu.pics/single.jpg"}

        provider = WaifuPicsProvider(get_json=fake_get, post_json=fake_post)
        items = asyncio.run(provider.get_characters())
        self.assertEqual(len(items), 2)
        self.assertEqual(items[0].work_type, "illustration_sfw")
        self.assertEqual(items[0].traits, [])
        self.assertTrue(asyncio.run(provider.health_check()))

        with self.assertRaises(ValueError):
            asyncio.run(provider.get_random_image("nsfw"))

        with self.assertRaises(ValueError):
            WaifuPicsProvider(default_category="blowjob")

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
        cache: TTLCache[str] = TTLCache(ttl_seconds=10.0)
        cache.set("k", "v")
        self.assertEqual(cache.get("k"), "v")

        limiter = SlidingWindowRateLimiter(max_requests=2, window_seconds=60.0)
        self.assertTrue(limiter.allow())
        self.assertTrue(limiter.allow())
        self.assertFalse(limiter.allow())


if __name__ == "__main__":
    unittest.main()
