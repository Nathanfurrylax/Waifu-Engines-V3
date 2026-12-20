"""Utilitaires HTTP JSON sans dépendance externe pour les adaptateurs providers."""

from __future__ import annotations

import json
from typing import Any
from urllib.error import HTTPError, URLError
from urllib.parse import urlsplit
from urllib.request import Request, urlopen

DEFAULT_USER_AGENT = (
    "WaifuRecommendationEngine/0.2 (+https://github.com/waifu-recommendation-engine)"
)


def _validate_https_url(url: str) -> None:
    parsed = urlsplit(url)
    if parsed.scheme != "https" or not parsed.hostname or parsed.username or parsed.password:
        raise ValueError("Une URL HTTPS sans identifiants est requise.")


def http_get_json(url: str, timeout: float = 10.0) -> dict[str, Any]:
    _validate_https_url(url)
    req = Request(  # noqa: S310
        url,
        headers={
            "Accept": "application/json",
            "User-Agent": DEFAULT_USER_AGENT,
        },
        method="GET",
    )
    try:
        with urlopen(req, timeout=timeout) as resp:  # noqa: S310  # nosec B310
            raw = resp.read().decode("utf-8")
            data = json.loads(raw)
            if not isinstance(data, dict):
                raise RuntimeError("La réponse HTTP JSON doit être un objet.")
            return data
    except (HTTPError, URLError, TimeoutError, json.JSONDecodeError) as exc:
        raise RuntimeError(f"Erreur HTTP GET vers {url} : {exc}") from exc


def http_post_json(
    url: str,
    payload: dict[str, Any],
    timeout: float = 10.0,
    extra_headers: dict[str, str] | None = None,
) -> dict[str, Any]:
    _validate_https_url(url)
    body = json.dumps(payload).encode("utf-8")
    headers = {
        "Content-Type": "application/json",
        "Accept": "application/json",
        "User-Agent": DEFAULT_USER_AGENT,
    }
    if extra_headers:
        headers.update(extra_headers)
    req = Request(url, data=body, headers=headers, method="POST")  # noqa: S310
    try:
        with urlopen(req, timeout=timeout) as resp:  # noqa: S310  # nosec B310
            raw = resp.read().decode("utf-8")
            data = json.loads(raw)
            if not isinstance(data, dict):
                raise RuntimeError("La réponse HTTP JSON doit être un objet.")
            return data
    except (HTTPError, URLError, TimeoutError, json.JSONDecodeError) as exc:
        raise RuntimeError(f"Erreur HTTP POST vers {url} : {exc}") from exc
