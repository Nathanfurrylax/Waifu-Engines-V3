# Procédures de test

## Suites de tests
1. **Moteur indépendant** (`recommendation_engine/tests/`) : similarités, données inconnues, scores/confiance, apprentissage idempotent, clustering, seuil dynamique, exploration 40/35/25, MMR, anti-doublons, explications, métriques.
2. **Providers** (`providers/tests/`) : contrat `CharacterProvider`, cache, rate limiter, validation, normalisation, déduplication, adaptateur manuel.
3. **Intégration & sécurité backend** (`backend/tests/`) : à exécuter avec une base de test Supabase / PostgreSQL (isolation utilisateur A vs B, rejet JWT invalide, validation entrées).
4. **Client Android** (`app/src/test/`) : compilation Gradle et tests unitaires JVM.

## Commandes
```bash
# Exécutables dès Python 3.11 standard :
python3 -m unittest discover -s recommendation_engine/tests -v
python3 -m unittest discover -s providers/tests -v

# Après installation .[dev] :
pytest --cov=recommendation_engine --cov=providers --cov=backend
```

Ne déclarez jamais un test réussi sans l'avoir réellement exécuté.
