# Guide de contribution

Merci de contribuer au **Waifu Recommendation Engine** ! Ce document décrit le workflow pour proposer une amélioration, corriger un bug ou ajouter un module.

## 1. Récupérer le dépôt et installer l'environnement

```bash
git clone <URL_DU_DEPOT>
cd waifu-recommendation-engine
cp .env.example .env
python3 -m venv .venv
source .venv/bin/activate
pip install -e ".[dev]"
```

## 2. Conventions de branches

| Préfixe | Usage |
|---|---|
| `main` | Branche stable / releases uniquement |
| `develop` | Branche d'intégration continue |
| `feature/<nom-fonctionnalite>` | Nouvelle fonctionnalité |
| `fix/<nom-correction>` | Correction de bug (avec test de non-régression) |
| `docs/<nom-documentation>` | Documentation ou ADR |
| `refactor/<nom-refactorisation>` | Refactorisation sans changement de comportement |
| `test/<nom-tests>` | Ajout ou renforcement de tests |

## 3. Exécuter les tests et vérifications

```bash
python3 -m unittest discover -s recommendation_engine/tests -v
python3 -m unittest discover -s providers/tests -v
ruff check .
ruff format --check .
mypy recommendation_engine providers backend/app
```

## 4. Signaler un bug ou proposer une amélioration

Utilisez les formulaires dédiés dans `.github/ISSUE_TEMPLATE/` :
- Bug applicatif (`bug_report.yml`)
- Nouvelle fonctionnalité (`feature_request.yml`)
- Amélioration (`improvement.yml`)
- Fiche personnage erronée (`data_problem.yml`)
- Question technique (`question.yml`)

Pour une vulnérabilité de sécurité, **ne créez jamais d'issue publique** : suivez [SECURITY.md](SECURITY.md).

## 5. Ajouter un fournisseur de données (`providers/`)

1. Vérifiez au préalable : documentation officielle, conditions d'utilisation, quotas, règles de stockage, usage ML/embeddings, droits sur les images.
2. Créez un adaptateur dans `providers/adapters/` héritant de `CharacterProvider`.
3. Enregistrez-le désactivé par défaut (`is_enabled=False`) tant que la revue légale/ToS n'est pas validée.
4. Ajoutez des tests unitaires avec réponses HTTP simulées (succès, timeout, 429, données manquantes).

## 6. Ajouter un module ou prendre une décision architecturale

- Gardez `recommendation_engine/` indépendant de FastAPI et de Supabase.
- Pour toute décision technique majeure, créez un ADR dans `docs/decisions/ADR-XXX-nom-decision.md` à partir de `ADR-000-template.md`.
- Ne commitez **jamais** de clés API, tokens OAuth, ou fichiers `.env`.

## 7. Conventions de code

- Python 3.11+, typage explicite (`type hints`), docstrings claires.
- Fonctions courtes et testables, zéro duplication de logique moteur dans les clients.
- Respect strict de la règle des données manquantes : `unknown`/`absent` ≠ différence.
