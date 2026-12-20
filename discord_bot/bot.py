"""Client HTTP asynchrone léger pour le bot Discord (zéro duplication de logique moteur)."""

from __future__ import annotations

from dataclasses import dataclass
from typing import Any, Callable, Dict, Optional


@dataclass(frozen=True)
class BotApiConfig:
    base_url: str
    service_token: str = ""

    def normalized_base(self) -> str:
        base = self.base_url.strip().rstrip("/")
        if not base.endswith("/api/v1"):
            base = f"{base}/api/v1"
        return base


class DiscordApiClient:
    """Façade des 8 commandes slash (§16) + /link, appelant exclusivement /api/v1/."""

    def __init__(
        self,
        config: BotApiConfig,
        transport: Optional[Callable[[str, str, Dict[str, str], Optional[Dict[str, Any]]], Dict[str, Any]]] = None,
    ) -> None:
        self.config = config
        self._transport = transport

    def _headers(self, user_jwt: Optional[str] = None) -> Dict[str, str]:
        headers = {"Content-Type": "application/json"}
        if user_jwt:
            headers["Authorization"] = f"Bearer {user_jwt.strip()}"
        elif self.config.service_token:
            headers["X-Bot-Service-Token"] = self.config.service_token
        return headers

    def _request(
        self,
        method: str,
        path: str,
        user_jwt: Optional[str] = None,
        payload: Optional[Dict[str, Any]] = None,
    ) -> Dict[str, Any]:
        url = f"{self.config.normalized_base()}/{path.lstrip('/')}"
        headers = self._headers(user_jwt)
        if self._transport is None:
            raise RuntimeError(
                "Aucun transport HTTP configuré. Branchez httpx.AsyncClient lors du lancement du bot."
            )
        return self._transport(method, url, headers, payload)

    def recommendations(self, user_jwt: str) -> Dict[str, Any]:
        return self._request("GET", "/recommendations", user_jwt=user_jwt)

    def discover(self, user_jwt: str) -> Dict[str, Any]:
        return self._request("POST", "/recommendations/refresh", user_jwt=user_jwt)

    def favorites(self, user_jwt: str) -> Dict[str, Any]:
        return self._request("GET", "/favorites", user_jwt=user_jwt)

    def favorite(self, user_jwt: str, character_id: str) -> Dict[str, Any]:
        return self._request("POST", f"/favorites/{character_id}", user_jwt=user_jwt)

    def rate(self, user_jwt: str, character_id: str, score: int) -> Dict[str, Any]:
        if not 1 <= score <= 10:
            raise ValueError("La note doit être comprise entre 1 et 10.")
        return self._request("POST", f"/ratings/{character_id}", user_jwt=user_jwt, payload={"score": score})

    def feedback(self, user_jwt: str, character_id: str, value: str) -> Dict[str, Any]:
        if value not in ("like", "neutral", "dislike", "not_interested"):
            raise ValueError("Type de feedback invalide.")
        return self._request("POST", f"/feedback/{character_id}", user_jwt=user_jwt, payload={"value": value})

    def character(self, query: str) -> Dict[str, Any]:
        return self._request("GET", f"/characters?query={query}")

    def profile(self, user_jwt: str) -> Dict[str, Any]:
        return self._request("GET", "/preferences/profile", user_jwt=user_jwt)

    def link_account(self, code: str, discord_user_id: str) -> Dict[str, Any]:
        return self._request(
            "POST",
            "/auth/discord/verify-link",
            payload={"code": code, "discord_user_id": discord_user_id},
        )
