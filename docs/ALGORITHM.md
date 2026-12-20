# Algorithme de recommandation

## 1. Taxonomie & gestion des informations manquantes
Chaque trait porte : `category`, `value`, `status` (`confirmed`, `estimated`, `unknown`, `absent`, `contradictory`), `intensity` (`0..1`), `confidence` (`0..1`), `source`.

Règle absolue : si une caractéristique est `unknown` ou `absent` sur l'un des deux éléments comparés, elle est **exclue** du calcul de similarité (aucune pénalité). Elle réduit uniquement l'indice de **confiance**.

## 2. Rattachement des 10 catégories vers les 6 groupes initiaux

| Groupe de poids | Poids initial | Catégories rattachées |
|---|---|---|
| Personnalité | 25 % | `personality`, `temperament` |
| Apparence et style | 20 % | `appearance`, `style` |
| Archétype | 20 % | `archetype` |
| Comportement | 15 % | `relational`, `abilities` |
| Univers et ambiance | 10 % | `universe`, `species` |
| Rôle narratif | 10 % | `role` |

Les poids sont personnalisables par utilisateur et renormalisés sur les groupes effectivement renseignés.

## 3. Formule de compatibilité
$$S = 100 \times (0{,}35\,C + 0{,}20\,E + 0{,}30\,P + 0{,}15\,D)$$

- $C$ : similarité structurelle pondérée / Jaccard / cosinus (`similarity.py`).
- $E$ : similarité sémantique via embeddings versionnés (`embeddings.py`, TF-IDF par défaut).
- $P$ : adéquation au profil appris / clusters multi-profils (`preference_learning.py`, `clustering.py`).
- $D$ : potentiel de découverte (`exploration.py`).

## 4. Confiance (distincte de la compatibilité)
Score séparé `[0, 100]` calculé à partir de la complétude des fiches, du nombre d'interactions utilisateur et de l'absence de contradictions. Toutes les réponses portent `is_estimated: true`.

## 5. Seuil dynamique, exploration & MMR
- **Seuil dynamique** (`dynamic_threshold.py`) : dépend des quantiles des candidats et du nombre d'interactions, avec assouplissement progressif pour éviter toute liste vide.
- **Allocation initiale** : 40 % `direct_similarity`, 35 % `neighbor_discovery`, 25 % `free_exploration`.
- **MMR** (`diversification.py`) : équilibre pertinence et diversité inter-fiches (archétypes, univers, traits).
- **Anti-doublons** (`deduplication.py`) : exclut favoris, refus explicites (`dislike`, `not_interested`), doublons de fiches et de session.

## 6. Métriques suivies (`evaluation.py`)
`Precision@K`, `Recall@K`, `NDCG@K`, `Diversity@K`, `Coverage`, `Novelty`, `Feedback Rate` calculés séparément par catégorie d'exploration.
