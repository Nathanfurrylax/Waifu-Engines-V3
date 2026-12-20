"""Couche fournisseurs de données pour Waifu Recommendation Engine."""

from providers.adapters.anilist_adapter import AniListCharacterProvider
from providers.adapters.jikan_adapter import JikanCharacterProvider
from providers.adapters.manual_adapter import ManualCharacterProvider
from providers.adapters.waifu_pics_adapter import WaifuPicsProvider
from providers.base import CharacterProvider, ProviderCharacterDTO, ProviderMetadata
from providers.registry import ProviderRegistry


def build_default_registry() -> ProviderRegistry:
    """Construit le registre par défaut avec les 3 APIs gratuites SFW et la saisie manuelle."""
    registry = ProviderRegistry()
    registry.register(ManualCharacterProvider())
    registry.register(AniListCharacterProvider())
    registry.register(JikanCharacterProvider())
    registry.register(WaifuPicsProvider())
    return registry


__all__ = [
    "AniListCharacterProvider",
    "CharacterProvider",
    "JikanCharacterProvider",
    "ManualCharacterProvider",
    "ProviderCharacterDTO",
    "ProviderMetadata",
    "ProviderRegistry",
    "WaifuPicsProvider",
    "build_default_registry",
]
