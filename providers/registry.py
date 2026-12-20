"""Registre des fournisseurs avec désactivation sûre d'un provider défaillant."""

from __future__ import annotations

from providers.base import CharacterProvider


class ProviderRegistry:
    def __init__(self) -> None:
        self._providers: dict[str, CharacterProvider] = {}
        self._disabled: set[str] = set()

    def register(self, provider: CharacterProvider) -> None:
        code = provider.metadata.code
        self._providers[code] = provider
        if not provider.metadata.is_enabled:
            self._disabled.add(code)

    def get(self, code: str) -> CharacterProvider | None:
        if code in self._disabled:
            return None
        return self._providers.get(code)

    def disable(self, code: str) -> None:
        self._disabled.add(code)

    def enable(self, code: str) -> None:
        if code in self._providers:
            self._disabled.discard(code)

    def list_enabled(self) -> list[CharacterProvider]:
        return [p for code, p in self._providers.items() if code not in self._disabled]
