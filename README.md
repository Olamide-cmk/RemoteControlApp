# RemoteControl — App Android de télécommande universelle

## 📱 Compiler l'APK depuis ton téléphone uniquement (sans PC)

Le projet contient un fichier `.github/workflows/build.yml` qui demande à GitHub
de compiler l'APK automatiquement dans le cloud dès que tu envoies le code sur
un dépôt GitHub. Voici la procédure complète, faisable entièrement depuis Chrome
sur ton téléphone :

**Étape 1 — Décompresser le projet**
Télécharge le fichier `RemoteControlApp.zip` que je t'ai donné, puis extrais-le
avec ton gestionnaire de fichiers (l'appli "Fichiers"/"Files" a généralement une
option "Extraire" en appui long sur le zip).

**Étape 2 — Créer un dépôt GitHub**
Va sur github.com (connecte-toi), tape sur **"+"** en haut à droite puis
**"New repository"**. Nomme-le par exemple `remotecontrol-app`, laisse-le en
Public ou Private (les deux fonctionnent), puis **Create repository**.

**Étape 3 — Envoyer le projet**
Sur la page du dépôt tout juste créé, tape sur le lien
**"uploading an existing file"**. Tape ensuite sur **"choose your files"** — le
sélecteur de fichiers Android doit te proposer de choisir un **dossier entier**
(pas juste des fichiers un par un). Sélectionne le dossier `RemoteControlApp`
extrait à l'étape 1 en entier, pour que toute la structure de sous-dossiers
soit conservée. Valide, puis en bas de page clique sur **"Commit changes"**.

> ⚠️ Si ton navigateur ne propose que la sélection de fichiers individuels (pas
> de dossier entier), dis-le moi — il y a une méthode alternative avec une appli
> comme Termux.

**Étape 4 — Lancer et suivre le build**
Va dans l'onglet **"Actions"** du dépôt. Un build nommé **"Build APK"** doit
démarrer automatiquement (ou tape dessus puis **"Run workflow"** s'il n'a pas
démarré seul). Compte environ 5 à 10 minutes.

**Étape 5 — Télécharger l'APK**
Une fois le build terminé (coche verte ✅), tape dessus, puis descends jusqu'à
la section **"Artifacts"** et télécharge **"RemoteControlApp-debug-apk"**
(ça télécharge un .zip contenant l'APK — extrais-le comme à l'étape 1).

**Étape 6 — Installer l'APK sur ton téléphone**
Tape sur le fichier `app-debug.apk` extrait. Android va probablement te demander
d'autoriser "l'installation d'applications inconnues" pour l'appli que tu utilises
(Chrome ou ton gestionnaire de fichiers) — accepte, puis installe normalement.

C'est un APK **de debug**, donc parfait pour tester chez toi, mais pas signé pour
le Play Store (ça viendra plus tard, voir plus bas).

---

## 🆕 Dernières améliorations

- **Bouton égaliseur 🎚️** dans l'écran Bluetooth : applique un préréglage
  (Rock, Pop, Jazz, Bass Boost, etc. — noms exacts selon le téléphone) à tout
  le son sortant du téléphone. ⚠️ Ne remplace PAS une commande envoyée à
  l'enceinte (le Bluetooth standard ne le permet pas) — l'app modifie le son
  côté téléphone avant qu'il parte en Bluetooth. Pas garanti sur 100% des
  téléphones (certains fabricants comme Samsung restreignent ce type d'effet
  global).

- **Favoris Bluetooth** : chaque appareil de la liste a maintenant une étoile
  ⭐ à toucher pour le marquer en favori. Les favoris remontent toujours en
  haut de la liste (avant même les appareils audio), donc plus besoin de
  fouiller si tu switches souvent entre plusieurs appareils.
- **Tests automatisés** : le projet a maintenant de vrais tests unitaires
  (`app/src/test/`) qui vérifient l'intégrité de la base de codes IR — dont
  un test qui aurait attrapé le bug de longueur impaire qu'on a eu plus tôt.
  Ces tests tournent automatiquement dans GitHub Actions à chaque build, et
  font échouer le build si un code IR mal formé est ajouté.
- **Accessibilité** : les écrans annoncent maintenant leurs changements de
  statut aux lecteurs d'écran (TalkBack), et les éléments de liste ont des
  descriptions vocales complètes (nom, type audio, statut favori).
- **Scan caméra plus clair en cas d'échec** : message spécifique si le souci
  vient d'une absence de connexion internet (le modèle de reconnaissance de
  texte doit être téléchargé une seule fois, la première utilisation).
- **Un peu de polish visuel** : les appareils Bluetooth s'affichent maintenant
  en cartes arrondies avec un léger relief, plus lisible qu'une simple liste
  de lignes plates.
- **Politique de confidentialité prête** (`docs/privacy-policy.html`),
  hébergeable gratuitement via GitHub Pages (`Settings → Pages` → dossier
  `/docs`). ⚠️ Remplace `[TON NOM]` et `[TON EMAIL]` avant publication.
