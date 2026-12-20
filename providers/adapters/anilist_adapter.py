"""Adaptateur AniList GraphQL (gratuit, sans clé pour les lectures publiques)."""

from __future__ import annotations

import asyncio
import re
from collections.abc import Callable
from typing import Any

from providers.adapters.http_utils import http_post_json
from providers.base import CharacterProvider, ProviderCharacterDTO, ProviderMetadata
from providers.cache import TTLCache
from providers.rate_limiter import SlidingWindowRateLimiter

ANILIST_GRAPHQL_URL = "https://graphql.anilist.co"

_SEARCH_QUERY = """
query ($search: String, $page: Int, $perPage: Int) {
  Page(page: $page, perPage: $perPage) {
    characters(search: $search, sort: FAVOURITES_DESC) {
      id
      name { full alternative }
      description(asHtml: false)
      gender
      siteUrl
      image { large medium }
      media(page: 1, perPage: 1, sort: POPULARITY_DESC) {
        nodes {
          title { romaji english }
          format
        }
      }
    }
  }
}
"""

_CHARACTER_BY_ID_QUERY = """
query ($id: Int!) {
  Character(id: $id) {
    id
    name { full alternative }
    description(asHtml: false)
    gender
    siteUrl
    image { large medium }
    media(page: 1, perPage: 1, sort: POPULARITY_DESC) {
      nodes {
        title { romaji english }
        format
      }
    }
  }
}
"""

_TAG_RE = re.compile(r"<[^>]+>")
_SPOILER_RE = re.compile(r"~!.*?!~", re.DOTALL)


def _clean_description(raw: str | None) -> str:
    if not raw:
        return ""
    cleaned = _SPOILER_RE.sub("", raw)
    cleaned = _TAG_RE.sub("", cleaned)
    cleaned = cleaned.replace("__", "").replace("**", "").strip()
    return cleaned[:1000]


def _parse_character_node(node: dict[str, Any]) -> ProviderCharacterDTO:
    ext_id = str(node.get("id", "")).strip()
    name_obj = node.get("name") or {}
    full_name = str(name_obj.get("full") or "").strip() or f"AniList #{ext_id}"
    alt_names = [str(a).strip() for a in (name_obj.get("alternative") or []) if str(a).strip()]

    media_nodes = ((node.get("media") or {}).get("nodes")) or []
    first_media = media_nodes[0] if media_nodes else {}
    title_obj = first_media.get("title") or {}
    universe = title_obj.get("english") or title_obj.get("romaji") or None
    work_type = first_media.get("format")

    image_obj = node.get("image") or {}
    image_url = image_obj.get("large") or image_obj.get("medium")

    traits: list[dict[str, Any]] = []
    if universe:
        traits.append(
            {
                "category": "universe",
                "value": str(universe),
                "status": "confirmed",
                "confidence": 0.9,
                "source": "anilist",
            }
        )
    gender = node.get("gender")
    if gender:
        traits.append(
            {
                "category": "gender",
                "value": str(gender).lower(),
                "status": "confirmed",
                "confidence": 0.85,
                "source": "anilist",
            }
        )

    return ProviderCharacterDTO(
        provider_code="anilist",
        external_id=ext_id,
        name=full_name,
        source_url=node.get("siteUrl"),
        description=_clean_description(node.get("description")),
        universe=str(universe) if universe else None,
        work_type=str(work_type) if work_type else None,
        alt_names=alt_names,
        traits=traits,
        primary_image_url=image_url,
        license_or_tos="https://anilist.gitbook.io/anilist-apiv2-docs/overview/rate-limiting",
    )


PostJsonFn = Callable[[str, dict[str, Any]], dict[str, Any]]


class AniListCharacterProvider(CharacterProvider):
    """Fournisseur AniList avec cache TTL et limitation de débit prudente."""

    def __init__(
        self,
        post_json: PostJsonFn | None = None,
        cache_ttl_seconds: float = 600.0,
        rate_limit_rpm: int = 80,
    ) -> None:
        self.metadata = ProviderMetadata(
            code="anilist",
            name="AniList GraphQL",
            base_url=ANILIST_GRAPHQL_URL,
            is_enabled=True,
            ml_allowed=False,
            image_allowed=False,
            rate_limit_rpm=rate_limit_rpm,
        )
        self._post_json = post_json or (lambda url, body: http_post_json(url, body))
        self._cache: TTLCache[dict[str, Any]] = TTLCache(ttl_seconds=cache_ttl_seconds)
        self._limiter = SlidingWindowRateLimiter(max_requests=rate_limit_rpm, window_seconds=60.0)

    async def _execute_query(self, query: str, variables: dict[str, Any]) -> dict[str, Any]:
        cache_key = f"{hash(query)}:{sorted(variables.items())}"
        cached = self._cache.get(cache_key)
        if cached is not None:
            return cached
        if not self._limiter.allow():
            raise RuntimeError("Quota AniList local atteint (patientez avant de réessayer).")
        payload = {"query": query, "variables": variables}
        data = await asyncio.to_thread(self._post_json, ANILIST_GRAPHQL_URL, payload)
        if data.get("errors"):
            raise RuntimeError(f"Erreur GraphQL AniList : {data['errors']}")
        self._cache.set(cache_key, data)
        return data

    async def search(self, query: str) -> list[ProviderCharacterDTO]:
        needle = query.strip()
        if not needle:
            return await self.get_characters(page=1)
        data = await self._execute_query(
            _SEARCH_QUERY, {"search": needle, "page": 1, "perPage": 20}
        )
        nodes = (((data.get("data") or {}).get("Page") or {}).get("characters")) or []
        return [_parse_character_node(n) for n in nodes if n.get("id") is not None]

    async def get_character(self, external_id: str) -> ProviderCharacterDTO | None:
        try:
            char_id = int(external_id)
        except ValueError:
            return None
        data = await self._execute_query(_CHARACTER_BY_ID_QUERY, {"id": char_id})
        node = (data.get("data") or {}).get("Character")
        return _parse_character_node(node) if node else None

    async def get_characters(self, page: int = 1) -> list[ProviderCharacterDTO]:
        safe_page = max(1, page)
        data = await self._execute_query(
            _SEARCH_QUERY, {"search": None, "page": safe_page, "perPage": 20}
        )
        nodes = (((data.get("data") or {}).get("Page") or {}).get("characters")) or []
        return [_parse_character_node(n) for n in nodes if n.get("id") is not None]

    async def health_check(self) -> bool:
        try:
            res = await self.get_character("1")
            return res is not None
        except Exception:
            return False
