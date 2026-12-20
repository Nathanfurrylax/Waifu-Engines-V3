"""Exceptions métier normalisées sans fuite d'informations internes."""

from __future__ import annotations


class AppError(Exception):
    def __init__(self, message: str, status_code: int = 400, code: str = "app_error") -> None:
        super().__init__(message)
        self.message = message
        self.status_code = status_code
        self.code = code


class AuthenticationError(AppError):
    def __init__(self, message: str = "Authentification requise.") -> None:
        super().__init__(message, status_code=401, code="unauthorized")


class AuthorizationError(AppError):
    def __init__(self, message: str = "Accès refusé.") -> None:
        super().__init__(message, status_code=403, code="forbidden")


class BackendNotConfiguredError(AppError):
    def __init__(self, resource: str) -> None:
        super().__init__(
            f"Le service '{resource}' n'est pas configuré dans cet environnement.",
            status_code=503,
            code="service_not_configured",
        )
