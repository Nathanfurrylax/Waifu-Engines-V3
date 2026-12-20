"""Services métier orchestrant catalogue, comparaison, interactions, recommandations et liaison Discord."""

from __future__ import annotations

import hashlib
import secrets
import time

from backend.app.repositories.interfaces import RepositoryProtocol, StoredReport, StoredSession
from recommendation_engine.engine import RecommendationEngine
from recommendation_engine.feature_extraction import extract_features
from recommendation_engine.preference_learning import build_user_profile
from recommendation_engine.similarity import compare_features
from recommendation_engine.types import (
    CharacterRecord,
    FeedbackType,
    RecommendationBatch,
    RecommendationItem,
    TraitStatus,
    UserProfile,
)


class CatalogService:
    def __init__(self, repo: RepositoryProtocol) -> None:
        self.repo = repo

    def list_characters(
        self, query: str = "", page: int = 1, page_size: int = 20
    ) -> list[CharacterRecord]:
        return self.repo.list_characters(query=query, page=page, page_size=page_size)

    def get_character(self, character_id: str) -> CharacterRecord | None:
        return self.repo.get_character(character_id)

    def compare_characters(self, character_id_a: str, character_id_b: str) -> dict | None:
        char_a = self.repo.get_character(character_id_a)
        char_b = self.repo.get_character(character_id_b)
        if not char_a or not char_b:
            return None
        feat_a = extract_features(char_a)
        feat_b = extract_features(char_b)
        sim = compare_features(feat_a, feat_b)

        unknown_traits = sorted(set(feat_a.unknown_keys) | set(feat_b.unknown_keys))
        contradictory_traits = sorted(
            set(feat_a.contradictory_keys) | set(feat_b.contradictory_keys)
        )

        trait_rows = []
        cats = {t.category for t in char_a.traits} | {t.category for t in char_b.traits}
        for cat in sorted(cats):
            vals_a = [
                t.value
                for t in char_a.traits
                if t.category == cat and t.status not in (TraitStatus.UNKNOWN, TraitStatus.ABSENT)
            ]
            vals_b = [
                t.value
                for t in char_b.traits
                if t.category == cat and t.status not in (TraitStatus.UNKNOWN, TraitStatus.ABSENT)
            ]
            if not vals_a or not vals_b:
                relation = "unknown_not_penalized"
            elif set(v.lower() for v in vals_a) & set(v.lower() for v in vals_b):
                relation = "match"
            else:
                relation = "different"
            trait_rows.append({"category": cat, "a": vals_a, "b": vals_b, "relation": relation})

        return {
            "character_a": char_a.character_id,
            "character_b": char_b.character_id,
            "similarity": round(sim.score * 100.0, 1),
            "coverage": round(sim.coverage * 100.0, 1),
            "group_scores": sim.group_scores,
            "ignored_groups": sim.ignored_groups,
            "unknown_traits": unknown_traits,
            "contradictory_traits": contradictory_traits,
            "details": trait_rows,
            "is_estimated": True,
        }


class InteractionService:
    def __init__(self, repo: RepositoryProtocol) -> None:
        self.repo = repo

    def add_favorite(self, user_id: str, character_id: str) -> None:
        self.repo.add_favorite(user_id, character_id)

    def remove_favorite(self, user_id: str, character_id: str) -> None:
        self.repo.remove_favorite(user_id, character_id)

    def list_favorites(self, user_id: str) -> list[CharacterRecord]:
        return self.repo.list_favorites(user_id)

    def rate(self, user_id: str, character_id: str, score: int) -> str:
        if not 1 <= score <= 10:
            raise ValueError("La note doit être comprise entre 1 et 10.")
        return self.repo.set_rating(user_id, character_id, score)

    def delete_rating(self, user_id: str, character_id: str) -> None:
        self.repo.delete_rating(user_id, character_id)

    def send_feedback(self, user_id: str, character_id: str, value: FeedbackType) -> None:
        self.repo.set_feedback(user_id, character_id, value)

    def delete_feedback(self, user_id: str, character_id: str) -> None:
        self.repo.delete_feedback(user_id, character_id)

    def report_character(
        self, user_id: str, character_id: str, category: str, description: str
    ) -> StoredReport:
        return self.repo.create_report(user_id, character_id, category, description)


class RecommendationService:
    def __init__(
        self, repo: RepositoryProtocol, engine: RecommendationEngine | None = None
    ) -> None:
        self.repo = repo
        self.engine = engine or RecommendationEngine()

    def get_or_refresh(
        self, user_id: str, limit: int = 20, force_refresh: bool = False
    ) -> RecommendationBatch:
        if not force_refresh:
            existing = self.repo.get_latest_batch(user_id)
            if existing is not None:
                return existing
        catalog = self.repo.get_all_active_characters()
        state = self.repo.get_interaction_state(user_id)
        batch = self.engine.recommend(catalog=catalog, state=state, limit=limit)
        self.repo.save_recommendation_batch(user_id, batch)
        return batch

    def get_explanation(self, user_id: str, character_id: str) -> RecommendationItem | None:
        batch = self.repo.get_latest_batch(user_id)
        if batch is None:
            return None
        for item in batch.items:
            if item.character_id == character_id:
                return item
        return None

    def get_profile(self, user_id: str) -> UserProfile:
        catalog = self.repo.get_all_active_characters()
        feature_map = {c.character_id: extract_features(c) for c in catalog}
        state = self.repo.get_interaction_state(user_id)
        return build_user_profile(state, feature_map)

    def update_weights(self, user_id: str, weights: dict[str, float]) -> None:
        if any(v < 0.0 for v in weights.values()):
            raise ValueError("Les poids ne peuvent pas être négatifs.")
        self.repo.set_custom_weights(user_id, weights)

    def get_history(self, user_id: str) -> list[StoredSession]:
        return self.repo.list_sessions(user_id)


class DiscordLinkService:
    """Appairage sécurisé par code court à usage unique stocké sous forme hachée (ADR-004)."""

    def __init__(self, repo: RepositoryProtocol, ttl_seconds: float = 300.0) -> None:
        self.repo = repo
        self.ttl_seconds = ttl_seconds

    @staticmethod
    def _hash_code(raw_code: str) -> str:
        return hashlib.sha256(raw_code.strip().encode("utf-8")).hexdigest()

    def generate_link_code(self, user_id: str, now_ts: float | None = None) -> tuple[str, float]:
        code = secrets.token_urlsafe(9)
        expires_at = (now_ts if now_ts is not None else time.time()) + self.ttl_seconds
        self.repo.store_discord_link_code(self._hash_code(code), user_id, expires_at)
        return code, expires_at

    def verify_link_code(
        self,
        raw_code: str,
        discord_user_id: str,
        now_ts: float | None = None,
    ) -> str | None:
        ts = now_ts if now_ts is not None else time.time()
        return self.repo.consume_discord_link_code(self._hash_code(raw_code), discord_user_id, ts)

    def resolve_user(self, discord_user_id: str) -> str | None:
        return self.repo.get_user_id_by_discord(discord_user_id)
