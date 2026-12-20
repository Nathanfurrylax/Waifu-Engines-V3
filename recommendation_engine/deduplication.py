"""Anti-doublons : exclusion des favoris, refus explicites et doublons de fiche/session."""

from __future__ import annotations

from collections.abc import Iterable

from recommendation_engine.types import CharacterRecord, FeedbackType, UserInteractionState


def filter_candidates(
    candidates: Iterable[CharacterRecord],
    state: UserInteractionState,
    allow_previously_seen: bool = False,
) -> list[CharacterRecord]:
    excluded: set[str] = set(state.favorites)
    for char_id, fb in state.feedback.items():
        if fb in (FeedbackType.DISLIKE, FeedbackType.NOT_INTERESTED):
            excluded.add(char_id)
    if not allow_previously_seen:
        excluded |= state.seen_in_session

    seen_canonical: set[str] = set()
    kept: list[CharacterRecord] = []
    for candidate in candidates:
        canonical = candidate.effective_id()
        if candidate.character_id in excluded or canonical in excluded:
            continue
        if canonical in seen_canonical:
            continue
        seen_canonical.add(canonical)
        kept.append(candidate)
    return kept
