# Publication sur la Tool Library (Light Phone III)

Synthèse au 2026-12-12 : dépôt `light-sdk` 0.4.4 (README « Submitting Your Tool », `TOOL_GUIDELINES.md`, `docs/repo`, `docs/tool_metadata`), et retour d'expérience de Countdowns (soumis le 8 décembre, publié le 11) et Trails sur ce Mac.

## Conditions d'acceptation (TOOL_GUIDELINES.md)

- **Intentionnalité** : objectif clair, usage volontaire, rien qui pousse à revenir vérifier sans cesse, pas de flux infini. Subscriptions : une liste finie, pas de notification.
- **Vie privée** : aucune analytics, aucun suivi, aucune collecte ; tout ce qui sort de l'appareil doit être annoncé clairement. Subscriptions : seule la requête des taux BCE sort (sans donnée utilisateur), à mentionner dans la description du tool.
- **Pas de publicité.**
- **Open source** : dépôt GitHub **public** obligatoire ; Light construit et signe depuis un commit public et archive la source.
- **SDK** : construit avec le Light SDK, dernière version au moment de la soumission (vérifier `upstream` avant de soumettre). Dépendances limitées à l'allowlist du plugin, permissions à l'allowlist (`INTERNET` en fait partie).
- **Design** : suivre la philosophie LightOS (composants de l'UI kit, sobriété). Critère subjectif, Light peut faire des retours.
- **Longévité** : favoriser le local plutôt qu'Internet ; dépendances externes fiables et connues (la BCE l'est). Le tool doit fonctionner sans réseau.
- **Légal** : pas de zone grise vis-à-vis de conditions de tiers (pas de logos de marques).
- L'acceptation reste à la seule discrétion de Light.

## Contraintes techniques du build Light

- Fichiers lus par le build server : `gradle.properties` (racine, `sdkVersion`), `tool/lighttool.toml`, `tool/build.gradle.kts`, `tool/src/main/`. Le reste est ignoré, le tool est compilé contre une copie figée du SDK, hors ligne.
- `id` unique et définitif (`com.gauthierhien.subscriptions`), hors des espaces `lightphone` / `thelightphone`.
- `label` : 1 à 50 caractères (« Subscriptions »).
- `versionName` semver strict (`1.0.0`), `versionCode` strictement supérieur à la dernière version publiée.
- `serverPackage = "com.lightos"` dans le commit soumis (pas la valeur de l'émulateur).

## Démarche sur le dashboard

1. Rendre le dépôt `gauthierhien/subscriptions-app-lightos` public (accord de Gauthier requis). Retirer avant tout fichier privé (`device/`, `captures/` sont exclus de git).
2. [dashboard.thelightphone.com](https://dashboard.thelightphone.com/) : Settings → Account → Developer Account (déjà activé pour Countdowns).
3. Manage Custom Tools → Submit New Tool : URL du dépôt ; le nom de package est lu sur la branche par défaut et ne peut plus changer.
4. Ajouter au moins une image (obligatoire pour l'approbation). Countdowns a utilisé des captures 1080 × 1240 px de l'écran du LP3, rangées dans `captures/submit/`.
5. Page du tool → Submit build : ref git (tag `v1.0.0` conseillé) et court changelog. Une seule build active à la fois.
6. Attendre la build ; en cas d'erreur, « view details » puis « retry build ». En cas de succès : bouton « download apk » et une version « pending approval ».
7. Revue par l'équipe Light, retours par e-mail. Contact : tools@thelightphone.com (les rapports doivent être écrits par un humain, cf. CONTRIBUTING).
8. Publication sur [tools.thelightphone.com](https://tools.thelightphone.com/) avec des genres (Countdowns : Productivity).

## Points d'expérience (Countdowns, Trails)

- Délai observé : soumis le 8 décembre, publié le 11 (environ 3 jours). Pour une sortie avant le 19, soumettre au plus tard le 16 ou le 17 serait plus sûr que le 18.
- Le build de dev (clé SDK) et le build signé par Light partagent l'id mais pas la signature : désinstaller la version de dev du LP3 avant d'installer depuis la Tool Library (API Tool Manager, voir mémoire Countdowns).
- Après installation, quitter et relancer le Tool Manager du téléphone pour qu'il voie le dossier du tool.
- Les workflows Release et Release Preview hérités de `light-sdk` échouent faute de secrets : les désactiver (avec l'accord de Gauthier), garder PR Check.

## Checklist de soumission

- [x] SDK à jour avec `upstream` (0.4.4, vérifié le 2026-12-13), build release propre en local
- [x] `lighttool.toml` : `versionName = "1.0.0"`, `versionCode` correct, `serverPackage = "com.lightos"`
- [x] Test complet sur le LP3 (mode avion inclus), GAU-587 ; sauvegarde Tool Manager reportée à GAU-589, non bloquante
- [x] README public : description, données locales, requête BCE annoncée, licence
- [x] Captures 1080 × 1240 dans `captures/submit/`
- [ ] Dépôt public (accord Gauthier), tag `v1.0.0`
- [ ] Tool créé sur le dashboard, image ajoutée, build soumise
- [ ] Version approuvée et visible sur tools.thelightphone.com
