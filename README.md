<div align="center">

<img src="app/src/main/res/drawable/waifu_engine_icon_1797770382782.jpg" alt="Waifu Recommendation Engine" width="112" height="112" />

# ✨ Waifu Recommendation Engine

**Plateforme intelligente, multi-utilisateurs et multi-plateformes de découverte, comparaison et recommandation de personnages fictifs.**

*Un seul moteur indépendant • Une API versionnée `/api/v1/` • Des recommandations explicables • Zéro secret exposé*

<p>
  <img src="https://img.shields.io/badge/Python-3.11%2B-3776AB?style=for-the-badge&logo=python&logoColor=white" alt="Python 3.11+" />
  <img src="https://img.shields.io/badge/FastAPI-%2Fapi%2Fv1%2F-009688?style=for-the-badge&logo=fastapi&logoColor=white" alt="FastAPI" />
  <img src="https://img.shields.io/badge/Android-Jetpack%20Compose-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android Jetpack Compose" />
  <img src="https://img.shields.io/badge/Firebase-Firestore%20%2B%20Google%20Auth-FFCA28?style=for-the-badge&logo=firebase&logoColor=black" alt="Firebase" />
  <img src="https://img.shields.io/badge/Supabase-PostgreSQL%20%2B%20pgvector-3FCF8E?style=for-the-badge&logo=supabase&logoColor=black" alt="Supabase" />
</p>

<p>
  <img src="https://img.shields.io/badge/Tests%20Python-24%2F24%20pass%C3%A9s-2EA44F?style=flat-square&logo=checkmarx&logoColor=white" alt="Tests Python" />
  <img src="https://img.shields.io/badge/Tests%20Android%20JVM-6%2F6%20pass%C3%A9s-2EA44F?style=flat-square&logo=gradle&logoColor=white" alt="Tests Android" />
  <img src="https://img.shields.io/badge/R%C3%A8gles%20Firestore-7%2F7%20%26%20d%C3%A9ploy%C3%A9es-0969DA?style=flat-square&logo=googlecloud&logoColor=white" alt="Firestore Rules" />
  <img src="https://img.shields.io/badge/APIs%20publiques-100%25%20gratuites%20%26%20SFW-8957E5?style=flat-square" alt="APIs gratuites SFW" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/Licence-MIT-blue?style=flat-square" alt="Licence MIT" /></a>
</p>

<p>
  <a href="#-architecture-globale">Architecture</a> •
  <a href="#-pipeline-du-moteur">Moteur</a> •
  <a href="#-apis-gratuites-int%C3%A9gr%C3%A9es">APIs gratuites</a> •
  <a href="#-%C3%A9tat-du-projet">État réel</a> •
  <a href="#-d%C3%A9marrage-rapide">Installation</a> •
  <a href="#-documentation">Documentation</a> •
  <a href="CHANGELOG.md">Changelog</a>
</p>

</div>

---

## 🎯 Vision & Principes fondamentaux

| Principe | Garantie concrète |
| :--- | :--- |
| 🧠 **Données inconnues ≠ différences** | Les traits `unknown` ou `absent` sont exclus de la similarité et diminuent uniquement l'indice de **confiance** (jamais le score par pénalité artificielle). |
| 📊 **Compatibilité ≠ probabilité** | Chaque suggestion expose `compatibility` et `confidence` séparément avec le drapeau `is_estimated: true`. |
| 🧩 **Moteur unique & indépendant** | `recommendation_engine/` est écrit en Python pur sans dépendance web : aucun client (Web, Android, Discord) ne duplique l'algorithme. |
| 🔒 **Sécurité par conception** | Google Sign-In + règles Firestore zéro-trust testées & déployées sur Android ; JWT + Row Level Security (RLS) prévus côté Supabase. |
| 🆓 **Zéro coût obligatoire** | Catalogue alimenté par 3 APIs publiques gratuites sans clé (mode strictement **SFW**). |
| 🔍 **Transparence totale** | Aucune donnée fictive présentée comme réelle, et distinction claire entre ce qui est testé localement et ce qui reste à connecter en direct. |

---

## 🏗️ Architecture globale

Le projet combine une **architecture centralisée** (tous les clients passent par FastAPI `/api/v1/`) et une **lecture directe gratuite** côté Android pour parcourir les APIs publiques sans attendre le déploiement d'un serveur.

