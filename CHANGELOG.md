<div align="center">

# 📜 Changelog

**Historique complet des évolutions de _Waifu Recommendation Engine_**

Format basé sur [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/) • Versionnage sémantique (`MAJOR.MINOR.PATCH`)

<p>
  <img src="https://img.shields.io/badge/Version%20actuelle-0.3.0-8957E5?style=for-the-badge" alt="Version 0.3.0" />
  <img src="https://img.shields.io/badge/Keep%20a%20Changelog-1.1.0-E05735?style=for-the-badge" alt="Keep a Changelog" />
  <img src="https://img.shields.io/badge/SemVer-2.0.0-3F4F75?style=for-the-badge" alt="SemVer" />
</p>

</div>

---

## 🗂️ Vue d'ensemble des versions

| Version | Date | Résumé | Statut |
| :---: | :---: | :--- | :---: |
| **`Non publié`** | — | Client Web, connexion Supabase live, hébergement bot Discord | ⏳ Prévu |
| **[`0.3.0`](#030--2026-12-20)** | `2026-12-20` | 3 APIs gratuites SFW (**AniList**, **Jikan / MAL**, **Waifu.pics**) côté Python & Android + images Coil | ✅ Testé |
| **[`0.2.0`](#020--2026-12-20)** | `2026-12-20` | **Firebase Firestore** + **Google Sign-In**, règles zéro-trust testées & déployées | ✅ Déployé |
| **[`0.1.0`](#010--2026-12-20)** | `2026-12-20` | Fondations monorepo, moteur indépendant Python, backend FastAPI, SQL/RLS, Discord & Android initial | ✅ Testé |

---

## [Non publié]

> *Éléments planifiés dans la [`ROADMAP.md`](docs/ROADMAP.md) — non implémentés ou non connectés à ce jour.*

### 🔮 Prévu
- **Client Web** (`frontend/`) connecté à l'API `/api/v1/` (Phase 7).
- **Connexion Supabase en direct** : branchement du dépôt PostgreSQL + `pgvector` sur les routes HTTP FastAPI (actuellement prêtes mais retournant `503` sans variables d'environnement live).
- **Authentification multi-fournisseurs** (E-mail/Mot de passe & Téléphone) à activer manuellement dans la console Firebase si souhaité.
- **Déploiement continu** du bot Discord et tests réseau end-to-end sur appareil Android réel.

---

## [0.3.0] — 2026-12-20

> **🌐 Intégration des 3 APIs gratuites sans clé (architecture centralisée & directe)**

### ✨ Ajouté
- **Adaptateurs Python centralisés (`providers/adapters/`)** :
  - `http_utils.py` : client HTTP JSON basé sur la bibliothèque standard Python (aucune nouvelle dépendance requise).
  - `anilist_adapter.py` : client GraphQL **AniList** (`https://graphql.anilist.co`) avec cache TTL, limiteur `80 req/min`, nettoyage des spoilers/HTML et extraction des métadonnées.
  - `jikan_adapter.py` : client REST **Jikan / MyAnimeList v4** (`https://api.jikan.moe/v4`) avec cache TTL, limiteur `50 req/min`, recherche & top personnages.
  - `waifu_pics_adapter.py` : client **Waifu.pics** strictement **SFW** (liste blanche de 15 catégories, aucune route NSFW autorisée, aucun trait inventé).
  - `build_default_registry()` exporté dans `providers/__init__.py` enregistrant `manual`, `anilist`, `jikan` et `waifu_pics`.
- **Intégration directe Android (`PublicCharacterApis.kt`)** :
  - Appels HTTPS directs via Retrofit/OkHttp/Moshi vers **AniList**, **Jikan / MAL** et **Waifu.pics SFW**.
  - Activation de **Coil Compose** (`coil-compose`) pour l'affichage asynchrone des portraits et illustrations SFW.
  - Puces de sélection de source (`AniList`, `Jikan / MAL`, `Waifu.pics SFW`, `API /api/v1/`) et filtres de catégories SFW dans **`CatalogScreen`**.
  - Carte dédiée **« Illustration SFW (Waifu.pics) »** dans **`DiscoverScreen`** avec bouton de rafraîchissement et sélecteur de catégorie.
  - Champs optionnels `imageUrl` et `source` ajoutés à `CharacterSummaryDto` (rétrocompatibles avec FastAPI).

### 🧪 Tests
- `providers/tests/test_providers.py` : **7/7 tests passés** (parsing AniList + cache, parsing Jikan, liste blanche SFW Waifu.pics et rejet des catégories non SFW, registre par défaut).
- `EngineClientUnitTest.kt` : **6/6 tests JVM passés** (bascule entre les 3 sources APIs, chargement d'image SFW, validation SFW, nettoyage HTML/spoilers AniList).
- Non-régression vérifiée sur `recommendation_engine` (`10/10`), `backend` (`5/5`) et `discord_bot` (`2/2`).

### 📝 Transparence
- Aucun appel réseau externe n'a été exécuté depuis le bac à sable de build ; les adaptateurs sont validés avec des transports simulés déterministes.
- L'ancienne API `waifu.im` étant définitivement fermée, elle a été volontairement écartée.

---

## [0.2.0] — 2026-12-20

> **🔥 Cloud Android privé : Firebase Firestore & Google Sign-In**

### ✨ Ajouté
- **Authentification Google native** (`ui/auth/AuthScreen.kt`) :
  - Jetpack **Credential Manager** (`GetSignInWithGoogleOption` interactif + `GetGoogleIdOption` silencieux au démarrage).
  - Déconnexion sécurisée avec `withContext(NonCancellable)` et vidage d'état Credential Manager.
  - Portail d'authentification à la racine (`MainActivity.kt`) avec `key(uid)` et `ViewModel` scopé par utilisateur.
- **Couche de persistance Firestore** (`data/`) :
  - Base nommée `ai-studio-android-waifueng-5718c9e2-0468-4717-9f1c-3df762af7e87` sur le projet `api-avec-chatgpt`.
  - `FirestoreModels.kt` (`@Keep`, `@IgnoreExtraProperties`, `@DocumentId`, `@ServerTimestamp` avec lecture `ESTIMATE`).
  - `WaifuFirestoreRepository.kt` : synchronisation temps réel des préférences, thèmes, densité, animations, URL serveur, pondérations, favoris, notes 1–10, avis et historique de sessions.
  - `FirestoreErrorHandler.kt` : journalisation JSON structurée des erreurs Firestore.
- **Interface & UX** :
  - Carte de compte Google connecté, indicateur de synchronisation cloud et bouton **Se déconnecter** dans **`ProfileScreen`**.
  - Badges de note/avis synchronisés sur les cartes de **`DiscoverScreen`**.
  - Suppression de favoris directement depuis **`FavoritesScreen`**.
- **Règles & configuration** :
  - `firebase-blueprint.json`, `firestore.rules`, `firebase.json` (base unique, émulateur port `8085`) et `firestore.test.js`.

### 🔒 Sécurité
- Politique **zéro-trust** déployée en direct sur `api-avec-chatgpt` (`fax.DeployRules`) : refus global par défaut, accès strict `request.auth.uid == userId`, validation des types/bornes/enums, immutabilité de `userId` et `createdAt`, horodatages `<= request.time`, historique en ajout seul (`append-only`).
- Aucune authentification anonyme ni email/mot de passe en dur dans le code Android.
- Le jeton JWT Supabase reste **strictement en mémoire** et n'est jamais persisté dans Firestore.

### 🐛 Corrigé
- **Écrasement des modifications locales non sauvegardées** (`EngineViewModel.kt`) : un test JVM a révélé qu'une mise à jour rapide des préférences (thème / densité / animations) pouvait renvoyer un snapshot Firestore écrasant un slider de pondération ou une URL serveur en cours d'édition.
  - *Correction* : ajout des gardes `hasUnsavedWeights` et `hasUnsavedServerUrl` + test de non-régression validé.
- Remplacement des icônes dépréciées (`ManageSearch`, `Login`) par leurs variantes `Icons.AutoMirrored`.

### 🧪 Tests
- `firestore.test.js` : **7/7 suites réussies** contre l'émulateur Firestore local (accès non authentifié, isolation inter-utilisateurs Alice/Bob, champs interdits, bornes de notes `1..10`, enums, historique immuable).
- Compilation Kotlin et tests unitaires JVM réussis (`BUILD SUCCESSFUL`).

---

## [0.1.0] — 2026-12-20

> **🏗️ Fondations complètes du monorepo Waifu Recommendation Engine**

### ✨ Ajouté
- **Phase 0 — Architecture & ADR** :
  - Documentation technique complète dans `docs/` (`ARCHITECTURE`, `API`, `DATABASE`, `ALGORITHM`, `DEVELOPMENT`, `DEPLOYMENT`, `TESTING`, `ROADMAP`).
  - Décisions d'architecture `ADR-000` à `ADR-004` dans `docs/decisions/`.
- **Phase 1 — Gouvernance & Fondations** :
  - `README.md`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, `LICENSE` (MIT), `pyproject.toml`, `Dockerfile`, `docker-compose.yml`, `.env.example`.
  - `.github/` : 5 modèles d'issues (`bug_report`, `feature_request`, `improvement`, `data_problem`, `question`), `PULL_REQUEST_TEMPLATE.md`, `CODEOWNERS`, `dependabot.yml` et 4 workflows CI (`tests`, `lint`, `security`, `documentation`).
  - Schéma SQL PostgreSQL / Supabase + `pgvector` (21 tables, index HNSW & `pg_trgm`) et politiques RLS (`database/`).
  - Squelette backend FastAPI `/api/v1/` (`backend/app/`).
- **Phase 2 — Catalogue & Providers initiaux** :
  - Interface `CharacterProvider`, `ProviderRegistry`, `TTLCache`, `SlidingWindowRateLimiter`, validation, normalisation, déduplication et `ManualCharacterProvider`.
- **Phases 4–6 — Moteur de recommandation indépendant (`recommendation_engine/`)** :
  - Gestion stricte des 5 statuts de données manquantes sans pénalité automatique.
  - Similarité pondérée / Jaccard / cosinus, embeddings TF-IDF versionnés, apprentissage idempotent des préférences, clustering multi-profils.
  - Seuil dynamique adaptatif, allocation d'exploration **40 / 35 / 25**, diversification **MMR**, anti-doublons, confiance séparée, explications vérifiables et métriques par catégorie.
- **Services métier backend & Discord** :
  - `RepositoryProtocol`, `InMemoryRepository` (tests), `CatalogService`, `InteractionService`, `RecommendationService`, `DiscordLinkService` (codes à usage unique hachés) et middleware `request_id.py`.
  - Client API bot Discord (`discord_bot/bot.py`) avec 8 commandes slash + `/link` sans duplication d'algorithme.
  - Scripts CLI (`scripts/setup.py`, `evaluate_model.py`, `validate_catalogue.py`, `rebuild_embeddings.py`).
- **Phase 8 — Application Android initiale (`Waifu Engine`)** :
  - Interface Jetpack Compose / Material 3 avec icône adaptative personnalisée, client Retrofit/Moshi/OkHttp `/api/v1/`, 6 thèmes visuels (`Auto`, `Sombre`, `Clair`, `Coloré`, `Cyberpunk`, `Néon`), densité, animations, sélecteur de note 1–10 et feedback neutre.

### 🐛 Corrigé
- **Seuil dynamique sur petit catalogue** (`recommendation_engine/dynamic_threshold.py`) : le plancher absolu `20.0` éliminait un candidat d'exploration libre scoré `15.0` sur un catalogue de 3 fiches.
  - *Correction* : retour de `guarantee_threshold` lorsque le nombre de candidats est inférieur ou égal à `min_results`, avec test de non-régression.

### 🔒 Sécurité
- Aucun secret réel ni clé `service_role` dans le code source ou la documentation.
- Isolation stricte prévue côté PostgreSQL (RLS) et vérifiée sur les tests de services backend (`backend/tests/`).

---

<div align="center">
  <sub>Retour à la <a href="README.md">page principale du projet</a></sub>
</div>
