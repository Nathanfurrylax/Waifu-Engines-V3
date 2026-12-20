# Architecture technique

## Vue d'ensemble

Le **Waifu Recommendation Engine** suit une séparation stricte entre présentation, exposition HTTP, logique métier, moteur de recommandation et persistance.

```mermaid
flowchart TB
    Web["Client Web\n(Phase 7)"] --> API
    Android["Client Android\n(Kotlin / Compose)"] --> API
    Discord["Bot Discord\n(Phase 7)"] --> API

    subgraph API["Backend FastAPI (/api/v1/)"]
        MW["Middlewares\n(Request ID, Erreurs, CORS)"]
        Auth["Auth JWT Supabase\n& RBAC"]
        Routes["Routeurs v1"]
        Services["Services métier"]
    end

    API --> Engine["recommendation_engine\n(Python pur, indépendant)"]
    API --> Providers["providers\n(CharacterProvider & adaptateurs)"]
    API --> DB["Supabase PostgreSQL\n+ pgvector + RLS"]
```

## Principes

- **Moteur unique** : aucun client (Web, Android, Discord) ne duplique l'algorithme.
- **Indépendance** : `recommendation_engine/` n'importe ni FastAPI ni Supabase.
- **Données manquantes** : `unknown`/`absent` sont exclus du calcul de similarité et réduisent uniquement la **confiance**.
- **Évolutivité** : les modèles d'embeddings et de ranking sont versionnés et remplaçables sans réécriture de l'API.

## Flux événementiel

1. Interaction utilisateur → validation Pydantic + identité extraite du JWT vérifié.
2. Persistance de l'état courant (`favorites` / `ratings` / `feedback`) et ajout d'un événement idempotent dans `recommendation_events`.
3. Marquage `user_profiles.profile_dirty = TRUE`.
4. Recalcul ciblé pour cet utilisateur lors d'un `POST /recommendations/refresh` ou d'un `GET /recommendations`.
5. Calculs coûteux (embeddings, clustering, réentraînement) exécutés de façon différée.