```mermaid
flowchart TB
    subgraph Clients["📱 Clients multi-plateformes"]
        AND["Android natif<br/>Kotlin / Jetpack Compose / M3"]
        WEB["Web<br/>(Phase 7 — cadre prêt)"]
        BOT["Bot Discord<br/>(8 commandes slash + /link)"]
    end

    subgraph CloudAndroid["🔥 Cloud Android (déployé)"]
        FAUTH["Firebase Auth<br/>Google Sign-In"]
        FS["Cloud Firestore<br/>préférences • favoris • notes • avis • historique"]
    end

    subgraph Backend["⚙️ Backend centralisé"]
        API["FastAPI (/api/v1/)<br/>Services • JWT • Middlewares"]
        ENG["Recommendation Engine<br/>Python pur indépendant"]
        PROV["Providers Registry<br/>Cache TTL • Rate limit • Dédup"]
    end

    subgraph Sources["🌐 Sources de données gratuites (SFW)"]
        AL["AniList GraphQL<br/>(~90 req/min)"]
        JK["Jikan / MAL v4<br/>(60 req/min)"]
        WP["Waifu.pics SFW<br/>(illustrations)"]
        MAN["Saisie manuelle"]
    end

    subgraph DB["🗄️ Base centrale (schéma SQL prêt)"]
        SUPA["Supabase PostgreSQL<br/>+ pgvector + RLS"]
    end

    AND -->|"Auth & Sync privée"| FAUTH
    AND -->|"Temps réel isolé par uid"| FS
    AND -->|"Lecture directe HTTPS"| AL
    AND -->|"Lecture directe HTTPS"| JK
    AND -->|"Images SFW (Coil)"| WP

    AND -.->|"Option centralisée"| API
    WEB -.-> API
    BOT --> API

    API --> ENG
    API --> PROV
    API --> SUPA
    PROV --> AL
    PROV --> JK
    PROV --> WP
    PROV --> MAN
```

---

## 🧠 Pipeline du moteur de recommandation

Formule initiale pondérée (score normalisé de `0` à `100`) :

$$S = 0{,}35 \cdot C + 0{,}20 \cdot E + 0{,}30 \cdot P + 0{,}15 \cdot D$$

| Composante | Rôle |
| :---: | :--- |
| **C** (`35 %`) | Similarité pondérée des caractéristiques connues (Jaccard / cosinus / catégories normalisées) |
| **E** (`20 %`) | Similarité sémantique via embeddings TF-IDF versionnés (prêt pour Sentence Transformers / `pgvector`) |
| **P** (`30 %`) | Correspondance avec le profil utilisateur appris et ses clusters multi-goûts |
| **D** (`15 %`) | Potentiel de découverte (nouveaux univers, archétypes et combinaisons rares) |

```mermaid
flowchart LR
    A["Catalogue &<br/>Traits normalisés"] --> B["Filtrage anti-doublons<br/>(favoris, refus, session)"]
    B --> C["Scoring hybride<br/>0.35C + 0.20E + 0.30P + 0.15D"]
    C --> D["Seuil dynamique<br/>adapté au profil & volume"]
    D --> E["Exploration 40 / 35 / 25<br/>Directes • Voisines • Libres"]
    E --> F["Diversification MMR<br/>variété univers & archétypes"]
    F --> G["Confiance séparée +<br/>Explications vérifiables"]
```

### Répartition initiale d'une session (`20` suggestions)

```mermaid
pie showData
    title Allocation Exploration vs Exploitation (§11)
    "Similarités directes" : 40
    "Découvertes voisines" : 35
    "Exploration libre" : 25
```

### Pondération initiale des 6 groupes de caractéristiques (§7.1)

| Groupe | Poids par défaut | Personnalisable par utilisateur |
| :--- | :---: | :---: |
| Personnalité | `25 %` | ✅ Slider + Firestore / API |
| Apparence & style | `20 %` | ✅ Slider + Firestore / API |
| Archétype | `20 %` | ✅ Slider + Firestore / API |
| Comportement & capacités | `15 %` | ✅ Slider + Firestore / API |
| Univers & ambiance | `10 %` | ✅ Slider + Firestore / API |
| Rôle narratif | `10 %` | ✅ Slider + Firestore / API |

---

## 🌐 APIs gratuites intégrées

Toutes les sources ci-dessous sont **gratuites, sans clé API** et disponibles à la fois dans `providers/adapters/` (Python) et directement dans l'application Android (`PublicCharacterApis.kt`).

