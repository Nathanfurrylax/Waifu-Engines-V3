"""Diagnostic de l'environnement local Waifu Recommendation Engine."""

from __future__ import annotations

import pathlib
import sys


def main() -> int:
    print(f"Python : {sys.version.split()[0]}")
    if sys.version_info < (3, 11):
        print("ERREUR : Python 3.11+ est requis.", file=sys.stderr)
        return 1

    required = [
        "pyproject.toml",
        ".env.example",
        "database/migrations/001_initial_schema.sql",
        "database/policies/001_rls_policies.sql",
        "recommendation_engine/engine.py",
        "providers/base.py",
        "backend/app/main.py",
    ]
    missing = [p for p in required if not pathlib.Path(p).exists()]
    if missing:
        print("Fichiers manquants : " + ", ".join(missing), file=sys.stderr)
        return 1

    env_exists = pathlib.Path(".env").exists()
    print(
        f"Fichier .env local : {'présent' if env_exists else 'absent (copiez .env.example vers .env)'}"
    )
    print("Diagnostic local réussi.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
