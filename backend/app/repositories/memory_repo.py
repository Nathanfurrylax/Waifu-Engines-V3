"""Référentiel en mémoire strictement destiné aux tests automatisés et vérifications locales."""

from __future__ import annotations

import uuid

from backend.app.repositories.interfaces import StoredEvent, StoredReport, StoredSession
from recommendation_engine.types import (
    CharacterRecord,
    FeedbackType,
    RecommendationBatch,
    UserInteractionState,
)


class InMemoryRepository:
    """Implémentation de test respectant l'isolation stricte par user_id."""

    def __init__(self) -> None:
        self._characters: dict[str, CharacterRecord] = {}
        self._favorites: dict[str, set[str]] = {}
        self._ratings: dict[str, dict[str, int]] = {}
        self._feedback: dict[str, dict[str, FeedbackType]] = {}
        self._weights: dict[str, dict[str, float]] = {}
        self._seen: dict[str, set[str]] = {}
        self._latest_batch: dict[str, RecommendationBatch] = {}
        self._sessions: dict[str, list[StoredSession]] = {}
        self._events: dict[str, list[StoredEvent]] = {}
        self._idempotency_keys: set[str] = set()
        self._settings: dict[str, dict] = {}
        self._reports: list[StoredReport] = []
        self._discord_codes: dict[str, tuple[str, float]] = {}
        self._discord_links: dict[str, str] = {}

    def save_character(self, character: CharacterRecord) -> None:
        self._characters[character.character_id] = character

    def get_character(self, character_id: str) -> CharacterRecord | None:
        return self._characters.get(character_id)

    def get_all_active_characters(self) -> list[CharacterRecord]:
        return list(self._characters.values())

    def list_characters(
        self, query: str = "", page: int = 1, page_size: int = 20
    ) -> list[CharacterRecord]:
        needle = query.strip().lower()
        matches = [
            c
            for c in self._characters.values()
            if not needle
            or needle in c.name.lower()
            or (c.universe and needle in c.universe.lower())
            or needle in c.description.lower()
        ]
        start = max(0, (page - 1) * page_size)
        return matches[start : start + page_size]

    def get_interaction_state(self, user_id: str) -> UserInteractionState:
        return UserInteractionState(
            user_id=user_id,
            favorites=set(self._favorites.get(user_id, set())),
            ratings=dict(self._ratings.get(user_id, {})),
            feedback=dict(self._feedback.get(user_id, {})),
            seen_in_session=set(self._seen.get(user_id, set())),
            custom_group_weights=dict(self._weights[user_id]) if user_id in self._weights else None,
        )

    def list_favorites(self, user_id: str) -> list[CharacterRecord]:
        fav_ids = self._favorites.get(user_id, set())
        return [self._characters[cid] for cid in sorted(fav_ids) if cid in self._characters]

    def add_favorite(self, user_id: str, character_id: str) -> None:
        self._favorites.setdefault(user_id, set()).add(character_id)
        self.append_event(
            StoredEvent(user_id=user_id, event_type="favorite_added", character_id=character_id)
        )

    def remove_favorite(self, user_id: str, character_id: str) -> None:
        self._favorites.setdefault(user_id, set()).discard(character_id)
        self.append_event(
            StoredEvent(user_id=user_id, event_type="favorite_removed", character_id=character_id)
        )

    def set_rating(self, user_id: str, character_id: str, score: int) -> str:
        user_ratings = self._ratings.setdefault(user_id, {})
        event_type = "rating_updated" if character_id in user_ratings else "rating_created"
        user_ratings[character_id] = max(1, min(10, int(score)))
        self.append_event(
            StoredEvent(
                user_id=user_id,
                event_type=event_type,
                character_id=character_id,
                payload={"score": user_ratings[character_id]},
            )
        )
        return event_type

    def list_ratings(self, user_id: str) -> dict[str, int]:
        return dict(self._ratings.get(user_id, {}))

    def delete_rating(self, user_id: str, character_id: str) -> None:
        if user_id in self._ratings:
            self._ratings[user_id].pop(character_id, None)

    def set_feedback(self, user_id: str, character_id: str, value: FeedbackType) -> None:
        self._feedback.setdefault(user_id, {})[character_id] = value
        self.append_event(
            StoredEvent(
                user_id=user_id,
                event_type="feedback_changed",
                character_id=character_id,
                payload={"value": value.value},
            )
        )

    def list_feedback(self, user_id: str) -> dict[str, FeedbackType]:
        return dict(self._feedback.get(user_id, {}))

    def delete_feedback(self, user_id: str, character_id: str) -> None:
        if user_id in self._feedback:
            self._feedback[user_id].pop(character_id, None)

    def set_custom_weights(self, user_id: str, weights: dict[str, float]) -> None:
        self._weights[user_id] = dict(weights)

    def get_custom_weights(self, user_id: str) -> dict[str, float] | None:
        return dict(self._weights[user_id]) if user_id in self._weights else None

    def save_recommendation_batch(self, user_id: str, batch: RecommendationBatch) -> StoredSession:
        self._latest_batch[user_id] = batch
        seen_set = self._seen.setdefault(user_id, set())
        for item in batch.items:
            seen_set.add(item.character_id)
        session = StoredSession(
            session_id=str(uuid.uuid4()),
            user_id=user_id,
            model_version=batch.model_version,
            embedding_version=batch.embedding_version,
            threshold_applied=batch.threshold_applied,
            mmr_lambda=batch.mmr_lambda,
            allocation=dict(batch.allocation),
        )
        self._sessions.setdefault(user_id, []).append(session)
        return session

    def get_latest_batch(self, user_id: str) -> RecommendationBatch | None:
        return self._latest_batch.get(user_id)

    def list_sessions(self, user_id: str) -> list[StoredSession]:
        return list(self._sessions.get(user_id, []))

    def append_event(self, event: StoredEvent) -> bool:
        if event.idempotency_key:
            if event.idempotency_key in self._idempotency_keys:
                return False
            self._idempotency_keys.add(event.idempotency_key)
        self._events.setdefault(event.user_id, []).append(event)
        return True

    def list_events(self, user_id: str) -> list[StoredEvent]:
        return list(self._events.get(user_id, []))

    def save_settings(self, user_id: str, settings: dict) -> None:
        self._settings[user_id] = dict(settings)

    def get_settings(self, user_id: str) -> dict:
        return dict(
            self._settings.get(
                user_id, {"theme": "auto", "density": "comfortable", "animations_enabled": True}
            )
        )

    def create_report(
        self, reporter_id: str, character_id: str, category: str, description: str
    ) -> StoredReport:
        report = StoredReport(
            report_id=str(uuid.uuid4()),
            reporter_id=reporter_id,
            character_id=character_id,
            category=category,
            description=description,
        )
        self._reports.append(report)
        return report

    def list_reports(self) -> list[StoredReport]:
        return list(self._reports)

    def store_discord_link_code(self, code_hash: str, user_id: str, expires_at_ts: float) -> None:
        self._discord_codes[code_hash] = (user_id, expires_at_ts)

    def consume_discord_link_code(
        self, code_hash: str, discord_user_id: str, now_ts: float
    ) -> str | None:
        entry = self._discord_codes.pop(code_hash, None)
        if entry is None:
            return None
        user_id, expires_at = entry
        if now_ts > expires_at:
            return None
        self._discord_links[discord_user_id] = user_id
        return user_id

    def get_user_id_by_discord(self, discord_user_id: str) -> str | None:
        return self._discord_links.get(discord_user_id)

    def delete_user_data(self, user_id: str) -> None:
        self._favorites.pop(user_id, None)
        self._ratings.pop(user_id, None)
        self._feedback.pop(user_id, None)
        self._weights.pop(user_id, None)
        self._seen.pop(user_id, None)
        self._latest_batch.pop(user_id, None)
        self._sessions.pop(user_id, None)
        self._events.pop(user_id, None)
        self._settings.pop(user_id, None)
        self._discord_links = {d: u for d, u in self._discord_links.items() if u != user_id}
