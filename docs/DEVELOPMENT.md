# Environnement de développement

## Prérequis
- Python 3.11+
- (Optionnel) Docker & Docker Compose
- (Optionnel) Projet Supabase (PostgreSQL + `pgvector`)
- (Pour le client Android) JDK 11+ & Android SDK via Android Studio / AI Studio

## Installation backend
```bash
cp .env.example .env
python3 -m venv .venv
source .venv/bin/activate
pip install -e ".[dev]"
```

## Lancer les tests du moteur sans installation externe
```bash
python3 -m unittest discover -s recommendation_engine/tests -v
python3 -m unittest discover -s providers/tests -v
```

## Vérifier le code
```bash
python3 -m py_compile recommendation_engine/*.py providers/*.py backend/app/main.py
ruff check .
mypy recommendation_engine providers backend/app
```
