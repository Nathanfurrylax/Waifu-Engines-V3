"""Adaptateur manuel initial : aucune dépendance à une API externe non vérifiée."""

from __future__ import annotations

from typing import Dict, List, Optional

from providers.base import CharacterProvider, ProviderCharacterDTO, ProviderMetadata


class ManualCharacterProvider(CharacterProvider):
    def __init__(self, initial_entries: Optional[List[ProviderCharacterDTO]] = None) -> None:
        self.metadata = ProviderMetadata(
            code="manual",
            name="Saisie manuelle contrôlée",
            is_enabled=True,
            ml_allowed=True,
            image_allowed=True,
            rate_limit_rpm=600,
        )
        self._entries: Dict[str, ProviderCharacterDTO] = {}
        for entry in initial_entries or []:
            self._entries[entry.external_id] = entry

    def add(self, dto: ProviderCharacterDTO) -> None:
        self._entries[dto.external_id] = dto

    async def search(self, query: str) -> List[ProviderCharacterDTO]:
        needle = query.strip().lower()
        if not needle:
            return list(self._entries.values())
        return [
            entry
            for entry in self._entries.values()
            if needle in entry.name.lower()
            or any(needle in alt.lower() for alt in entry.alt_names)
            or (entry.universe and needle in entry.universe.lower())
        ]

    async def get_character(self, external_id: str) -> Optional[ProviderCharacterDTO]:
        return self._entries.get(external_id)

    async def get_characters(self, page: int = 1) -> List[ProviderCharacterDTO]:
        page_size = 20
        start = max(0, (page - 1) * page_size)
        return list(self._entries.values())[start : start + page_size]

    async def health_check(self) -> bool:
        return True
