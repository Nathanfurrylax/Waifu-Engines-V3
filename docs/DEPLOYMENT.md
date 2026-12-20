# Déploiement

Aucun déploiement en production n'est déclenché automatiquement par la CI sans configuration et validation explicites.

## Base Supabase
1. Créez un projet Supabase dans la région souhaitée.
2. Exécutez `database/migrations/001_initial_schema.sql`.
3. Exécutez `database/policies/001_rls_policies.sql`.
4. Vérifiez l'activation de `pgvector` et des politiques RLS.

## Backend FastAPI (Docker)
```bash
docker build -t waifu-recommendation-engine:0.1.0 .
docker run --rm -p 8000:8000 --env-file .env waifu-recommendation-engine:0.1.0
```

Vérifiez `GET /api/v1/health`.

## Variables d'environnement obligatoires
Configurez `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `SUPABASE_SERVICE_ROLE_KEY`, `SUPABASE_JWT_SECRET`, `DATABASE_URL` et `CORS_ALLOWED_ORIGINS` uniquement via votre gestionnaire de secrets d'hébergement.
