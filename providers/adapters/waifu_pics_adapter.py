"""Adaptateur Waifu.pics strictement SFW (gratuit, sans clé, illustrations uniquement)."""

from __future__ import annotations

import asyncio
import hashlib
from collections.abc import Callable
from typing import Any

from providers.adapters.http_utils import http_get_json, http_post_json
from providers.base import CharacterProvider, ProviderCharacterDTO, ProviderMetadata
from providers.cache import TTLCache
from providers.rate_limiter import SlidingWindowRateLimiter

WAIFU_PICS_BASE_URL = "https://api.waifu.pics"

# Liste blanche strictement SFW (aucun endpoint /nsfw autorisé).
ALLOWED_SFW_CATEGORIES = frozenset(
    {
        "waifu",
        "neko",
        "shinobu",
        "megumin",
        "smile",
        "wave",
        "wink",
        "happy",
        "dance",
        "pat",
        "hug",
        "cuddle",
        "blush",
        "smug",
        "awoo",
    }
)

GetJsonFn = Callable[[str], dict[str, Any]]
PostJsonFn = Callable[[str, dict[str, Any]], dict[str, Any]]


def _url_to_id(category: str, url: str) -> str:
    digest = hashlib.sha1(url.encode("utf-8"), usedforsecurity=False).hexdigest()[:12]
    return f"{category}_{digest}"


class WaifuPicsProvider(CharacterProvider):
    """Fournisseur d'illustrations SFW aléatoires via api.waifu.pics."""

    def __init__(
        self,
        get_json: GetJsonFn | None = None,
        post_json: PostJsonFn | None = None,
        default_category: str = "waifu",
        cache_ttl_seconds: float = 120.0,
        rate_limit_rpm: int = 30,
    ) -> None:
        safe_category = self._validate_category(default_category)
        self.default_category = safe_category
        self.metadata = ProviderMetadata(
            code="waifu_pics",
            name="Waifu.pics (SFW)",
            base_url=WAIFU_PICS_BASE_URL,
            is_enabled=True,
            ml_allowed=False,
            image_allowed=True,
            rate_limit_rpm=rate_limit_rpm,
        )
        self._get_json = get_json or (lambda url: http_get_json(url))
        self._post_json = post_json or (lambda url, body: http_post_json(url, body))
        self._cache: TTLCache[list[ProviderCharacterDTO]] = TTLCache(ttl_seconds=cache_ttl_seconds)
        self._limiter = SlidingWindowRateLimiter(max_requests=rate_limit_rpm, window_seconds=60.0)

    @staticmethod
    def _validate_category(category: str) -> str:
        normalized = category.strip().lower()
        if normalized not in ALLOWED_SFW_CATEGORIES:
            raise ValueError(
                f"Catégorie '{category}' refusée : seules les catégories SFW autorisées sont acceptées."
            )
        return normalized

    def _to_dto(self, category: str, image_url: str) -> ProviderCharacterDTO:
        ext_id = _url_to_id(category, image_url)
        return ProviderCharacterDTO(
            provider_code="waifu_pics",
            external_id=ext_id,
            name=f"Illustration SFW ({category})",
            source_url=image_url,
            description=(
                "Image SFW aléatoire fournie par waifu.pics. "
                "Aucune métadonnée de traits n'est inventée pour le moteur de recommandation."
            ),
            universe=None,
            work_type="illustration_sfw",
            traits=[],
            primary_image_url=image_url,
            license_or_tos="https://waifu.pics/docs",
        )

    async def get_random_image(self, category: str | None = None) -> str | None:
        cat = self._validate_category(category or self.default_category)
        if not self._limiter.allow():
            raise RuntimeError("Quota Waifu.pics local atteint.")
        url = f"{WAIFU_PICS_BASE_URL}/sfw/{cat}"
        data = await asyncio.to_thread(self._get_json, url)
        img_url = data.get("url")
        return str(img_url) if img_url else None

    async def search(self, query: str) -> list[ProviderCharacterDTO]:
        needle = query.strip().lower()
        cat = needle if needle in ALLOWED_SFW_CATEGORIES else self.default_category
        return await self._fetch_many(cat)

    async def get_character(self, external_id: str) -> ProviderCharacterDTO | None:
        # waifu.pics ne propose pas d'endpoint de recherche par ID stable.
        return None

    async def get_characters(self, page: int = 1) -> list[ProviderCharacterDTO]:
        return await self._fetch_many(self.default_category, cache_suffix=f"p{max(1, page)}")

    async def _fetch_many(
        self, category: str, cache_suffix: str = "default"
    ) -> list[ProviderCharacterDTO]:
        cat = self._validate_category(category)
        cache_key = f"many:{cat}:{cache_suffix}"
        cached = self._cache.get(cache_key)
        if cached is not None:
            return cached
        if not self._limiter.allow():
            raise RuntimeError("Quota Waifu.pics local atteint.")
        url = f"{WAIFU_PICS_BASE_URL}/many/sfw/{cat}"
        data = await asyncio.to_thread(self._post_json, url, {"exclude": []})
        files = data.get("files") or []
        results = [
            self._to_dto(cat, str(u))
            for u in files
            if isinstance(u, str) and u.startswith("https://")
        ]
        self._cache.set(cache_key, results)
        return results

    async def health_check(self) -> bool:
        try:
            url = await self.get_random_image("waifu")
            return bool(url and url.startswith("https://"))
        except Exception:
            return False
