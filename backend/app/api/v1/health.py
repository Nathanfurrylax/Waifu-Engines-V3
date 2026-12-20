"""Routes de santé et d'état de préparation."""

from __future__ import annotations

from fastapi import APIRouter

from backend.app.core.config import get_settings
from backend.app.schemas.api import HealthResponse

router = APIRouter(tags=["health"])


@router.get("/health", response_model=HealthResponse)
async def health() -> HealthResponse:
    settings = get_settings()
    return HealthResponse(
        status="ok",
        version=settings.app_version,
        environment=settings.app_env,
        database_configured=settings.is_database_configured(),
        auth_configured=settings.is_auth_configured(),
        embedding_version=settings.embedding_model_version,
    )


@router.get("/ready")
async def ready() -> dict:
    settings = get_settings()
    is_ready = settings.is_database_configured() and settings.is_auth_configured()
    return {
        "ready": is_ready,
        "database_configured": settings.is_database_configured(),
        "auth_configured": settings.is_auth_configured(),
    }
