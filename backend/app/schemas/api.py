"""Schémas Pydantic v2 partagés pour l'API /api/v1/."""

from __future__ import annotations

from typing import List, Optional

from pydantic import BaseModel, Field


class HealthResponse(BaseModel):
    status: str
    version: str
    environment: str
    database_configured: bool
    auth_configured: bool
    embedding_version: str


class RatingPayload(BaseModel):
    score: int = Field(ge=1, le=10)


class FeedbackPayload(BaseModel):
    value: str = Field(pattern="^(like|neutral|dislike|not_interested)$")


class WeightPreferencesPayload(BaseModel):
    personality: float = Field(default=0.25, ge=0.0)
    appearance_style: float = Field(default=0.20, ge=0.0)
    archetype: float = Field(default=0.20, ge=0.0)
    behavior: float = Field(default=0.15, ge=0.0)
    universe_atmosphere: float = Field(default=0.10, ge=0.0)
    narrative_role: float = Field(default=0.10, ge=0.0)


class RecommendationReasonDTO(BaseModel):
    trait: str
    similarity: float = Field(ge=0.0, le=1.0)
    detail: str


class RecommendationItemDTO(BaseModel):
    character_id: str
    slug: str
    compatibility: float = Field(ge=0.0, le=100.0)
    confidence: float = Field(ge=0.0, le=100.0)
    is_estimated: bool = True
    category: str
    reasons: List[RecommendationReasonDTO]
    unknown_traits_ignored: List[str] = Field(default_factory=list)
    model_version: str
    embedding_version: str
    cluster_index: Optional[int] = None


class ReportPayload(BaseModel):
    character_id: str
    category: str = Field(min_length=2, max_length=64)
    description: str = Field(min_length=10, max_length=2000)


class SettingsPayload(BaseModel):
    theme: str = Field(default="auto", pattern="^(light|dark|auto|colored|cyberpunk|neon)$")
    density: str = Field(default="comfortable", pattern="^(compact|comfortable|spacious)$")
    animations_enabled: bool = True
    content_rating_max: str = Field(default="teen", pattern="^(general|teen|mature)$")
