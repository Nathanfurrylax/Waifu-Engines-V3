# Base de données (Supabase / PostgreSQL + pgvector)

Voir `database/schema.sql`, `database/migrations/001_initial_schema.sql` et `database/policies/001_rls_policies.sql`.

## Extensions requises
- `pgcrypto` (génération UUID)
- `vector` (`pgvector` pour la recherche vectorielle cosinus)
- `pg_trgm` (recherche floue sur noms et alias)

## Tables principales
- **Utilisateurs & auth** : `user_profiles`, `user_external_accounts`
- **Catalogue & provenance** : `providers`, `characters`, `character_sources`, `traits`, `character_traits`, `character_embeddings`
- **Interactions privées** : `favorites`, `ratings`, `feedback`
- **Apprentissage & historique** : `user_preferences`, `user_trait_weights`, `user_preference_clusters`, `recommendation_models`, `recommendation_sessions`, `recommendations`, `recommendation_events`
- **Gouvernance** : `reports`, `import_jobs`, `audit_logs`

## Sécurité (RLS)
Toutes les tables privées imposent `auth.uid() = user_id`. Les fiches catalogue actives sont en lecture seule publique. La clé `service_role` n'est jamais exposée aux clients.
