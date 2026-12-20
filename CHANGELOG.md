# Changelog

Toutes les modifications notables de ce projet sont documentées dans ce fichier, selon le format [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/) et le versionnage sémantique (`MAJOR.MINOR.PATCH`).

## [Non publié]

### Ajouté
- **Phase 0 (Architecture & ADR)** : rédaction de `ADR-000` à `ADR-004` et de la documentation technique complète (`docs/`).
- **Phase 1 (Fondations)** :
  - Gouvernance GitHub (`README.md`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, `LICENSE`, `pyproject.toml`, `Dockerfile`, `docker-compose.yml`).
  - Modèles `.github/ISSUE_TEMPLATE/` (5 formulaires), `PULL_REQUEST_TEMPLATE.md`, `CODEOWNERS`, `dependabot.yml` et 4 workflows CI (`tests`, `lint`, `security`, `documentation`).
  - Schéma SQL PostgreSQL / Supabase + `pgvector` (`database/schema.sql`, `migrations/001_initial_schema.sql`, `policies/001_rls_policies.sql`).
  - Structure du backend FastAPI `/api/v1/` (`backend/app/`).
- **Phase 2 (Catalogue & Providers)** : interface `CharacterProvider`, registre, cache, rate limiter, validation, normalisation, déduplication, adaptateur manuel et tests unitaires exécutables.
- **Phase 4–6 (Noyau du moteur indépendant)** : module `recommendation_engine/` en Python pur (gestion stricte des 5 statuts de données inconnues, similarité pondérée/Jaccard/cosinus, embeddings TF-IDF versionnés, apprentissage idempotent, clustering multi-profils, seuil dynamique, allocation 40/35/25, diversification MMR, anti-doublons, confiance séparée, explications, métriques par catégorie) et suite de tests exécutables.
- **Phase 8 (Client Android natif)** : application Jetpack Compose / Material 3 (`Waifu Engine`) branchée sur le contrat `/api/v1/` via Retrofit/Moshi/OkHttp avec thèmes configurables (Clair, Sombre, Auto, Cyberpunk, Néon), densité, animations, configuration serveur JWT, test réel `/api/v1/health`, sélecteur de note 1–10, feedback neutre, fiche détaillée des statuts de traits et tests unitaires JVM.
- **Services métier & tests d'isolation backend** : `RepositoryProtocol`, `InMemoryRepository` (tests uniquement), `CatalogService` (comparaison distinguant les traits inconnus), `InteractionService`, `RecommendationService`, `DiscordLinkService` (codes d'appairage hachés à usage unique), middleware `request_id.py` et tests de sécurité/RGPD (`backend/tests/`).
- **Client API bot Discord** (`discord_bot/bot.py`) : 8 commandes slash + `/link` branchées sur `/api/v1/` sans duplication d'algorithme, couvertes par `discord_bot/tests/`.
- **Scripts CLI** : `scripts/setup.py` (diagnostic local) et `scripts/rebuild_embeddings.py` (reconstruction versionnée TF-IDF).
- **Tests moteur avancés** : quotas `40/35/25`, diversification MMR, clustering multi-profils, pénalité de feedback négatif, traits contradictoires.

### Sécurité
- Isolation stricte prévue par Row Level Security (RLS) et vérification JWT côté serveur.
- Aucun secret réel ni fausse donnée serveur présenté comme réel.
