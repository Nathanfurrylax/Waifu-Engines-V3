"""Interface commune pour les fournisseurs de données personnages (cahier des charges §12.1)."""

from __future__ import annotations

from abc import ABC, abstractmethod
from dataclasses import dataclass, field
from typing import Any, Dict, List, Optional


@dataclass(frozen=True)
class ProviderMetadata:
    code: str
    name: str
    base_url: Optional[str] = None
    is_enabled: bool = False
    ml_allowed: bool = False
    image_allowed: bool = False
    rate_limit_rpm: int = 30


@dataclass
class ProviderCharacterDTO:
    provider_code: str
    external_id: str
    name: str
    source_url: Optional[str] = None
    description: str = ""
    universe: Optional[str] = None
    work_type: Optional[str] = None
    alt_names: List[str] = field(default_factory=list)
    traits: List[Dict[str, Any]] = field(default_factory=list)
    primary_image_url: Optional[str] = None
    license_or_tos: Optional[str] = None


class CharacterProvider(ABC):
    metadata: ProviderMetadata

    @abstractmethod
    async def search(self, query: str) -> List[ProviderCharacterDTO]:
        raise NotImplementedError

    @abstractmethod
    async def get_character(self, external_id: str) -> Optional[ProviderCharacterDTO]:
        raise NotImplementedError

    @abstractmethod
    async def get_characters(self, page: int = 1) -> List[ProviderCharacterDTO]:
        raise NotImplementedError

    @abstractmethod
    async def health_check(self) -> bool:
        raise NotImplementedError
