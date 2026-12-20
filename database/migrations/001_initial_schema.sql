-- Waifu Recommendation Engine — Migration 001 : Schéma initial
-- PostgreSQL 15+ / Supabase avec pgvector

CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

DO $$ BEGIN
    CREATE TYPE trait_status AS ENUM ('unknown', 'absent', 'contradictory', 'confirmed', 'estimated');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    CREATE TYPE feedback_type AS ENUM ('like', 'neutral', 'dislike', 'not_interested');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    CREATE TYPE rec_category AS ENUM ('direct_similarity', 'neighbor_discovery', 'free_exploration');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    CREATE TYPE user_role AS ENUM ('user', 'moderator', 'admin');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    CREATE TYPE report_status AS ENUM ('open', 'reviewing', 'resolved', 'rejected');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

-- 1. Profils utilisateurs
CREATE TABLE IF NOT EXISTS user_profiles (
    id              UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    display_name    TEXT,
    role            user_role NOT NULL DEFAULT 'user',
    settings        JSONB NOT NULL DEFAULT '{}'::jsonb,
    profile_dirty   BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 2. Liaison sécurisée comptes externes (Discord)
CREATE TABLE IF NOT EXISTS user_external_accounts (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    provider_name    TEXT NOT NULL CHECK (provider_name IN ('discord')),
    external_user_id TEXT NOT NULL,
    linked_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (provider_name, external_user_id),
    UNIQUE (user_id, provider_name)
);

-- 3. Fournisseurs de données
CREATE TABLE IF NOT EXISTS providers (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code            TEXT NOT NULL UNIQUE,
    name            TEXT NOT NULL,
    base_url        TEXT,
    is_enabled      BOOLEAN NOT NULL DEFAULT FALSE,
    tos_verified_at TIMESTAMPTZ,
    ml_allowed      BOOLEAN NOT NULL DEFAULT FALSE,
    image_allowed   BOOLEAN NOT NULL DEFAULT FALSE,
    rate_limit_rpm  INTEGER CHECK (rate_limit_rpm IS NULL OR rate_limit_rpm > 0),
    health_status   TEXT NOT NULL DEFAULT 'unknown',
    last_checked_at TIMESTAMPTZ,
    notes           TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 4. Catalogue principal
CREATE TABLE IF NOT EXISTS characters (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug                 TEXT NOT NULL UNIQUE,
    canonical_name       TEXT NOT NULL,
    alt_names            TEXT[] NOT NULL DEFAULT '{}',
    description          TEXT,
    gender               TEXT,
    universe             TEXT,
    work_title           TEXT,
    work_type            TEXT,
    primary_image_url    TEXT,
    secondary_image_urls TEXT[] NOT NULL DEFAULT '{}',
    content_rating       TEXT NOT NULL DEFAULT 'general' CHECK (content_rating IN ('general', 'teen', 'mature')),
    is_custom            BOOLEAN NOT NULL DEFAULT FALSE,
    created_by           UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    is_active            BOOLEAN NOT NULL DEFAULT TRUE,
    completeness_score   REAL NOT NULL DEFAULT 0.0 CHECK (completeness_score BETWEEN 0 AND 1),
    merged_into_id       UUID REFERENCES characters(id) ON DELETE SET NULL,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 5. Provenance multi-sources
CREATE TABLE IF NOT EXISTS character_sources (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    character_id   UUID NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
    provider_id    UUID NOT NULL REFERENCES providers(id) ON DELETE RESTRICT,
    external_id    TEXT NOT NULL,
    source_url     TEXT,
    license_or_tos TEXT,
    confidence     REAL NOT NULL DEFAULT 0.5 CHECK (confidence BETWEEN 0 AND 1),
    imported_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    verified_at    TIMESTAMPTZ,
    raw_hash       TEXT,
    UNIQUE (provider_id, external_id)
);

-- 6. Référentiel des traits normalisés
CREATE TABLE IF NOT EXISTS traits (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category       TEXT NOT NULL CHECK (
        category IN (
            'personality', 'temperament', 'archetype', 'appearance', 'style',
            'species', 'abilities', 'relational', 'universe', 'role'
        )
    ),
    normalized_key TEXT NOT NULL,
    display_label  TEXT NOT NULL,
    weight_group   TEXT NOT NULL CHECK (
        weight_group IN (
            'personality', 'appearance_style', 'archetype',
            'behavior', 'universe_atmosphere', 'narrative_role'
        )
    ),
    description    TEXT,
    UNIQUE (category, normalized_key)
);

-- 7. Association personnages <-> traits
CREATE TABLE IF NOT EXISTS character_traits (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    character_id UUID NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
    trait_id     UUID NOT NULL REFERENCES traits(id) ON DELETE CASCADE,
    status       trait_status NOT NULL DEFAULT 'confirmed',
    intensity    REAL CHECK (intensity IS NULL OR intensity BETWEEN 0 AND 1),
    confidence   REAL NOT NULL DEFAULT 0.5 CHECK (confidence BETWEEN 0 AND 1),
    source_id    UUID REFERENCES character_sources(id) ON DELETE SET NULL,
    source_type  TEXT NOT NULL CHECK (source_type IN ('manual', 'api', 'estimated')),
    verified_at  TIMESTAMPTZ,
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (character_id, trait_id)
);

-- 8. Embeddings versionnés
CREATE TABLE IF NOT EXISTS character_embeddings (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    character_id  UUID NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
    model_name    TEXT NOT NULL,
    model_version TEXT NOT NULL,
    content_hash  TEXT NOT NULL,
    dimensions    INTEGER NOT NULL CHECK (dimensions > 0),
    embedding     vector(384) NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (character_id, model_name, model_version)
);

-- 9. Favoris (distincts des appréciations)
CREATE TABLE IF NOT EXISTS favorites (
    user_id      UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    character_id UUID NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, character_id)
);

-- 10. Notes 1 à 10
CREATE TABLE IF NOT EXISTS ratings (
    user_id      UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    character_id UUID NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
    score        SMALLINT NOT NULL CHECK (score BETWEEN 1 AND 10),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, character_id)
);

-- 11. Appréciations / feedback
CREATE TABLE IF NOT EXISTS feedback (
    user_id      UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    character_id UUID NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
    value        feedback_type NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, character_id)
);

