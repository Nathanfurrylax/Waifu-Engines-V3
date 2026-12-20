# ADR-002 : Taxonomie des traits, correspondance de poids et données manquantes

- **Statut** : Accepté
- **Date** : 2026-12-20

## Contexte
La section 6.2 définit 10 catégories de traits, la section 7.1 définit 6 groupes de poids initiaux, et la section 6.4 impose qu'une donnée inconnue ne soit jamais traitée comme une différence.

## Problème
Comment concilier les 10 catégories avec les 6 groupes tout en empêchant toute pénalité sur les données manquantes ?

## Options étudiées
1. Imputer les valeurs manquantes à 0 ou à la moyenne.
2. Exclure les dimensions `unknown`/`absent` du numérateur et du dénominateur de similarité, réduire l'indice de confiance séparé, et mapper explicitement les 10 catégories vers les 6 groupes de poids.

## Décision retenue
Option 2. Correspondance : `personality`+`temperament` → Personnalité (25 %), `appearance`+`style` → Apparence & style (20 %), `archetype` → Archétype (20 %), `relational`+`abilities` → Comportement (15 %), `universe`+`species` → Univers & ambiance (10 %), `role` → Rôle narratif (10 %).

## Justification
Garantit l'exactitude mathématique, la transparence envers l'utilisateur et l'évolutivité des poids.

## Conséquences
Les scores sont toujours accompagnés d'un indicateur de confiance et du drapeau `is_estimated: true`.

## Alternatives rejetées
L'imputation à 0 fausse les comparaisons de fiches incomplètes et viole §6.4.
