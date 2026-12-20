# APK générés

Les APK compilés sont des livrables, pas du code source, et ne sont pas suivis par Git.

- En local : `./gradlew :app:assembleDebug` génère `app/build/outputs/apk/debug/app-debug.apk`.
- Sur GitHub : le workflow Android publie l'APK Debug sous l'artifact téléchargeable `waifu-engine-debug-apk`.

Le workflow place temporairement une copie dans ce dossier avant de la publier.