-- 12. Profil de préférences appris
CREATE TABLE IF NOT EXISTS user_preferences (
    user_id            UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    maturity_level     SMALLINT NOT NULL DEFAULT 1 CHECK (maturity_level BETWEEN 1 AND 5),
    interaction_count  INTEGER NOT NULL DEFAULT 0 CHECK (interaction_count >= 0),
    score_coeffs       JSONB NOT NULL DEFAULT '{"C":0.35,"E":0.20,"P":0.30,"D":0.15}'::jsonb,
    exploration_ratios JSONB NOT NULL DEFAULT '{"direct_similarity":0.40,"neighbor_discovery":0.35,"free_exploration":0.25}'::jsonb,
    dynamic_threshold  REAL,
    profile_summary    JSONB NOT NULL DEFAULT '{}'::jsonb,
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 13. Poids personnalisés par groupe / trait
CREATE TABLE IF NOT EXISTS user_trait_weights (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    weight_group     TEXT NOT NULL,
    trait_id         UUID REFERENCES traits(id) ON DELETE CASCADE,
    manual_weight    REAL CHECK (manual_weight IS NULL OR manual_weight >= 0),
    learned_weight   REAL NOT NULL DEFAULT 0.0,
    effective_weight REAL NOT NULL DEFAULT 0.0,
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 14. Clusters de préférences multi-profils
CREATE TABLE IF NOT EXISTS user_preference_clusters (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    model_version TEXT NOT NULL,
    cluster_index INTEGER NOT NULL CHECK (cluster_index >= 0),
    label         TEXT,
    centroid      vector(384),
    trait_profile JSONB NOT NULL DEFAULT '{}'::jsonb,
    member_count  INTEGER NOT NULL DEFAULT 0 CHECK (member_count >= 0),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id, model_version, cluster_index)
);

-- 15. Versions des modèles
CREATE TABLE IF NOT EXISTS recommendation_models (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    version      TEXT NOT NULL UNIQUE,
    algorithm    TEXT NOT NULL,
    status       TEXT NOT NULL CHECK (status IN ('candidate', 'active', 'archived', 'rolled_back')),
    hyperparams  JSONB NOT NULL DEFAULT '{}'::jsonb,
    metrics      JSONB NOT NULL DEFAULT '{}'::jsonb,
    trained_at   TIMESTAMPTZ,
    activated_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 16. Sessions de recommandation
CREATE TABLE IF NOT EXISTS recommendation_sessions (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id           UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    model_version     TEXT NOT NULL REFERENCES recommendation_models(version),
    threshold_applied REAL NOT NULL,
    mmr_lambda        REAL NOT NULL CHECK (mmr_lambda BETWEEN 0 AND 1),
    allocation        JSONB NOT NULL,
    compute_ms        INTEGER,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 17. Recommandations persistées avec explications
CREATE TABLE IF NOT EXISTS recommendations (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id      UUID NOT NULL REFERENCES recommendation_sessions(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    character_id    UUID NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
    rank_position   INTEGER NOT NULL CHECK (rank_position >= 1),
    category        rec_category NOT NULL,
    compatibility   REAL NOT NULL CHECK (compatibility BETWEEN 0 AND 100),
    confidence      REAL NOT NULL CHECK (confidence BETWEEN 0 AND 100),
    is_estimated    BOOLEAN NOT NULL DEFAULT TRUE,
    score_breakdown JSONB NOT NULL,
    reasons         JSONB NOT NULL,
    model_version   TEXT NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (session_id, character_id)
);

-- 18. Journal d'événements idempotent
CREATE TABLE IF NOT EXISTS recommendation_events (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    character_id    UUID REFERENCES characters(id) ON DELETE SET NULL,
    session_id      UUID REFERENCES recommendation_sessions(id) ON DELETE SET NULL,
    event_type      TEXT NOT NULL,
    idempotency_key TEXT UNIQUE,
    payload         JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 19. Signalements / modération
CREATE TABLE IF NOT EXISTS reports (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reporter_id  UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    character_id UUID REFERENCES characters(id) ON DELETE CASCADE,
    category     TEXT NOT NULL,
    description  TEXT NOT NULL,
    proposed_fix JSONB,
    status       report_status NOT NULL DEFAULT 'open',
    reviewed_by  UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    reviewed_at  TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 20. Jobs d'import contrôlés
CREATE TABLE IF NOT EXISTS import_jobs (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    provider_id   UUID REFERENCES providers(id) ON DELETE SET NULL,
    requested_by  UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    status        TEXT NOT NULL CHECK (status IN ('pending', 'running', 'completed', 'failed')),
    stats         JSONB NOT NULL DEFAULT '{}'::jsonb,
    error_message TEXT,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at   TIMESTAMPTZ
);

-- 21. Journal d'audit sensible
CREATE TABLE IF NOT EXISTS audit_logs (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor_id    UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    action      TEXT NOT NULL,
    target_type TEXT NOT NULL,
    target_id   TEXT,
    metadata    JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Index de performance
CREATE INDEX IF NOT EXISTS idx_characters_name_trgm ON characters USING gin (canonical_name gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_characters_active ON characters (is_active) WHERE is_active = TRUE;
CREATE INDEX IF NOT EXISTS idx_character_traits_char ON character_traits (character_id);
CREATE INDEX IF NOT EXISTS idx_character_traits_trait ON character_traits (trait_id);
CREATE INDEX IF NOT EXISTS idx_character_embeddings_hnsw
    ON character_embeddings USING hnsw (embedding vector_cosine_ops);
CREATE INDEX IF NOT EXISTS idx_rec_events_user_time ON recommendation_events (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_rec_sessions_user_time ON recommendation_sessions (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_recommendations_user_time ON recommendations (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_reports_status ON reports (status);
