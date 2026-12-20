# Feuille de route

| Phase | Statut | Version | Livrable principal |
|---|---|---|---|
| **Phase 0 — Audit et préparation** | Fait | — | Analyse complète, ADR-000 à ADR-004 |
| **Phase 1 — Fondations** | Écrit (CI & Supabase à connecter) | `0.1.0` | Structure, docs, `.github/`, SQL + RLS, FastAPI |
| **Phase 2 — Catalogue & Providers** | Noyau testé | `0.2.0` | Taxonomie, `CharacterProvider`, adaptateur manuel |
| **Phase 3 — Comptes & interactions** | Schéma + routes écrits | `0.3.0` | Auth JWT, RLS, favoris, notes, feedback, historique |
| **Phase 4 — Moteur de similarité** | Noyau testé | `0.4.0` | Similarité sans pénalité des inconnus, TF-IDF, confiance, explications |
| **Phase 5 — Machine Learning** | Base modulaire testée | `0.5.0` | Apprentissage incrémental, multi-profils, hook LightGBM |
| **Phase 6 — Exploration** | Noyau testé | `0.6.0` | Seuil dynamique, 40/35/25, MMR, anti-doublons, métriques |
| **Phase 7 — Web & Discord** | Cadre documenté | `0.8.0` | Client Web (12 pages) et bot Discord |
| **Phase 8 — Android** | Squelette client compilé | `0.9.0` | App Kotlin/Compose connectée à `/api/v1/` |
| **Phase 9 — Stabilisation** | À venir | `1.0.0` | Audit sécurité live, perf, tests d'intégration DB, release |
