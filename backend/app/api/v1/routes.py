"""Routes v1 principales : catalogue, interactions, recommandations, préférences, admin."""

from __future__ import annotations

from fastapi import APIRouter, Depends

from backend.app.core.exceptions import BackendNotConfiguredError
from backend.app.core.security import AuthenticatedUser, get_current_user, require_role
from backend.app.schemas.api import (
    FeedbackPayload,
    RatingPayload,
    ReportPayload,
    SettingsPayload,
    WeightPreferencesPayload,
)

auth_router = APIRouter(prefix="/auth", tags=["auth"])
characters_router = APIRouter(prefix="/characters", tags=["characters"])
favorites_router = APIRouter(prefix="/favorites", tags=["favorites"])
ratings_router = APIRouter(prefix="/ratings", tags=["ratings"])
feedback_router = APIRouter(prefix="/feedback", tags=["feedback"])
recommendations_router = APIRouter(prefix="/recommendations", tags=["recommendations"])
preferences_router = APIRouter(prefix="/preferences", tags=["preferences"])
settings_router = APIRouter(prefix="/settings", tags=["settings"])
reports_router = APIRouter(prefix="/reports", tags=["reports"])
admin_router = APIRouter(prefix="/admin", tags=["admin"])


@auth_router.get("/me")
async def get_me(user: AuthenticatedUser = Depends(get_current_user)) -> dict:
    return {"user_id": user.user_id, "email": user.email, "role": user.role}


@auth_router.delete("/me")
async def delete_me(user: AuthenticatedUser = Depends(get_current_user)) -> dict:
    raise BackendNotConfiguredError("supabase_account_deletion")


@characters_router.get("")
async def list_characters(query: str = "", page: int = 1, page_size: int = 20) -> dict:
    raise BackendNotConfiguredError("supabase_catalog")


@characters_router.get("/{character_id}")
async def get_character(character_id: str) -> dict:
    raise BackendNotConfiguredError("supabase_catalog")


@characters_router.post("/compare")
async def compare_characters(character_ids: list[str]) -> dict:
    raise BackendNotConfiguredError("supabase_catalog")


@favorites_router.get("")
async def list_favorites(user: AuthenticatedUser = Depends(get_current_user)) -> dict:
    raise BackendNotConfiguredError("supabase_favorites")


@favorites_router.post("/{character_id}")
async def add_favorite(
    character_id: str, user: AuthenticatedUser = Depends(get_current_user)
) -> dict:
    raise BackendNotConfiguredError("supabase_favorites")


@favorites_router.delete("/{character_id}")
async def remove_favorite(
    character_id: str, user: AuthenticatedUser = Depends(get_current_user)
) -> dict:
    raise BackendNotConfiguredError("supabase_favorites")


@ratings_router.post("/{character_id}")
async def create_rating(
    character_id: str,
    payload: RatingPayload,
    user: AuthenticatedUser = Depends(get_current_user),
) -> dict:
    raise BackendNotConfiguredError("supabase_ratings")


@ratings_router.put("/{character_id}")
async def update_rating(
    character_id: str,
    payload: RatingPayload,
    user: AuthenticatedUser = Depends(get_current_user),
) -> dict:
    raise BackendNotConfiguredError("supabase_ratings")


@ratings_router.delete("/{character_id}")
async def delete_rating(
    character_id: str, user: AuthenticatedUser = Depends(get_current_user)
) -> dict:
    raise BackendNotConfiguredError("supabase_ratings")


@feedback_router.post("/{character_id}")
async def send_feedback(
    character_id: str,
    payload: FeedbackPayload,
    user: AuthenticatedUser = Depends(get_current_user),
) -> dict:
    raise BackendNotConfiguredError("supabase_feedback")


@feedback_router.delete("/{character_id}")
async def delete_feedback(
    character_id: str, user: AuthenticatedUser = Depends(get_current_user)
) -> dict:
    raise BackendNotConfiguredError("supabase_feedback")


@recommendations_router.get("")
async def get_recommendations(user: AuthenticatedUser = Depends(get_current_user)) -> dict:
    raise BackendNotConfiguredError("supabase_recommendations")


@recommendations_router.post("/refresh")
async def refresh_recommendations(user: AuthenticatedUser = Depends(get_current_user)) -> dict:
    raise BackendNotConfiguredError("supabase_recommendations")


@recommendations_router.get("/history")
async def recommendations_history(user: AuthenticatedUser = Depends(get_current_user)) -> dict:
    raise BackendNotConfiguredError("supabase_recommendations")


@recommendations_router.get("/{character_id}/explanation")
async def recommendation_explanation(
    character_id: str,
    user: AuthenticatedUser = Depends(get_current_user),
) -> dict:
    raise BackendNotConfiguredError("supabase_recommendations")


@preferences_router.get("/profile")
async def get_profile(user: AuthenticatedUser = Depends(get_current_user)) -> dict:
    raise BackendNotConfiguredError("supabase_preferences")


@preferences_router.put("/weights")
async def update_weights(
    payload: WeightPreferencesPayload,
    user: AuthenticatedUser = Depends(get_current_user),
) -> dict:
    raise BackendNotConfiguredError("supabase_preferences")


@settings_router.get("")
async def get_settings_route(user: AuthenticatedUser = Depends(get_current_user)) -> dict:
    raise BackendNotConfiguredError("supabase_settings")


@settings_router.put("")
async def update_settings_route(
    payload: SettingsPayload,
    user: AuthenticatedUser = Depends(get_current_user),
) -> dict:
    raise BackendNotConfiguredError("supabase_settings")


@reports_router.post("")
async def create_report(
    payload: ReportPayload,
    user: AuthenticatedUser = Depends(get_current_user),
) -> dict:
    raise BackendNotConfiguredError("supabase_reports")


@admin_router.get("/providers")
async def admin_providers(user: AuthenticatedUser = Depends(get_current_user)) -> dict:
    require_role(user, "admin")
    raise BackendNotConfiguredError("supabase_admin")


@admin_router.get("/metrics")
async def admin_metrics(user: AuthenticatedUser = Depends(get_current_user)) -> dict:
    require_role(user, "admin")
    raise BackendNotConfiguredError("supabase_admin")
