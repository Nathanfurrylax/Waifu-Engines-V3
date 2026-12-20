# Base de données (Supabase / PostgreSQL + pgvector)

## Ordre d'application
1. `migrations/001_initial_schema.sql` : extensions, types ENUM, 21 tables, contraintes et index (`HNSW`, `GIN`/`pg_trgm`, B-tree).
2. `policies/001_rls_policies.sql` : activation de la Row Level Security (`RLS`) et politiques d'isolation strictes par utilisateur.

`schema.sql` consolide l'état cible du schéma de référence.

## Avertissements de sécurité
- Ne désactivez jamais la RLS sur les tables privées en production.
- N'utilisez jamais la clé `service_role` dans le frontend Web, l'application Android ou le bot Discord.
- Vérifiez la dimension du vecteur `character_embeddings.embedding` avant d'activer un modèle d'embedding différent de 384 dimensions.
