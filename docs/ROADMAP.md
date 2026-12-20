# Feuille de route

| Phase | Statut | Version | Livrable principal |
|---|---|---|---|
| **Phase 0 — Audit et préparation** | Validé | — | Analyse complète, ADR-000 à ADR-004 |
| **Phase 1 — Fondations** | Écrit (CI & Supabase à connecter) | `0.1.0` | Structure, docs, `.github/`, SQL + RLS, FastAPI, middleware |
| **Phase 2 — Catalogue & Providers** | Noyau testé | `0.2.0` | Taxonomie, `CharacterProvider`, adaptateur manuel, scripts validation |
| **Phase 3 — Comptes & interactions** | Logique testée (DB live à connecter) | `0.3.0` | Services isolation A/B, favoris/notes/feedback idempotents, RGPD, Discord link |
| **Phase 4 — Moteur de similarité** | Noyau testé | `0.4.0` | Similarité sans pénalité des inconnus, TF-IDF, confiance, explications, rebuild |
| **Phase 5 — Machine Learning** | Base modulaire testée | `0.5.0` | Apprentissage incrémental, multi-profils (clustering), pénalité négative |
| **Phase 6 — Exploration** | Noyau testé | `0.6.0` | Seuil dynamique, 40/35/25, MMR, anti-doublons, métriques |
| **Phase 7 — Web & Discord** | Client bot testé, Web à venir | `0.8.0` | Client API bot Discord (`discord_bot/`), futur frontend Web |
| **Phase 8 — Android** | Compilé + tests unitaires JVM | `0.9.0` | App Kotlin/Compose, thèmes, notes 1–10, feedback neutre, détails traits |
| **Phase 9 — Stabilisation** | À venir | `1.0.0` | Déploiement Supabase/FastAPI live, audit sécurité DB, release |
