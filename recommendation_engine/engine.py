"""Orchestrateur principal du moteur de recommandation indépendant."""

from __future__ import annotations

from collections.abc import Sequence
from dataclasses import dataclass

from recommendation_engine.confidence import compute_confidence
from recommendation_engine.deduplication import filter_candidates
from recommendation_engine.diversification import mmr_select
from recommendation_engine.dynamic_threshold import compute_dynamic_threshold
from recommendation_engine.embeddings import (
    TfidfEmbeddingModel,
    build_character_document,
    sparse_cosine,
)
from recommendation_engine.explanations import build_reasons
from recommendation_engine.exploration import classify_candidate, compute_category_quotas
from recommendation_engine.feature_extraction import ExtractedFeatures, extract_features
from recommendation_engine.preference_learning import build_user_profile
from recommendation_engine.ranking import compute_compatibility
from recommendation_engine.similarity import compare_features, compare_vector_dicts
from recommendation_engine.types import (
    CharacterRecord,
    RecommendationBatch,
    RecommendationCategory,
    RecommendationItem,
    UserInteractionState,
)


@dataclass
class _ScoredCandidate:
    record: CharacterRecord
    features: ExtractedFeatures
    item: RecommendationItem


class RecommendationEngine:
    """Façade unique du moteur, réutilisable par FastAPI, scripts CLI et tests."""

    def __init__(
        self,
        model_version: str = "0.1.0",
        embedding_version: str = "tfidf-v1.0.0",
    ) -> None:
        self.model_version = model_version
        self.embedding_model = TfidfEmbeddingModel(version=embedding_version)

    def recommend(
        self,
        catalog: Sequence[CharacterRecord],
        state: UserInteractionState,
        limit: int = 20,
        mmr_lambda: float = 0.72,
    ) -> RecommendationBatch:
        if not catalog or limit <= 0:
            return RecommendationBatch(
                items=[],
                threshold_applied=0.0,
                mmr_lambda=mmr_lambda,
                allocation={c.value: 0 for c in RecommendationCategory},
                model_version=self.model_version,
                embedding_version=self.embedding_model.version,
            )

        feature_map: dict[str, ExtractedFeatures] = {
            c.character_id: extract_features(c) for c in catalog
        }
        profile = build_user_profile(state, feature_map)

        docs = {c.character_id: build_character_document(c) for c in catalog}
        self.embedding_model.fit(list(docs.values()))
        embeddings = {cid: self.embedding_model.embed(doc) for cid, doc in docs.items()}

        positive_ids = [
            cid
            for cid in (set(state.favorites) | {k for k, v in state.ratings.items() if v >= 7})
            if cid in embeddings
        ]
        known_archetypes = {
            c.primary_archetype()
            for c in catalog
            if c.character_id in positive_ids and c.primary_archetype()
        }
        known_universes = {
            c.universe.lower() for c in catalog if c.character_id in positive_ids and c.universe
        }

        candidates = filter_candidates(catalog, state)
        scored: list[_ScoredCandidate] = []

        for cand in candidates:
            feat = feature_map[cand.character_id]
            # Similarité structurelle (C) et correspondance profil/clusters (P)
            best_cluster_idx: int | None = None
            if profile.clusters:
                best_sim = -1.0
                best_group_scores: dict[str, float] = {}
                best_coverage = 0.0
                for cluster in profile.clusters:
                    res = compare_vector_dicts(
                        cluster.group_vectors, feat.group_vectors, profile.group_weights
                    )
                    if res.score > best_sim:
                        best_sim = res.score
                        best_cluster_idx = cluster.cluster_index
                        best_group_scores = res.group_scores
                        best_coverage = res.coverage
                content_sim = max(0.0, best_sim)
                group_scores = best_group_scores
                coverage = best_coverage
            elif profile.positive_vectors:
                res = compare_vector_dicts(
                    profile.positive_vectors, feat.group_vectors, profile.group_weights
                )
                content_sim = res.score
                group_scores = res.group_scores
                coverage = res.coverage
            else:
                # Cold start prudent : aucune prétention de personnalisation avancée
                content_sim = 0.5
                group_scores = {}
                coverage = feat.completeness

            # Pénalité douce liée aux traits explicitement rejetés
            neg_penalty = 0.0
            if profile.negative_vectors:
                neg_res = compare_vector_dicts(
                    profile.negative_vectors, feat.group_vectors, profile.group_weights
                )
                neg_penalty = neg_res.score * 0.45

            # Similarité sémantique (E)
            if positive_ids:
                emb_sim = max(
                    sparse_cosine(embeddings[cand.character_id], embeddings[pid])
                    for pid in positive_ids
                )
            else:
                emb_sim = 0.5

            preference_score = max(0.0, min(1.0, content_sim - neg_penalty))

            # Potentiel de découverte (D) : valorise les nouveaux archétypes / univers
            arch = cand.primary_archetype()
            univ = cand.universe.lower() if cand.universe else None
            novelty_arch = 1.0 if (arch and arch not in known_archetypes) else 0.35
            novelty_univ = 1.0 if (univ and univ not in known_universes) else 0.40
            discovery_score = 0.55 * novelty_arch + 0.45 * novelty_univ

            compatibility, breakdown = compute_compatibility(
                content_sim=content_sim,
                embedding_sim=emb_sim,
                preference_score=preference_score,
                discovery_score=discovery_score,
            )
            confidence = compute_confidence(feat, coverage, profile)
            category = classify_candidate(content_sim, discovery_score)
            reasons = build_reasons(group_scores, category, best_cluster_idx)

            item = RecommendationItem(
                character_id=cand.character_id,
                slug=cand.slug or cand.character_id,
                compatibility=compatibility,
                confidence=confidence,
                category=category,
                score_breakdown=breakdown,
                reasons=reasons,
                unknown_traits_ignored=feat.unknown_keys,
                model_version=self.model_version,
                embedding_version=self.embedding_model.version,
                is_estimated=True,
                cluster_index=best_cluster_idx,
            )
            scored.append(_ScoredCandidate(record=cand, features=feat, item=item))

        threshold = compute_dynamic_threshold(
            [s.item.compatibility for s in scored],
            interaction_count=profile.interaction_count,
            min_results=min(limit, len(scored)),
        )
        eligible = [s for s in scored if s.item.compatibility >= threshold]

        quotas = compute_category_quotas(limit)
        buckets: dict[RecommendationCategory, list[_ScoredCandidate]] = {
            cat: [] for cat in RecommendationCategory
        }
        for s in eligible:
            buckets[s.item.category].append(s)

        selected: list[_ScoredCandidate] = []
        used_ids: set[str] = set()

        def _div_sim(a: _ScoredCandidate, b: _ScoredCandidate) -> float:
            return compare_features(a.features, b.features, profile.group_weights).score

        for cat in (
            RecommendationCategory.DIRECT_SIMILARITY,
            RecommendationCategory.NEIGHBOR_DISCOVERY,
            RecommendationCategory.FREE_EXPLORATION,
        ):
            pool = [s for s in buckets[cat] if s.record.character_id not in used_ids]
            picked = mmr_select(
                pool,
                relevance_fn=lambda x: x.item.compatibility / 100.0,
                similarity_fn=_div_sim,
                limit=quotas[cat],
                lambda_param=mmr_lambda,
            )
            selected.extend(picked)
            used_ids.update(p.record.character_id for p in picked)

        # Complément si une catégorie manque de candidats
        if len(selected) < limit:
            leftover = [s for s in eligible if s.record.character_id not in used_ids]
            picked = mmr_select(
                leftover,
                relevance_fn=lambda x: x.item.compatibility / 100.0,
                similarity_fn=_div_sim,
                limit=limit - len(selected),
                lambda_param=mmr_lambda,
            )
            selected.extend(picked)

        allocation = {cat.value: 0 for cat in RecommendationCategory}
        for s in selected:
            allocation[s.item.category.value] += 1

        return RecommendationBatch(
            items=[s.item for s in selected],
            threshold_applied=threshold,
            mmr_lambda=mmr_lambda,
            allocation=allocation,
            model_version=self.model_version,
            embedding_version=self.embedding_model.version,
        )
