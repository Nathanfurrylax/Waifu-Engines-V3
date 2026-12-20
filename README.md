# Waifu Recommendation Engine

Plateforme intelligente, multi-utilisateurs et multi-plateformes de découverte, comparaison et recommandation de personnages fictifs.

## Architecture en un coup d'œil

Toutes les interfaces (Web, Android, Discord) consomment **une seule API REST versionnée** (`/api/v1/`) adossée à **un seul moteur de recommandation indépendant** (`recommendation_engine/`).

```text
Web / Android / Discord  ──►  FastAPI (/api/v1/)  ──►  Recommendation Engine (Python pur)
                                      │
                                      ▼
                       Supabase PostgreSQL + pgvector + RLS
```

## Structure du dépôt

| Dossier / Fichier | Rôle |
|---|---|
| `recommendation_engine/` | Moteur indépendant (similarité sans pénalité des inconnus, TF-IDF/embeddings versionnés, apprentissage, clustering, seuil dynamique, exploration 40/35/25, MMR, explications, métriques) |
| `providers/` | Interface `CharacterProvider`, validation, normalisation, cache, rate limiting, déduplication, adaptateur manuel |
| `backend/` | API FastAPI versionnée `/api/v1/`, vérification JWT Supabase, middlewares, schémas Pydantic |
| `database/` | Schéma PostgreSQL + `pgvector`, migrations versionnées, politiques RLS |
| `app/` | Client Android natif (Kotlin / Jetpack Compose / Material 3) consommant `/api/v1/` |
| `frontend/` | Cadre réservé au futur client Web (Phase 7) |
| `discord_bot/` | Cadre réservé au futur bot Discord (Phase 7) |
| `scripts/` | Outils CLI (validation catalogue, reconstruction d'embeddings, évaluation) |
| `docs/` | Documentation technique (`ARCHITECTURE`, `API`, `DATABASE`, `ALGORITHM`, `DEVELOPMENT`, `DEPLOYMENT`, `TESTING`, `ROADMAP`) et ADR (`decisions/`) |
| `.github/` | Modèles d'issues/PR, workflows CI (`tests`, `lint`, `security`, `documentation`), `CODEOWNERS`, `dependabot.yml` |

## Démarrage rapide

### 1. Tests du moteur et des providers (Python 3.11+ sans dépendance externe obligatoire)

```bash
python3 -m unittest discover -s recommendation_engine/tests -v
python3 -m unittest discover -s providers/tests -v
```

### 2. Backend FastAPI (avec environnement virtuel)

```bash
cp .env.example .env
# Renseignez vos propres variables Supabase et de sécurité dans .env
python3 -m venv .venv
source .venv/bin/activate
pip install -e ".[dev]"
uvicorn backend.app.main:app --reload
```

La documentation OpenAPI interactive est alors accessible sur `http://localhost:8000/docs`.

### 3. Client Android

Ouvrez le module `app/` (ou laissez l'environnement Android Studio compiler). Par défaut, configurez l'URL du backend `/api/v1/` dans l'onglet **Profil** de l'application (`http://10.0.2.2:8000` depuis l'émulateur Android vers un serveur local).

## Principes fondamentaux

- **Une donnée inconnue n'est jamais une différence** : les champs `unknown` / `absent` sont exclus du calcul de similarité et réduisent la **confiance**, jamais le score par pénalité automatique.
- **Compatibilité ≠ probabilité** : les scores sont exposés avec un indice de confiance séparé et `is_estimated: true`.
- **Sécurité par conception** : vérification JWT côté serveur, Row Level Security (`RLS`) par utilisateur, zéro clé `service_role` côté client.
- **Aucun secret dans Git** : `.env.example` ne contient que des noms de variables fictifs.

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [API FastAPI](docs/API.md)
- [Base de données & RLS](docs/DATABASE.md)
- [Algorithme de recommandation](docs/ALGORITHM.md)
- [Développement](docs/DEVELOPMENT.md)
- [Tests & qualité](docs/TESTING.md)
- [Déploiement](docs/DEPLOYMENT.md)
- [Feuille de route](docs/ROADMAP.md)
- [Décisions d'architecture (ADR)](docs/decisions/)
- [Contribuer](CONTRIBUTING.md)
- [Sécurité](SECURITY.md)
- [Historique des versions](CHANGELOG.md)
