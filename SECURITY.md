# Politique de sécurité

## Signaler une vulnérabilité

**N'ouvrez pas d'issue GitHub publique pour une faille de sécurité.**

Si vous découvrez une vulnérabilité (fuite de données inter-utilisateurs, contournement RLS/JWT, exposition de secret, injection, faille dans une dépendance) :

1. Utilisez l'onglet **Security → Advisories → Report a vulnerability** du dépôt GitHub privé/public (ou contactez directement le mainteneur principal via le canal privé configuré sur le dépôt).
2. Fournissez :
   - une description claire du problème et de son impact ;
   - les étapes minimales de reproduction ;
   - la version ou le commit concerné ;
   - toute piste de correction éventuelle (sans inclure de vraies clés API ni de données personnelles).
3. Nous accusons réception sous 72 h et coordonnons un correctif avant toute divulgation publique.

## Bonnes pratiques de sécurité du projet

- **Ne jamais** exposer la clé Supabase `service_role` dans le frontend Web, l'application Android ou le bot Discord.
- **Ne jamais** faire confiance à un `user_id` transmis librement par le client : l'identité est toujours extraite du JWT vérifié côté serveur.
- Activer et tester la **Row Level Security (RLS)** sur toutes les tables privées (`favorites`, `ratings`, `feedback`, `user_preferences`, `user_trait_weights`, `recommendations`, `recommendation_events`, `recommendation_sessions`, `user_external_accounts`).
- Ne jamais demander à un contributeur de partager son fichier `.env` ou ses tokens OAuth.
- Toute vulnérabilité corrigée doit s'accompagner d'un test de non-régression.

## Versions maintenues

Seule la dernière version mineure de la branche `main` (actuellement pré-1.0 : `0.x`) reçoit des correctifs de sécurité.
