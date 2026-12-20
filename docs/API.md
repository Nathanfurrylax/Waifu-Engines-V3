# Documentation API (`/api/v1/`)

Toutes les routes exposent et valident des schémas Pydantic et sont documentées automatiquement dans OpenAPI (`/docs`, `/redoc`).

## Endpoints de référence

| Méthode | Route | Auth | Rôle |
|---|---|---|---|
| `GET` | `/api/v1/health` | Non | Vérification de disponibilité |
| `GET` | `/api/v1/ready` | Non | État de préparation du service |
| `GET` | `/api/v1/auth/me` | JWT | Profil courant et rôle |
| `DELETE` | `/api/v1/auth/me` | JWT | Suppression de compte et données privées (RGPD) |
| `POST` | `/api/v1/auth/discord/link-code` | JWT | Génère un code d'appairage Discord temporaire |
| `GET` | `/api/v1/characters` | Optionnel | Liste / recherche paginée du catalogue |
| `GET` | `/api/v1/characters/{id}` | Optionnel | Fiche détaillée et traits normalisés |
| `POST` | `/api/v1/characters/compare` | Optionnel | Comparaison multi-fiches sans pénalité des inconnus |
| `GET` | `/api/v1/favorites` | JWT | Collection personnelle de favoris |
| `POST` | `/api/v1/favorites/{id}` | JWT | Ajouter un favori |
| `DELETE` | `/api/v1/favorites/{id}` | JWT | Retirer un favori |
| `GET` | `/api/v1/ratings` | JWT | Notes (1–10) de l'utilisateur |
| `POST` | `/api/v1/ratings/{id}` | JWT | Créer une note |
| `PUT` | `/api/v1/ratings/{id}` | JWT | Mettre à jour une note |
| `DELETE` | `/api/v1/ratings/{id}` | JWT | Supprimer une note |
| `GET` | `/api/v1/feedback` | JWT | Appréciations de l'utilisateur |
| `POST` | `/api/v1/feedback/{id}` | JWT | Enregistrer un avis (`like`/`neutral`/`dislike`/`not_interested`) |
| `DELETE` | `/api/v1/feedback/{id}` | JWT | Retirer un avis |
| `GET` | `/api/v1/recommendations` | JWT | Obtenir les recommandations actives |
| `POST` | `/api/v1/recommendations/refresh` | JWT | Recalculer les recommandations |
| `GET` | `/api/v1/recommendations/{id}/explanation` | JWT | Explication détaillée vérifiable |
| `GET` | `/api/v1/recommendations/history` | JWT | Historique des sessions |
| `GET` | `/api/v1/preferences/profile` | JWT | Profil appris, maturité, clusters |
| `PUT` | `/api/v1/preferences/weights` | JWT | Modifier les poids manuels |
| `GET` | `/api/v1/settings` | JWT | Paramètres UI / thème / densité |
| `PUT` | `/api/v1/settings` | JWT | Mettre à jour les paramètres |
| `POST` | `/api/v1/reports` | JWT | Signaler une fiche erronée |
| `GET` | `/api/v1/admin/providers` | Admin | État des fournisseurs |
| `GET` | `/api/v1/admin/reports` | Modérateur/Admin | Modération des signalements |
| `GET` | `/api/v1/admin/metrics` | Admin | Indicateurs qualité moteur |

## Exemple de réponse recommandation

```json
{
  "character_id": "00000000-0000-0000-0000-000000000001",
  "slug": "exemple-personnage",
  "compatibility": 86.4,
  "confidence": 62.5,
  "is_estimated": true,
  "category": "neighbor_discovery",
  "reasons": [
    { "trait": "personality", "similarity": 0.91, "detail": "Traits concordants" }
  ],
  "unknown_traits_ignored": ["appearance.hair_color"],
  "model_version": "0.1.0",
  "embedding_version": "tfidf-v1.0.0"
}
```
