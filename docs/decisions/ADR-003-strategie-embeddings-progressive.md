# ADR-003 : Stratégie progressive d'embeddings et de ML

- **Statut** : Accepté
- **Date** : 2026-12-20

## Contexte
Le cahier des charges interdit d'imposer des services payants (§1.2.14) tout en prévoyant `Sentence Transformers` et `LightGBM` à maturité.

## Problème
Comment démarrer léger et gratuit sans fermer la porte aux embeddings neuronaux ?

## Options étudiées
1. Imposer PyTorch + Sentence Transformers dès le premier jour.
2. Définir une interface d'embeddings versionnée avec un backend **TF-IDF pur Python** par défaut et des extras optionnels (`[ml]`, `[ml-advanced]`) pour `scikit-learn`, `Sentence Transformers` et `LightGBM`.

## Décision retenue
Option 2.

## Justification
Zéro surcoût serveur au démarrage, tests ultra-rapides, reconstruction versionnée prête pour tout changement de modèle ultérieur.

## Conséquences
La qualité sémantique initiale est lexicale (TF-IDF) avant l'activation d'un modèle neuronal validé.

## Alternatives rejetées
PyTorch obligatoire dès la Phase 1 alourdirait l'image Docker de plusieurs Go et compromettrait l'hébergement gratuit.
