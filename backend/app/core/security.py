"""Vérification JWT Supabase côté serveur : ne jamais faire confiance à un user_id client."""

from __future__ import annotations

from dataclasses import dataclass
from typing import Optional

import jwt
from fastapi import Header

from backend.app.core.config import get_settings
from backend.app.core.exceptions import AuthenticationError, AuthorizationError


@dataclass(frozen=True)
class AuthenticatedUser:
    user_id: str
    email: Optional[str] = None
    role: str = "user"


def decode_supabase_jwt(token: str) -> AuthenticatedUser:
    settings = get_settings()
    if not settings.supabase_jwt_secret:
        raise AuthenticationError("Vérification JWT non configurée côté serveur.")
    try:
        payload = jwt.decode(
            token,
            settings.supabase_jwt_secret,
            algorithms=["HS256"],
            options={"verify_aud": False},
        )
    except jwt.PyJWTError as exc:
        raise AuthenticationError("Jeton d'authentification invalide ou expiré.") from exc

    user_id = payload.get("sub")
    if not user_id or not isinstance(user_id, str):
        raise AuthenticationError("Identifiant utilisateur absent du jeton.")

    app_metadata = payload.get("app_metadata") or {}
    role = app_metadata.get("role", "user") if isinstance(app_metadata, dict) else "user"
    return AuthenticatedUser(user_id=user_id, email=payload.get("email"), role=str(role))


async def get_current_user(
    authorization: Optional[str] = Header(default=None),
) -> AuthenticatedUser:
    if not authorization or not authorization.lower().startswith("bearer "):
        raise AuthenticationError("En-tête Authorization Bearer manquant.")
    token = authorization.split(" ", 1)[1].strip()
    return decode_supabase_jwt(token)


def require_role(user: AuthenticatedUser, *allowed_roles: str) -> None:
    if user.role not in allowed_roles:
        raise AuthorizationError("Permissions insuffisantes pour cette opération.")
