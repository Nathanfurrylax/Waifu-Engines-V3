"""Adaptateur Jikan / MyAnimeList REST v4 (gratuit, sans clé, lecture seule)."""

from __future__ import annotations

import asyncio
from typing import Any, Callable, Dict, List, Optional
from urllib.parse import quote_plus

from providers.adapters.http_utils import http_get_json
from providers.base import CharacterProvider, ProviderCharacterDTO, ProviderMetadata
from providers.cache import TTLCache
from providers.rate_limiter import SlidingWindowRateLimiter

JIKAN_BASE_URL = "https://api.jikan.moe/v4"

GetJsonFn = Callable[[str], Dict[str, Any]]


def _parse_jikan_character(item: Dict[str, Any]) -> ProviderCharacterDTO:
    ext_id = str(item.get("mal_id", "")).strip()
    name = str(item.get("name") or "").strip() or f"MAL #{ext_id}"
    alt_names = [str(n).strip() for n in (item.get("nicknames") or []) if str(n).strip()]
    about = str(item.get("about") or "").strip()[:1000]

    images = item.get("images") or {}
    jpg = images.get("jpg") or {}
    webp = images.get("webp") or {}
    image_url = jpg.get("image_url") or webp.get("image_url")

    anime_list = item.get("anime") or []
    universe: Optional[str] = None
    if anime_list:
        first_anime = (anime_list[0] or {}).get("anime") or {}
        raw_title = first_anime.get("title")
        if raw_title:
            universe = str(raw_title).strip()

    traits: List[Dict[str, Any]] = []
    if universe:
        traits.append(
            {
                "category": "universe",
                "value": universe,
                "status": "confirmed",
                "confidence": 0.9,
                "source": "jikan",
            }
        )

    return ProviderCharacterDTO(
        provider_code="jikan",
        external_id=ext_id,
        name=name,
        source_url=item.get("url"),
        description=about,
        universe=universe,
        work_type="ANIME" if universe else None,
        alt_names=alt_names,
        traits=traits,
        primary_image_url=image_url,
        license_or_tos="https://docs.api.jikan.moe/",
    )


class JikanCharacterProvider(CharacterProvider):
    """Fournisseur Jikan v4 avec cache TTL et limitation de débit (50 RPM max)."""

    def __init__(
        self,
        get_json: Optional[GetJsonFn] = None,
        cache_ttl_seconds: float = 900.0,
        rate_limit_rpm: int = 50,
    ) -> None:
        self.metadata = ProviderMetadata(
            code="jikan",
            name="Jikan / MyAnimeList v4",
            base_url=JIKAN_BASE_URL,
            is_enabled=True,
            ml_allowed=False,
            image_allowed=False,
            rate_limit_rpm=rate_limit_rpm,
        )
        self._get_json = get_json or (lambda url: http_get_json(url))
        self._cache = TTLCache(ttl_seconds=cache_ttl_seconds)
        self._limiter = SlidingWindowRateLimiter(max_requests=rate_limit_rpm, window_seconds=60.0)

    async def _fetch(self, path: str) -> Dict[str, Any]:
        cached = self._cache.get(path)
        if cached is not None:
            return cached
        if not self._limiter.allow():
            raise RuntimeError("Quota Jikan local atteint (limite 50 req/min).")
        url = f"{JIKAN_BASE_URL}{path}"
        data = await asyncio.to_thread(self._get_json, url)
        self._cache.set(path, data)
        return data

    async def search(self, query: str) -> List[ProviderCharacterDTO]:
        needle = query.strip()
        if not needle:
            return await self.get_characters(page=1)
        encoded = quote_plus(needle)
        data = await self._fetch(
            f"/characters?q={encoded}&limit=20&order_by=favorites&sort=desc"
        )
        items = data.get("data") or []
        return [_parse_jikan_character(item) for item in items if item.get("mal_id") is not None]

    async def get_character(self, external_id: str) -> Optional[ProviderCharacterDTO]:
        clean_id = external_id.strip()
        if not clean_id.isdigit():
            return None
        data = await self._fetch(f"/characters/{clean_id}/full")
        item = data.get("data")
        return _parse_jikan_character(item) if isinstance(item, dict) else None

    async def get_characters(self, page: int = 1) -> List[ProviderCharacterDTO]:
        safe_page = max(1, page)
        data = await self._fetch(f"/top/characters?page={safe_page}&limit=20")
        items = data.get("data") or []
        return [_parse_jikan_character(item) for item in items if item.get("mal_id") is not None]

    async def health_check(self) -> bool:
        try:
            res = await self.get_character("1")
            return res is not None
        except Exception:
            return False
