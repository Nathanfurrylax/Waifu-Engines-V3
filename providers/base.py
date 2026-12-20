"""Interface commune pour les fournisseurs de données personnages (cahier des charges §12.1)."""

from __future__ import annotations

from abc import ABC, abstractmethod
from dataclasses import dataclass, field
from typing import Any


@dataclass(frozen=True)
class ProviderMetadata:
    code: str
    name: str
    base_url: str | None = None
    is_enabled: bool = False
    ml_allowed: bool = False
    image_allowed: bool = False
    rate_limit_rpm: int = 30


@dataclass
class ProviderCharacterDTO:
    provider_code: str
    external_id: str
    name: str
    source_url: str | None = None
    description: str = ""
    universe: str | None = None
    work_type: str | None = None
    alt_names: list[str] = field(default_factory=list)
    traits: list[dict[str, Any]] = field(default_factory=list)
    primary_image_url: str | None = None
    license_or_tos: str | None = None


class CharacterProvider(ABC):
    metadata: ProviderMetadata

    @abstractmethod
    async def search(self, query: str) -> list[ProviderCharacterDTO]:
        raise NotImplementedError

    @abstractmethod
    async def get_character(self, external_id: str) -> ProviderCharacterDTO | None:
        raise NotImplementedError

    @abstractmethod
    async def get_characters(self, page: int = 1) -> list[ProviderCharacterDTO]:
        raise NotImplementedError

    @abstractmethod
    async def health_check(self) -> bool:
        raise NotImplementedError