| Source | Endpoint | Usage | Quotas prudents configurés | Mode contenu |
| :--- | :--- | :--- | :---: | :---: |
| **AniList GraphQL** | `https://graphql.anilist.co` | Source principale (fiches, noms, descriptions, images, univers) | `80 req/min` + cache TTL | Catalogues publics |
| **Jikan / MAL v4** | `https://api.jikan.moe/v4` | Source secondaire (top & recherche personnages, lecture seule) | `50 req/min` + cache TTL | Catalogues publics |
| **Waifu.pics** | `https://api.waifu.pics/sfw/{cat}` | Illustrations aléatoires & galerie par catégorie | `30 req/min` + liste blanche | **SFW uniquement** |
| **Saisie manuelle** | Adaptateur local | Ajouts contrôlés et fiches de test | `600 req/min` | Contrôlé |

> [!WARNING]
> **Note de transparence (§12.2)** : `waifu.pics` ne fournit aucune métadonnée de traits — aucune caractéristique n'est donc inventée pour alimenter le moteur de recommandation. L'ancienne API publique `waifu.im` étant définitivement fermée, elle n'est pas intégrée.

---

## 📱 Application Android (`Waifu Engine`)

- **Authentification** : Google Sign-In natif via Jetpack **Credential Manager** (auto-connexion silencieuse + bouton interactif).
- **Synchronisation cloud privée (Firebase Firestore)** : préférences, thèmes, densité, animations, URL serveur, pondérations des 6 groupes, favoris, notes 1–10, avis (`like` / `neutral` / `dislike` / `not_interested`) et historique des sessions.
- **Découverte & Catalogue multi-sources** : puces de sélection rapide **AniList**, **Jikan / MAL**, **Waifu.pics SFW** et **FastAPI `/api/v1/`**, fiches illustrées avec **Coil**, dialogue de détails avec statuts de traits.
- **Personnalisation visuelle (§15.2)** : 6 thèmes (`Auto`, `Sombre`, `Clair`, `Coloré`, `Cyberpunk`, `Néon`), 3 densités (`Compacte`, `Confortable`, `Spacieuse`) et toggle d'animations.
- **Design adaptatif** : `NavigationBar` sur téléphone, `NavigationRail` sur écrans larges (`>= 600.dp`), mode *edge-to-edge*.

> [!NOTE]
> **Sécurité des jetons** : le jeton JWT Supabase saisi pour le backend FastAPI est conservé **uniquement en mémoire** et n'est jamais écrit dans Firestore ni dans le code source.

---

## 📊 État du projet

| Composant | Statut | Vérification |
| :--- | :---: | :--- |
| 🧠 Moteur indépendant (`recommendation_engine/`) | ✅ Opérationnel | `10/10` tests unitaires Python |
| 🔌 Couche `providers/` (AniList, Jikan, Waifu.pics SFW, Manuel) | ✅ Opérationnel | `7/7` tests unitaires Python (transports simulés) |
| ⚙️ Backend FastAPI (`backend/app/`) | 🟡 Services prêts | `5/5` tests d'isolation/sécurité ; routes HTTP en attente de Supabase en direct |
| 🤖 Client Bot Discord (`discord_bot/bot.py`) | 🟡 Client API prêt | `2/2` tests unitaires (aucun déploiement Discord actif) |
| 🗄️ Schéma Supabase SQL + `pgvector` + RLS (`database/`) | 🟡 Écrit | Non exécuté contre une instance Supabase distante |
| 📱 Application Android (`app/`) | ✅ Compilée | `compile_applet` OK • `6/6` tests JVM • appels API live à tester sur appareil |
| 🔥 Firebase Firestore + Règles de sécurité | ✅ Déployé | `7/7` suites de tests sur émulateur + règles déployées sur `api-avec-chatgpt` |
| 🌍 Client Web (`frontend/`) | ⏳ À venir | Cadre documenté pour la Phase 7 |

---

## 📂 Structure du dépôt

```text
waifu-recommendation-engine/
├── app/                     # Code source Android (Kotlin / Jetpack Compose / Firebase / Coil)
├── artifacts/
│   └── apk/                 # APK livrables générés (non versionnés)
├── backend/                 # API FastAPI versionnée /api/v1/, services, middlewares & tests
├── recommendation_engine/   # Moteur pur Python (similarité, embeddings, MMR, seuil, métriques)
├── providers/               # Adaptateurs AniList, Jikan, Waifu.pics SFW, Manuel, cache & rate limit
├── database/                # Schéma SQL PostgreSQL + pgvector, migrations & politiques RLS
├── discord_bot/             # Client Discord consommant /api/v1/ (8 commandes + /link)
├── frontend/                # Cadre réservé au futur client Web (Phase 7)
├── scripts/                 # Utilitaires CLI (setup, validation, embeddings, évaluation)
├── docs/                    # Guides techniques & ADRs (docs/decisions/)
├── .github/                 # Issue templates, PR template, CODEOWNERS, dependabot & workflows CI
├── firebase-blueprint.json  # Schéma documentaire des collections Firestore
├── firestore.rules          # Règles de sécurité zéro-trust Firestore
├── firestore.test.js        # Tests automatisés des règles sur émulateur (port 8085)
├── CHANGELOG.md             # Historique des versions (Keep a Changelog)
└── pyproject.toml           # Configuration Python et dépendances
```

