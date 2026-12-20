# Déploiement

Aucun déploiement en production n'est déclenché automatiquement par la CI sans configuration et validation explicites.

## 1. Base de données Supabase (gratuit)
1. Créez un projet Supabase (offre gratuite : 500 Mo PostgreSQL, `pgvector` inclus).
2. Exécutez `database/migrations/001_initial_schema.sql`.
3. Exécutez `database/policies/001_rls_policies.sql`.
4. Vérifiez l'activation de `pgvector` et des politiques RLS.

*(Limite de l'offre gratuite Supabase : pause automatique après 7 jours sans activité, réactivable en un clic.)*

## 2. Backend FastAPI sur Render (gratuit)
Le fichier `render.yaml` à la racine configure un service Docker gratuit (`plan: free`, région `frankfurt`, santé `/api/v1/health`, `autoDeploy: false`).

1. Poussez ce dépôt sur GitHub.
2. Sur [Render](https://render.com), cliquez sur **New → Blueprint** et sélectionnez le dépôt.
3. Renseignez les variables demandées (`sync: false`) dans le tableau de bord Render :
   - `SUPABASE_URL`
   - `SUPABASE_ANON_KEY`
   - `SUPABASE_SERVICE_ROLE_KEY`
   - `SUPABASE_JWT_SECRET`
   - `DATABASE_URL`
   - `CORS_ALLOWED_ORIGINS`
   - `DISCORD_BOT_SERVICE_TOKEN` *(optionnel si le bot Discord n'est pas déployé)*
4. Lancez le déploiement puis vérifiez `https://<votre-service>.onrender.com/api/v1/health`.
5. Dans l'onglet **Profil** de l'application Android, renseignez `https://<votre-service>.onrender.com/api/v1/`.

*(Limite de l'offre gratuite Render : mise en veille après 15 min d'inactivité, ~60–90 s de réveil sur la première requête.)*

## Exécution Docker en local
```bash
docker build -t waifu-recommendation-engine:0.3.0 .
docker run --rm -p 8000:8000 --env-file .env waifu-recommendation-engine:0.3.0
```

## 3. Générer l'APK Android gratuitement via GitHub Actions
Le workflow `.github/workflows/android-apk.yml` compile `app-debug.apk` et exécute `:app:testDebugUnitTest` gratuitement sur GitHub Actions.

1. Poussez le dépôt sur GitHub.
2. Ouvrez l'onglet **Actions → Android APK → Run workflow** (il se lance aussi automatiquement lors d'un `push` sur `main`/`develop` modifiant `app/` ou `gradle/`).
3. Une fois terminé, téléchargez l'artifact **`waifu-engine-debug-apk`** (conservé 30 jours), décompressez-le et installez `app-debug.apk` sur votre téléphone Android.
4. *(Optionnel recommandé)* : pour la connexion Google Sign-In, le workflow restaure automatiquement le keystore debug via le secret GitHub `ANDROID_DEBUG_KEYSTORE_BASE64` (ou le fichier `debug.keystore.base64` du dépôt) afin de conserver l'empreinte SHA-1 enregistrée dans Firebase.

## Variables d'environnement obligatoires
Configurez `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `SUPABASE_SERVICE_ROLE_KEY`, `SUPABASE_JWT_SECRET`, `DATABASE_URL` et `CORS_ALLOWED_ORIGINS` uniquement via votre gestionnaire de secrets d'hébergement (ne commitez jamais `.env`).