- **Vizio ajouté** (codes NEC vérifiés) — 4 marques IR disponibles (Samsung,
  LG, Sony, Vizio).
- **Recherche et appairage Bluetooth actifs** depuis l'app.
- **Répétition automatique pour Sony** (3 envois espacés de 45ms).
- Correction technique : parité des motifs NEC (voir "Tests automatisés").
- Le scan caméra a un vrai filet de sécurité (sélection manuelle toujours
  accessible, redirection automatique si pas de caméra/permission refusée).
- Boutons IR sans code disponible grisés automatiquement.
- Gestion fine des permissions et de l'activation Bluetooth.
- L'app se souvient du dernier appareil Bluetooth et de la dernière marque IR.
- Le scan caméra redirige automatiquement vers l'écran IR, marque présélectionnée.

⚠️ Ce qui reste (hors Play Store) : la base IR ne couvre encore que 4
marques ; pas de mode "apprentissage" de télécommande physique (nécessite un
récepteur IR, rare sur téléphone) ; pas de bouton Marche/Arrêt Bluetooth
(limite du protocole AVRCP standard, pas un oubli).

---

## Ce que fait le projet aujourd'hui

- **Module Bluetooth** (fonctionnel) : liste tes appareils Bluetooth déjà appairés
  et envoie de vraies commandes (play/pause/suivant/précédent/volume) via le
  système Android. Fonctionne avec ton enceinte DB-5503 dès qu'elle est appairée.
- **Module Infrarouge** (fonctionnel mais base de codes à compléter) : détecte si
  ton téléphone a un émetteur IR, propose une liste de marques, envoie les codes.
  ⚠️ Le fichier `app/src/main/assets/ir_codes.json` ne contient que des codes
  D'EXEMPLE (Samsung/LG TV, valeurs approximatives). Il faut le remplacer par une
  vraie base avant publication (voir "Prochaines étapes").
- **Scan caméra** (fonctionnel) : prend une photo, lit le texte dessus (ML Kit),
  et essaie de reconnaître une marque connue dans la base IR.

## Prérequis pour builder le projet

1. Installer **Android Studio** (dernière version stable).
2. Ouvrir ce dossier (`RemoteControlApp/`) directement dans Android Studio —
   il détectera automatiquement Gradle et proposera de synchroniser.
3. Un téléphone Android réel connecté en USB (mode débogage activé) est
   recommandé pour tester le Bluetooth et l'IR — l'émulateur ne simule ni l'un
   ni l'autre correctement.

## Vérifier si ton téléphone a un émetteur infrarouge

Ouvre le module IR de l'appli : il affiche directement si `ConsumerIrManager`
est disponible sur ton appareil. La grande majorité des téléphones sortis après
2019-2020 n'ont plus cette puce — dans ce cas, seul le module Bluetooth sera
utilisable sur ce téléphone.

## Prochaines étapes avant une vraie publication

1. **Remplacer la base de codes IR d'exemple** par une base réelle et complète.
   Pistes : base de données communautaire type IRDB, ou capture directe des
   codes de télécommandes existantes avec un récepteur IR (nécessite un peu de
   matériel ou un téléphone Android qui a à la fois un récepteur ET un émetteur IR).
2. **Étendre le module Bluetooth** : gérer aussi les appareils non encore
   appairés (scan actif + appairage depuis l'appli), et détecter automatiquement
   si l'appareil sélectionné est bien un appareil audio (profil A2DP) pour
   masquer le pavé de contrôle sinon.
3. **Gérer les erreurs et cas limites** : permissions refusées, Bluetooth
   désactivé, aucun appareil, échec de reconnaissance caméra, etc. (les bases
   sont posées mais à renforcer avant publication).
4. **Design** : les layouts actuels sont fonctionnels mais minimalistes —
   à retravailler visuellement avant publication.
5. **Publication sur le Play Store** :
   - Créer un compte développeur Google Play (~25 $, paiement unique).
   - Générer une **release signée** (`Build > Generate Signed Bundle/APK`
     dans Android Studio) avec ton propre keystore (à conserver précieusement).
   - Rédiger une **politique de confidentialité** (obligatoire dès qu'on
     demande l'accès caméra/Bluetooth) et l'héberger quelque part (une simple
     page web suffit).
   - Remplir la fiche Play Store (captures d'écran, description, catégorie).
   - Compter un premier examen de quelques jours par Google avant mise en ligne.

## Structure du projet

```
RemoteControlApp/
  app/src/main/java/com/deboss/remotecontrol/
    ui/MainActivity.kt              -> écran d'accueil
    bluetooth/                      -> contrôle Bluetooth
    ir/                             -> contrôle infrarouge
    scan/                           -> scan caméra + reconnaissance de texte
    data/                           -> modèles et accès à la base de codes IR
  app/src/main/assets/ir_codes.json -> base de codes IR (À COMPLÉTER)
  app/src/main/res/                 -> layouts, strings, thème
```