Le code source Android reste dans `app/`. Les sorties de compilation Gradle restent dans `app/build/` (ignoré par Git) ; l'APK prêt à télécharger est rangé à part dans `artifacts/apk/` par le workflow GitHub Actions. Aucun binaire APK n'est commité avec les sources.

---

## 🚀 Démarrage rapide

### 1. Exécuter les tests Python (sans dépendance externe obligatoire)

```bash
python3 -m unittest discover -s recommendation_engine/tests -v
python3 -m unittest discover -s providers/tests -v
python3 -m unittest discover -s backend/tests -v
python3 -m unittest discover -s discord_bot/tests -v
```

### 2. Lancer le backend FastAPI en local

```bash
cp .env.example .env
# Renseignez vos variables Supabase / sécurité dans .env (jamais dans Git)
python3 -m venv .venv
source .venv/bin/activate
pip install -e ".[dev]"
uvicorn backend.app.main:app --reload
```

La documentation interactive OpenAPI/Swagger est disponible sur `http://localhost:8000/docs`.

### 3. Tester les règles Firestore (émulateur local port `8085`)

```bash
firebase emulators:start --only firestore --project demo-no-project
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

### 4. Tester et compiler le client Android

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

L'APK local est généré dans `app/build/outputs/apk/debug/app-debug.apk`. Le workflow GitHub Actions le publie séparément comme artifact téléchargeable `waifu-engine-debug-apk` ; les APK ne sont pas ajoutés au dépôt.

> [!TIP]
> Dans l'application Android, l'onglet **Catalogue** fonctionne immédiatement grâce aux APIs gratuites **AniList**, **Jikan / MAL** et **Waifu.pics SFW**. Pour brancher votre serveur FastAPI local depuis l'émulateur Android, saisissez `http://10.0.2.2:8000` dans l'onglet **Profil**.

---

## 🔒 Sécurité & Confidentialité

- **Zéro secret dans le dépôt** : `.env.example` ne contient que des clés d'exemple commentées.
- **Isolation stricte par utilisateur** : règles Firestore vérifiant `request.auth.uid == userId`, schémas validés sur chaque `create` et `update`, champs `userId`/`createdAt` immuables, horodatages serveur `<= request.time`.
- **Aucune authentification anonyme** : l'application Android exige une session Google Sign-In vérifiée via Jetpack Credential Manager.
- **Politique de divulgation** : consultez [`SECURITY.md`](SECURITY.md) pour signaler une vulnérabilité de façon privée.

---

## 📚 Documentation

| Guide | Contenu |
| :--- | :--- |
| [📐 Architecture](docs/ARCHITECTURE.md) | Séparation des couches et flux de données |
| [🔌 API FastAPI](docs/API.md) | Endpoints `/api/v1/`, schémas et erreurs HTTP |
| [🗄️ Base de données](docs/DATABASE.md) | Modèle PostgreSQL, `pgvector` et politiques RLS |
| [🧮 Algorithme](docs/ALGORITHM.md) | Formules, gestion des inconnus, MMR et seuil dynamique |
| [💻 Développement](docs/DEVELOPMENT.md) | Installation, conventions et workflow Git |
| [🧪 Tests & qualité](docs/TESTING.md) | Stratégie de tests unitaires, sécurité et règles |
| [🚢 Déploiement](docs/DEPLOYMENT.md) | Docker, variables d'environnement et mise en ligne |
| [🗺️ Feuille de route](docs/ROADMAP.md) | Progression par phases (`Phase 0` → `Phase 9`) |
| [📝 Décisions (ADR)](docs/decisions/) | Historique des choix d'architecture (`ADR-000` à `ADR-004`) |
| [🤝 Contribuer](CONTRIBUTING.md) | Branches, commits, PRs et règles communautaires |
| [🛡️ Sécurité](SECURITY.md) | Signalement privé et bonnes pratiques |
| [📜 Changelog](CHANGELOG.md) | Historique détaillé des versions |

---

<div align="center">

<sub>Construit avec soin sous licence <a href="LICENSE">MIT</a> • Aucune donnée fictive • Conçu pour évoluer vers Web, Android et Discord</sub>

</div>
