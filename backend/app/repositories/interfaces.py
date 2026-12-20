"""Contrats de persistance découplés de l'implémentation SQL/Supabase."""

from __future__ import annotations

from dataclasses import dataclass, field
from datetime import UTC, datetime
from typing import Protocol

from recommendation_engine.types import (
    CharacterRecord,
    FeedbackType,
    RecommendationBatch,
    UserInteractionState,
)


@dataclass
class StoredSession:
    session_id: str
    user_id: str
    model_version: str
    embedding_version: str
    threshold_applied: float
    mmr_lambda: float
    allocation: dict[str, int]
    created_at: str = field(default_factory=lambda: datetime.now(UTC).isoformat())


@dataclass
class StoredEvent:
    user_id: str
    event_type: str
    character_id: str | None = None
    idempotency_key: str | None = None
    payload: dict = field(default_factory=dict)
    created_at: str = field(default_factory=lambda: datetime.now(UTC).isoformat())


@dataclass
class StoredReport:
    report_id: str
    reporter_id: str
    character_id: str
    category: str
    description: str
    status: str = "open"
    created_at: str = field(default_factory=lambda: datetime.now(UTC).isoformat())


class RepositoryProtocol(Protocol):
    def list_characters(
        self, query: str = "", page: int = 1, page_size: int = 20
    ) -> list[CharacterRecord]: ...
    def get_character(self, character_id: str) -> CharacterRecord | None: ...
    def get_all_active_characters(self) -> list[CharacterRecord]: ...
    def save_character(self, character: CharacterRecord) -> None: ...

    def get_interaction_state(self, user_id: str) -> UserInteractionState: ...
    def list_favorites(self, user_id: str) -> list[CharacterRecord]: ...
    def add_favorite(self, user_id: str, character_id: str) -> None: ...
    def remove_favorite(self, user_id: str, character_id: str) -> None: ...

    def set_rating(self, user_id: str, character_id: str, score: int) -> str: ...
    def list_ratings(self, user_id: str) -> dict[str, int]: ...
    def delete_rating(self, user_id: str, character_id: str) -> None: ...

    def set_feedback(self, user_id: str, character_id: str, value: FeedbackType) -> None: ...
    def list_feedback(self, user_id: str) -> dict[str, FeedbackType]: ...
    def delete_feedback(self, user_id: str, character_id: str) -> None: ...

    def set_custom_weights(self, user_id: str, weights: dict[str, float]) -> None: ...
    def get_custom_weights(self, user_id: str) -> dict[str, float] | None: ...

    def save_recommendation_batch(
        self, user_id: str, batch: RecommendationBatch
    ) -> StoredSession: ...
    def get_latest_batch(self, user_id: str) -> RecommendationBatch | None: ...
    def list_sessions(self, user_id: str) -> list[StoredSession]: ...

    def append_event(self, event: StoredEvent) -> bool: ...
    def list_events(self, user_id: str) -> list[StoredEvent]: ...

    def save_settings(self, user_id: str, settings: dict) -> None: ...
    def get_settings(self, user_id: str) -> dict: ...

    def create_report(
        self, reporter_id: str, character_id: str, category: str, description: str
    ) -> StoredReport: ...
    def list_reports(self) -> list[StoredReport]: ...

    def store_discord_link_code(
        self, code_hash: str, user_id: str, expires_at_ts: float
    ) -> None: ...
    def consume_discord_link_code(
        self, code_hash: str, discord_user_id: str, now_ts: float
    ) -> str | None: ...
    def get_user_id_by_discord(self, discord_user_id: str) -> str | None: ...

    def delete_user_data(self, user_id: str) -> None: ...
