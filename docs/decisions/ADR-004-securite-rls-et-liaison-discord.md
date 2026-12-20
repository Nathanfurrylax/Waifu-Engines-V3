# ADR-004 : Sécurité RLS, vérification JWT et liaison Discord

- **Statut** : Accepté
- **Date** : 2026-12-20

## Contexte
Le système est multi-utilisateurs et interdit de faire confiance à un `user_id` fourni par le client (§13.2).

## Problème
Comment isoler strictement les données entre utilisateurs et permettre au bot Discord d'agir au nom d'un utilisateur sans usurpation ?

## Options étudiées
1. Passer `user_id` ou `discord_id` en paramètre libre.
2. Vérifier cryptographiquement le JWT Supabase côté backend, appliquer la RLS PostgreSQL (`auth.uid() = user_id`), et lier Discord via OAuth2 ou un code d'appairage temporaire à usage unique stocké haché (`user_external_accounts`).

## Décision retenue
Option 2.

## Justification
Défense en profondeur (couche API + couche base de données) et protection complète contre l'usurpation d'identité.

## Conséquences
Un utilisateur Discord devra lier son compte une seule fois avant d'utiliser `/favorites` ou `/rate`.

## Alternatives rejetées
Faire confiance à un `user_id` client est une vulnérabilité critique (IDOR).
