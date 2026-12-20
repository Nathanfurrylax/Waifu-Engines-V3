-- Waifu Recommendation Engine — Politiques Row Level Security (RLS)
-- Principe zéro confiance : aucune donnée privée n'est accessible hors de son propriétaire.

-- Helper pour vérifier un rôle dans user_profiles
CREATE OR REPLACE FUNCTION public.has_role(required_role user_role)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.user_profiles
        WHERE id = auth.uid()
          AND (
              role = required_role
              OR (required_role = 'moderator' AND role = 'admin')
          )
    );
$$;

-- Activation RLS sur toutes les tables applicatives
ALTER TABLE user_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_external_accounts ENABLE ROW LEVEL SECURITY;
ALTER TABLE providers ENABLE ROW LEVEL SECURITY;
ALTER TABLE characters ENABLE ROW LEVEL SECURITY;
ALTER TABLE character_sources ENABLE ROW LEVEL SECURITY;
ALTER TABLE traits ENABLE ROW LEVEL SECURITY;
ALTER TABLE character_traits ENABLE ROW LEVEL SECURITY;
ALTER TABLE character_embeddings ENABLE ROW LEVEL SECURITY;
ALTER TABLE favorites ENABLE ROW LEVEL SECURITY;
ALTER TABLE ratings ENABLE ROW LEVEL SECURITY;
ALTER TABLE feedback ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_preferences ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_trait_weights ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_preference_clusters ENABLE ROW LEVEL SECURITY;
ALTER TABLE recommendation_models ENABLE ROW LEVEL SECURITY;
ALTER TABLE recommendation_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE recommendations ENABLE ROW LEVEL SECURITY;
ALTER TABLE recommendation_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE import_jobs ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_logs ENABLE ROW LEVEL SECURITY;

-- Catalogue commun : lecture publique des fiches actives, écriture admin/modérateur
CREATE POLICY characters_public_read ON characters
    FOR SELECT USING (is_active = TRUE OR public.has_role('moderator'));
CREATE POLICY characters_admin_write ON characters
    FOR ALL USING (public.has_role('admin')) WITH CHECK (public.has_role('admin'));

CREATE POLICY traits_public_read ON traits FOR SELECT USING (TRUE);
CREATE POLICY traits_admin_write ON traits
    FOR ALL USING (public.has_role('admin')) WITH CHECK (public.has_role('admin'));

CREATE POLICY character_traits_public_read ON character_traits FOR SELECT USING (TRUE);
CREATE POLICY character_traits_admin_write ON character_traits
    FOR ALL USING (public.has_role('moderator')) WITH CHECK (public.has_role('moderator'));

CREATE POLICY character_sources_public_read ON character_sources FOR SELECT USING (TRUE);
CREATE POLICY character_sources_admin_write ON character_sources
    FOR ALL USING (public.has_role('admin')) WITH CHECK (public.has_role('admin'));

CREATE POLICY character_embeddings_public_read ON character_embeddings FOR SELECT USING (TRUE);
CREATE POLICY character_embeddings_admin_write ON character_embeddings
    FOR ALL USING (public.has_role('admin')) WITH CHECK (public.has_role('admin'));

-- Données privées strictement isolées par auth.uid() = user_id
CREATE POLICY user_profiles_self_select ON user_profiles
    FOR SELECT USING (auth.uid() = id OR public.has_role('admin'));
CREATE POLICY user_profiles_self_update ON user_profiles
    FOR UPDATE USING (auth.uid() = id) WITH CHECK (auth.uid() = id);

CREATE POLICY user_external_accounts_self ON user_external_accounts
    FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

CREATE POLICY favorites_self ON favorites
    FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

CREATE POLICY ratings_self ON ratings
    FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

CREATE POLICY feedback_self ON feedback
    FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

CREATE POLICY user_preferences_self ON user_preferences
    FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

CREATE POLICY user_trait_weights_self ON user_trait_weights
    FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

CREATE POLICY user_preference_clusters_self ON user_preference_clusters
    FOR SELECT USING (auth.uid() = user_id);

CREATE POLICY recommendation_sessions_self ON recommendation_sessions
    FOR SELECT USING (auth.uid() = user_id);

CREATE POLICY recommendations_self ON recommendations
    FOR SELECT USING (auth.uid() = user_id);

CREATE POLICY recommendation_events_self_select ON recommendation_events
    FOR SELECT USING (auth.uid() = user_id);
CREATE POLICY recommendation_events_self_insert ON recommendation_events
    FOR INSERT WITH CHECK (auth.uid() = user_id);

-- Signalements : création authentifiée, lecture propriétaire ou modérateur/admin
CREATE POLICY reports_insert_auth ON reports
    FOR INSERT WITH CHECK (auth.uid() = reporter_id);
CREATE POLICY reports_read_own_or_mod ON reports
    FOR SELECT USING (auth.uid() = reporter_id OR public.has_role('moderator'));
CREATE POLICY reports_update_mod ON reports
    FOR UPDATE USING (public.has_role('moderator')) WITH CHECK (public.has_role('moderator'));

-- Tables d'administration et d'audit
CREATE POLICY providers_admin_all ON providers
    FOR ALL USING (public.has_role('admin')) WITH CHECK (public.has_role('admin'));
CREATE POLICY recommendation_models_admin_read ON recommendation_models
    FOR SELECT USING (public.has_role('admin'));
CREATE POLICY import_jobs_admin_all ON import_jobs
    FOR ALL USING (public.has_role('admin')) WITH CHECK (public.has_role('admin'));
CREATE POLICY audit_logs_admin_read ON audit_logs
    FOR SELECT USING (public.has_role('admin'));
