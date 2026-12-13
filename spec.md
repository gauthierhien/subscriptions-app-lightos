# Subscriptions pour LightOS : spec v1

Tool Light Phone III, version minimaliste de l'app iOS Subscriptions (`~/Projects/subscriptions-app`). Une seule promesse : voir ses abonnements actifs, ce qu'ils coûtent, et quand tombe le prochain prélèvement. Interface en anglais (US), seule langue de LightOS. Id `com.gauthierhien.subscriptions`, libellé « Subscriptions ».

Cible : v1 acceptée sur la Tool Library avant le 19 décembre 2026 (dev simulateur du 14 au 16, test LP3, soumission le 18).

## 1. Périmètre

Dans la v1 :

- Liste des abonnements actifs, triée par prochaine échéance (défaut), par coût annuel ou par ordre alphabétique. Le tri choisi est mémorisé.
- Coût total mensuel et annuel en tête de liste, dans la devise d'affichage.
- Bouton « + » pour ajouter, tap sur une ligne pour la vue détail, EDIT depuis le détail, suppression depuis l'édition (avec confirmation).
- Devises : chaque abonnement garde sa devise, les totaux sont convertis (voir section 4).

Hors v1 (retiré par rapport à iOS) : graphiques, synthèses, catégories, modèles d'abonnements, abonnements similaires, logos et couleurs, statut « à résilier » et archives, plateformes, pays d'origine, moyen de paiement, notifications, widget, synchronisation iCloud.

## 2. Modèle de données

Un abonnement (`Subscription`) :

| Champ | Type | Règle |
|---|---|---|
| `id` | UUID (texte) | Généré à la création. |
| `name` | texte | Obligatoire, espaces de bord retirés. |
| `amount` | décimal (texte, jamais `Double`) | Montant d'une période, dans `currency`. Strictement positif. |
| `currency` | code ISO 4217 | Défaut : devise du dernier abonnement saisi, sinon la devise d'affichage. |
| `intervalUnit` | `day`, `week`, `month`, `year` | Unité de la période (iOS : `frequencyRaw`). |
| `intervalCount` | entier ≥ 1 | Tous les N unités (iOS ADR-069). Lu avec un minimum de 1. |
| `firstBillingDate` | date locale (`yyyy-MM-dd`) | Premier prélèvement. Le formulaire demande « Next payment » et l'enregistre ici (voir 3). |
| `notes` | texte ou null | Facultatif. |
| `createdAt` | instant | Départage les tris. |

Réglages (`settings.json`) : `displayCurrency` (défaut USD, décidé le 2026-12-13), `sort` (`nextDue` défaut, `annualCost`, `name`).

Stockage : `files/shared/subscriptions/subscriptions.json` et `settings.json` via `LightFileShare.writeBytes` (écriture atomique), visibles et sauvegardés par le Tool Manager. Un fichier illisible est renommé `.bad` et la liste repart vide, comme Babylog. Le format porte un champ `version: 1`.

## 3. Règles de calcul (portées de l'app iOS)

- **Occurrence n** = `firstBillingDate + n × intervalCount unités`, calculée depuis la première date en un seul ajout, jamais en chaînant (ADR-035). `java.time` borne la fin de mois : un 31 janvier mensuel tombe le 28 ou 29 février puis le 31 mars.
- **Prochaine échéance** = la plus petite occurrence dont le jour est ≥ aujourd'hui (aujourd'hui compte comme à venir). Affichée « Today », « Tomorrow », puis « Dec 15 » (avec l'année si ce n'est pas l'année en cours).
- **Saisie « Next payment »** : le formulaire montre la prochaine échéance. À l'enregistrement, cette date devient `firstBillingDate` ; l'historique avant elle n'a pas d'usage en v1 (pas de « total payé »).
- **Lissage** (ADR-014) : jours par période = 1, 7, 365,25 ÷ 12, 365,25 (× `intervalCount`). Mensuel = montant × 365,25 ÷ jours ÷ 12 ; annuel = montant × 365,25 ÷ jours. `BigDecimal` partout, arrondi à l'affichage seulement (demi vers le haut, 2 décimales, ou 0 pour les devises sans décimale comme JPY).

## 4. Devises (approche iOS, ADR-011 et ADR-026)

- Taux de référence BCE (`eurofxref-daily.xml`), conversions croisées via l'EUR. Un instantané est embarqué dans l'APK : le tool fonctionne hors ligne dès le premier lancement.
- Rafraîchissement : au plus une fois par jour calendaire, à l'ouverture, si le réseau est disponible (permission `INTERNET`, une seule requête vers ecb.europa.eu, sans aucune donnée utilisateur). Échec silencieux, on garde les derniers taux. Date des taux visible dans Settings (bouton UPDATE RATES). Le dernier fichier téléchargé est un cache privé du tool (`files/rates/`), hors du dossier Tool Manager. Décidé le 2026-12-13 : rafraîchissement quotidien retenu, avec l'instantané embarqué en repli.
- Chaque ligne montre le montant **natif** de l'abonnement. Seuls les totaux, le tri par coût annuel et les équivalents du détail sont convertis.
- Devise sans taux BCE : l'abonnement s'affiche normalement mais est exclu des totaux, avec une ligne discrète « 1 subscription not included ». Jamais de taux inventé, jamais de total faux. En tri par coût annuel, ces abonnements passent en fin de liste, par nom.

## 5. Écrans

Composants natifs du SDK en priorité (`LightText`, `LightIcon`, barres et listes de l'UI kit), libellés de barre en CAPITALES, pas d'appui long, pas d'animation, molette laissée au système.

1. **List** (écran initial)
   - En-tête : `€1,234 / year` puis `€103 / month` (devise d'affichage).
   - Lignes : nom, à droite le montant natif et sa période courte (`$9.99/mo`, `€60/6 mo`, `£89/yr`), sous le nom la prochaine échéance.
   - Barre : `+` (ajout) et `SORT` (choix Next payment, Annual cost, Name), accès Settings.
   - Vide : « No subscriptions yet. » et le bouton `+`.
2. **Detail** : nom, `€9.99 every month`, prochaine échéance (date complète), équivalents mensuel et annuel convertis (ou « No exchange rate for XXX »), notes. Barre : `EDIT`.
3. **Edit / Add** : Name, Amount (pavé numérique), Currency (liste par nom, devises BCE d'abord, puis les autres sous « Not included in totals »), Every (nombre + unité), Next payment (sélecteur de date de Countdowns/Babylog), Notes. Barre : `SAVE` (inactif tant que nom ou montant invalides). En édition, `DELETE` en bas, puis écran de confirmation.
4. **Settings** : Display currency, date des taux (et refresh), About (version, lien vers le dépôt public).

## 6. Critères d'acceptation

- Un abonnement mensuel du 31 janvier affiche le 28 février (29 en année bissextile) puis le 31 mars.
- 60 EUR tous les 6 mois = 10,00 EUR/mois et 120,00 EUR/an (arrondi d'affichage).
- Un abonnement en devise sans taux BCE est listé, exclu du total, et la ligne « n not included » apparaît.
- Le tri choisi survit à la fermeture du tool.
- Les données survivent à une sauvegarde puis restauration par le Tool Manager.
- Le tool démarre et calcule ses totaux en mode avion.
