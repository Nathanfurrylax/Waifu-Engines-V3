# ADR-001 : Architecture monorepo et moteur indépendant

- **Statut** : Accepté
- **Date** : 2026-12-20

## Contexte
Le projet cible trois clients (Web, Android, Discord) reposant sur un seul algorithme de recommandation, et l'environnement initial Google AI Studio héberge un projet Android Gradle.

## Problème
Comment garantir une source de vérité algorithmique unique sans bloquer le développement dans cet environnement ni dupliquer la logique ?

## Options étudiées
1. Dupliquer le moteur en Kotlin / TypeScript / Python.
2. Monorepo avec `recommendation_engine/` en Python pur, backend FastAPI `/api/v1/`, schémas `database/`, et client Android `app/` consommant exclusivement `/api/v1/`.

## Décision retenue
Option 2. Les fichiers de gouvernance GitHub standards (`README.md`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, `CHANGELOG.md`, `LICENSE`) sont placés à la racine et la documentation technique dans `docs/`.

## Justification
Élimine la dérive entre clients, permet de tester le moteur immédiatement avec Python 3.11 standard, et conserve la compilation du client Android natif.

## Conséquences
L'API `/api/v1/` doit rester stable et versionnée. Le backend FastAPI et Supabase doivent être déployés séparément du client Android.

## Alternatives rejetées
La duplication par plateforme viole le principe fondamental §1.2.3 du cahier des charges.
