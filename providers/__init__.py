"""Couche fournisseurs de données pour Waifu Recommendation Engine."""

from providers.base import CharacterProvider, ProviderCharacterDTO, ProviderMetadata
from providers.registry import ProviderRegistry

__all__ = ["CharacterProvider", "ProviderCharacterDTO", "ProviderMetadata", "ProviderRegistry"]
