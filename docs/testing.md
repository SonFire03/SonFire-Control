# Version 0.7.0

Compilation, tests JVM, lint, assembleDebug et installation par mise à jour réussis. 41 tests Python passent, dont débits à deux échantillons, remise à zéro des compteurs, confirmation et allowlist système, refus des sorties audio absentes. Les commandes système sont testées avec mocks. Le runner explicite LandscapeInstrumentation retourne PASS landscape checks: 9 sur S23+ Android 17. Ces contrôles couvrent les parcours paysage existants et ne constituent pas une validation complète des nouveaux panneaux.

Lecture réelle via ./run.sh --check-extended réussie avec 21 interfaces, 11 capteurs, 3 sorties audio et des débits disponibles. Service utilisateur redémarré pour charger le nouvel agent. Aucun changement réel de sortie audio ni verrouillage, veille ou extinction déclenché pendant les essais. Ces actions restent à valider par l’utilisateur.

APK SHA-256 0fbc8d74f5a32d57ea453e335de8c17b105650c3fc856f98b093f3a74576c421.

# Paysage 0.6.0 — 18 novembre 2026

- `./gradlew testDebugUnitTest lintDebug assembleDebug installDebug installDebugAndroidTest` : **BUILD SUCCESSFUL**. 8 tests JVM, lint 0 erreur / 77 avertissements. Deux tests ajoutés aux règles de colonnes et à la conservation des règles portrait.
- `./gradlew lintDebug installDebugAndroidTest` relancé après renforcement des assertions : succès.
- `adb shell am instrument -w fr.sonfire.control.test/fr.sonfire.control.LandscapeInstrumentation` : **PASS landscape checks: 9** sur Galaxy S23+ SM-S916B Android 17.
- Scènes synthétiques : aperçu CPU/RAM/GPU et quatre disques, navigation des cinq pages par la barre latérale, commandes média/volume entièrement dans le viewport et six applications visibles, déconnexion sans conserver les valeurs comme actuelles, police 150 %, retour en portrait après rotation.
- Captures PixelCopy de la seule fenêtre de fixture inspectées : aperçu, Contrôle, grande police. Le premier rendu de Contrôle nécessitait un défilement pour atteindre le volume ; une console et des touches réduites ont été ajoutées pour le paysage puis les contrôles ont été réexécutés.
- Préférences de fixture UUID distinctes de control-ui, aucune connexion PC démarrée depuis la fixture, aucune commande média/volume/lancement/arrêt de processus exécutée. Aucune désinstallation ni suppression des données personnelles ; aucune tâche connectedDebugAndroidTest/UTP.
- APK actuelle : app/build/outputs/apk/debug/app-debug.apk ; fr.sonfire.control / 0.6.0 / code 10, 9 335 872 octets. SHA-256 : `dead79a9c746bbfc655af3bb0fdae39e189b104620e3cd828e6607921ca589ae`.
- Métadonnées aapt et signature debug v2 apksigner vérifiées. Certificat SHA-256 : `b7af52a4d1fd464a901ef2c61640b796f2215d516adc913895764a041d5fe822`.

Non réexécutés : commandes sur le vrai PC, débranchement physique USB, lecture vocale TalkBack manuelle, autres appareils. Les essais de cette section valident le rendu et les parcours sur fixtures, pas une nouvelle validation de l’agent. Le mode compact volontaire conserve son écran antérieur. Le portrait utilise toujours ses composants antérieurs, son retour après rotation est testé.

---

# Vérifications — SonFire Control 0.4.0, 7 novembre 2026

## Résultats de la refonte UI

`./gradlew testDebugUnitTest lintDebug assembleDebug installDebug` : **BUILD SUCCESSFUL**, **6 tests JVM réussis**, lint réussi et APK complète produite puis installée sur le SM-S916B. Aucun effacement de données ni désinstallation. Le nom de package et la signature debug v2 sont vérifiés via aapt/apksigner. Le ViewModel est identique à la version avant refonte (comparaison de fichiers), et aucun fichier de l’agent n’a été modifié.

Le rendu d’Aperçu, Processus, Disques, Codex et Compact a été inspecté par captures du téléphone ; le lecteur et ses commandes accessibles ont été inspectés via UIAutomator. Données du vrai PC et compteurs existants, pas de fixtures de démonstration. Navigation exercée, mode compact ouvert puis quitté, préférence d’origine compact=false conservée. Les dernières retouches de libellés/alignement/navigation sont compilées et installées. Les contrôles sont toujours désactivés selon le même état ViewModel.

Pas de commande personnelle de fermeture, volume ou lecture exécutée cette session. Les essais de mutation, tests Python et essais MPRIS de 0.3 ci-dessous sont historiques et ne sont pas présentés comme de nouveaux essais UI. Pas de nouveau test automatisé qui reproduirait simplement une disposition. Rotation, grande police et TalkBack réels restent à vérifier ; les adaptations et descriptions correspondantes sont compilées.

APK : `app/build/outputs/apk/debug/app-debug.apk`, version 0.4.0/code 4, SHA-256 : `7beb372b147429404498466d10167a3619aa55fc0207b1036f078db376c9b609`.

Voir [ui-0.4.md](ui-0.4.md) pour le périmètre. L’agent a été relancé pour réappairer après l’installation et reste actif à la livraison.

---

# Vérifications — SonFire Control 0.3.0, 7 novembre 2026

## Compilation et tests

- `python3 -m unittest discover -s agent -v` : **29 tests réussis**, aucun ignoré. Inclut parsing stat avec parenthèses dans le nom, CPU normalisé, PID réutilisé, protections, clôture effective d’un enfant de test via pidfd, débits par delta monotone et secteurs 512, remise à zéro/retrait, vrais zéros après deux mesures, choix de lecteur explicite, commandes structurées et flux audio changé/refusé.
- `./gradlew testDebugUnitTest lintDebug assembleDebug` : **BUILD SUCCESSFUL**, **6 tests JVM réussis**, lint réussi. Nouveaux cas : conditions du maintien d’écran, paramètres processus/média, recherche et tri CPU/RAM. `./gradlew installDebug` : version 0.3.0/code 3 installée sur SM-S916B, sans désinstallation/effacement.
- `./run.sh --check-media` : **PASS** avec un vrai service D-Bus MPRIS de fixture éphémère, nommé spécifiquement pour le test. Lecture/pause, suivant et précédent exécutés via le vrai playerctl et état/métadonnées vérifiés. Aucun lecteur personnel commandé et aucun son joué par la fixture.
- `./run.sh --diagnose` : collecte réelle des processus de l’utilisateur, quatre volumes associés à leurs compteurs noyau, un lecteur MPRIS et un flux audio détectés à cet instant. Taille du statut observée d’environ 13 Kio, sous la limite client de 64 Kio. Aucun titre personnel ni argument de processus archivé dans ce document.

## Sur le téléphone

- Liste réelle des processus et protections visibles, recherche par PID et compteurs CPU/RSS.
- Deuxième processus enfant de test créé explicitement pour le parcours Android : confirmation de fermeture affichant son PID, annulation puis vérification qu’il vit encore ; réouverture et confirmation, sortie effective SIGTERM (code 143). Aucun processus personnel fermé. Les tests unitaires ont aussi vérifié que l’identité modifiée est refusée avant signal.
- Onglet Disques : débits réellement reçus, dont un échantillon système non nul (lecture et écriture). Les trois volumes secondaires restent affichés avec leurs propres compteurs ; aucun benchmark ou fichier de test écrit dessus.
- Onglet Contrôle : lecteur réel détecté, état, commandes précédent/pause/suivant activées. Aucun appui sur ces commandes du lecteur personnel. Volumes par flux implémentés et testés avec mocks d’identité, pas modifiés en réel sur les applications personnelles.
- Vue compacte inspectée : CPU, RAM, GPU/température, première fenêtre Codex, quatre volumes et débits. Pas de données de démonstration dans l’application.
- Flag Android contrôlé via dumpsys : actif en compact connecté (`0x81810180`, bit 0x80 présent), retiré après passage en arrière-plan stabilisé (`0x81810100`), rétabli au retour connecté, puis retiré après arrêt de l’agent. L’agent a été relancé, la connexion rétablie et la vue compacte quittée après le test. Aucun paramètre global de veille changé. Le contrôle porte sur le flag de l’application, pas sur une preuve d’extinction physique de l’écran ni sur les réglages de veille personnels.

## Non exécuté

Autres distributions Linux/noyaux sans pidfd, autres serveurs audio, lecteurs ne supportant pas les mêmes commandes MPRIS, plus de 200 processus ou 16 flux réels, retrait physique d’un disque, débranchement physique du câble, grande police/TalkBack et orientation paysage. La fermeture d’un programme qui ignore SIGTERM n’est pas forcée. Le réemploi de PID et le changement de flux sont testés avec fixtures/identités contrôlées, pas en provoquant une réutilisation du PID d’un programme personnel.

APK : `app/build/outputs/apk/debug/app-debug.apk`, SHA-256 : `1590035ac4c6893ec5c00f0abf019d951a1abf0417028c1678d3486b52ff5c4f`. aapt vérifie fr.sonfire.control / 0.3.0 / code 3 ; apksigner vérifie la signature debug v2. Agent laissé actif à la livraison. SonFire Downloader et ses données ne sont pas modifiés.

---

# Vérifications — SonFire Control 0.2.0, 7 novembre 2026

## Résultats de cette mise à jour

- `python3 -m unittest discover -s agent -v` : **19 tests Python réussis**. Les 10 nouveaux cas vérifient les quatre volumes sans doublons, l’exclusion EFI/loop, l’absence de montage automatique, un volume retiré, les compteurs Codex nuls/incohérents, l’allowlist de sortie sans champs sensibles, la date du dernier jour réellement rapporté, un CLI absent, le dialogue JSON-RPC strictement en lecture seule et le délai avec arrêt du processus enfant.
- `./gradlew testDebugUnitTest lintDebug assembleDebug` : **BUILD SUCCESSFUL**, 3 tests JVM réussis et lint réussi. `./gradlew installDebug` : mise à jour 0.2.0/code 2 installée sur SM-S916B, sans désinstallation ni effacement de données.
- Vérification aapt : fr.sonfire.control / 0.2.0 / code 2. apksigner : signature debug v2 valide.
- `./run.sh --diagnose` : résultat réel de lsblk et disk_usage, **Système, Disque_1, Disque_2, Disque_3**. Les labels et montages sont ceux de cette machine ; l’agent ne lit aucun fichier présent sur ces disques.
- Codex CLI 0.167.0 : lecture réelle des méthodes officielles account/rateLimits/read et account/usage/read. Les deux fenêtres de quota (durées effectivement retournées : 300 et 10080 minutes), leurs échéances, le cumul de tokens et le dernier jour rapporté sont disponibles. Aucun appel de modèle, aucune conversation ni authentification exportée. Ne pas confondre ces compteurs avec une facture ou des quotas reconstruits depuis des fichiers locaux.
- Application inspectée sur le téléphone via UIAutomator et capture de l’écran Aperçu. Navigation Disques/Codex exécutée ; les trois volumes supplémentaires, leurs capacités/libres/utilisés, les deux fenêtres de quota, échéances et date du dernier jour de tokens apparaissent réellement. Les derniers ajustements réduisent le libellé du premier onglet à Aperçu et replacent la liste en tête lors du changement d’onglet.
- Actualisation automatique Codex observée sur le téléphone : l’horodatage de lecture et les pourcentages reçus ont évolué. Le bouton Actualiser est implémenté, mais sa confirmation manuelle n’a pas été validée (écran déplacé pendant les essais de clic). Aucune commande de volume ni lancement de programme exécuté.
- Agent arrêté puis relancé pour charger le nouveau code et réappairer après l’installation. Une tentative de relance immédiate a rencontré le port encore occupé par la fermeture de l’ancienne instance ; la relance après sa fermeture a réussi. Agent laissé actif à la livraison.

L’API de compte Codex ne livre pas forcément ces métriques avec tous les modes de connexion ; les états indisponible et données périmées sont implémentés et les réponses manquantes testées avec fixtures. La panne Internet réelle, le retrait physique d’un disque, les autres systèmes de fichiers et les modes de connexion Codex différents ne sont pas testés sur appareil. Pas de test TalkBack ou de grande police système réelle ; l’adaptation de grille est implémentée et compilée. Les commandes volume/lancement ne sont pas exécutées pendant cette session.

APK : `app/build/outputs/apk/debug/app-debug.apk`, SHA-256 : `6d1bf71a00fa66cdd3f03a37f4ad3b51e26f7b40b2a6577b96cec43419acc7df`.

La documentation officielle [Codex App Server](https://learn.chatgpt.com/docs/app-server) a été consultée ; le résultat de la CLI réelle est distingué des fixtures JSON-RPC. Aucun audit de sécurité exhaustif revendiqué.

---

# Vérifications — SonFire Control 0.1.0, 7 novembre 2026

## Compilation et tests

- `python3 -m unittest discover -s agent -v` : **9 tests réussis**, aucune commande réelle de volume/lancement. Compteurs CPU et mémoire, protection des valeurs de volume, allowlist d’applications et arguments structurés, authentification obligatoire, refus JSON invalide/oversize, séparation lecture/mutation.
- `./gradlew testDebugUnitTest lintDebug assembleDebug` : compilation APK complète réussie ; **3 tests JVM réussis** (ports, jetons, volumes et allowlist), lint réussi.
- `./gradlew installDebug lintDebug` : installation et lint réussis sur Samsung SM-S916B, Android 17. Identifiant distinct `fr.sonfire.control`, version 0.1.0/code 1. Aucune désinstallation, aucun effacement de données, aucune tâche UTP.
- `apksigner verify --verbose --print-certs` : signature debug v2 valide. Métadonnées contrôlées par aapt.

## Exécution réelle

Agent lancé avec `./run.sh`, téléphone USB autorisé détecté, redirection créée, appairage automatique. Interface Android inspectée via UIAutomator : badge connexion chiffrée active, hôte poste de test, CPU réel, RAM, disque, NVIDIA GeForce RTX 3060 avec utilisation et température, volume système lu. Mesures prises sur le vrai PC, sans fixtures d’interface ou valeurs inventées. Les raccourcis Firefox, Fichiers et Calculatrice sont détectés. Les lectures du volume, commandes de mesure GPU et collecte /proc fonctionnent dans la session utilisateur.

Arrêt contrôlé de l’agent avec SIGINT : les métriques visibles deviennent « Indisponible » et les contrôles (curseur et boutons) ont `enabled=false` dans l’arbre d’accessibilité. Relance de ./run.sh : nouvel appairage, badge actif et mesures réelles rétablis. Cet essai simule l’indisponibilité de l’agent ; il ne constitue pas un débranchement physique du câble. L’agent est laissé actif à la livraison.

Aucune modification volontaire du volume ni lancement de logiciel sur le PC n’a été effectué pendant cette session. Les chemins de commande sont testés avec mocks ; leur exécution depuis l’écran reste à essayer par l’utilisateur. Aucun arrêt, mise en veille, transfert de fichiers ou contrôle de processus n’est implémenté.

## Limites de validation

- TLS a abouti entre l’agent et le client Android avec le certificat appairé. Refus d’un certificat incorrect/expiré et attaque réseau réelle non testés ; aucun audit de sécurité exhaustif revendiqué.
- Authentification HTTP testée au niveau du handler, pas avec un client TLS hostile sur socket réelle.
- Débranchement/rebranchement physique USB, rotation, grandes tailles de texte, TalkBack et arrêt/recréation du processus Android non testés cette session.
- Le graphique conserve jusqu’à 40 échantillons dans le ViewModel ; aucun historique persistant.
- Pas de support Windows, GPU AMD/Intel ou USB sans débogage ADB.

## Livrable

`app/build/outputs/apk/debug/app-debug.apk`, SHA-256 : `625682c245b218ae8c3e5d8e47f1d1af51f910d2d308575feef536b04a5a8575`.

Certificat debug SHA-256 : `b7af52a4d1fd464a901ef2c61640b796f2215d516adc913895764a041d5fe822`. Empreinte de l’APK uniquement pour l’intégrité du livrable ; aucune fonction de déduplication de médias ajoutée au downloader.

## Agent PC automatique — 7 novembre 2026

- `python3 -m unittest discover -s sonfire-control/agent -p 'test_*.py'` depuis la racine : 34 tests réussis. Cinq tests ajoutés couvrent attente sans téléphone, absence de réappairage continu, restauration du reverse perdu, refus de collision et réessai après échec ADB, ainsi que nettoyage préservant un mapping modifié. Tests avec mocks, sans commandes personnelles.
- `sh -n sonfire-control/deploy/install-autostart.sh` et compilation Python : succès.
- Installateur réellement exécuté : service utilisateur activé et actif. Premier essai rejeté par systemd pour un WorkingDirectory entre guillemets ; générateur corrigé et installation réussie.
- Agent arrêté par SIGTERM pour vérifier la récupération : nouveau PID observé, NRestarts=1 et message de reconnexion USB. Réinstallation finale avec PATH persistant sans chemins temporaires Codex.
- Aucun redémarrage du PC, débranchement physique USB ni reprise de veille exécuté. Ces trois scénarios restent à confirmer. Aucun changement Android ; les compilations APK précédentes ne valident pas ce service.

## Deck 0.5.0 — 7 novembre 2026

`./gradlew testDebugUnitTest lintDebug assembleDebug installDebug` : succès, mise à jour installée sur SM-S916B Android 17. Tests JVM et lint exécutés ; aucun test connecté UTP. Appairage USB rétabli via le service utilisateur. Navigation vers Contrôle et capture réelle `/sdcard/control-deck.png` inspectée : grille 3 colonnes, applications détectées, source MPRIS, boutons audio et navigation visibles sans débordement horizontal. Aucun appui sur commande multimédia/volume/application personnelle effectué pour ce contrôle visuel. Paysage, grandes polices, TalkBack et tous les filtres restent à vérifier sur appareil. Les commandes utilisent les méthodes préexistantes du modèle, sans changement de protocole ou d’agent dans cette étape.

APK : `app/build/outputs/apk/debug/app-debug.apk`. SHA-256 du livrable : `bed1d42813e6be1ae1ac31b3fb172d8d8db8e85a79e979d76b6c61ceea91f46f`.

## Applications et lecteur 0.5.1 — 7 novembre 2026

`./gradlew testDebugUnitTest lintDebug assembleDebug installDebug` : succès. Mise à jour compatible installée sur SM-S916B Android 17, puis réappairage par le service utilisateur. Deck limité aux applications dans le code, sans touches média ni outils. Lecteur et volume regroupés. Capture réelle `/sdcard/control-player051.png` inspectée après navigation et défilement : commandes média, volume réel 129 %, note d’amplification, bouton son et flux des applications visibles. Aucun changement de volume ni commande sur le média personnel pendant cette vérification. Pas de nouveau test UTP ; commandes, paysage, grandes polices et TalkBack non réessayés.

SHA-256 APK : `787c4160faf485f9bc2b328c6daa2312cb2dd7e6403b4ce064f89f35f9cd6f23`.

## Raccourcis et logos 0.5.3 — 7 novembre 2026

Terminal, GitHub et YouTube ajoutés. À la demande utilisateur, Chrome remplace Firefox avant livraison finale. `google-chrome`, `gnome-terminal` et `xdg-open` détectés sur le PC. `python3 -m unittest discover -s sonfire-control/agent -p 'test_*.py'` : 38 tests réussis ; détection Chrome, terminaux et ouvreur web, destinations fixes et rejet des arguments libres couverts par fixtures. `./gradlew testDebugUnitTest lintDebug assembleDebug installDebug` : succès, mise à jour sur SM-S916B Android 17. Service PC redémarré et appairage actif. Capture `/sdcard/control-chrome053.png` inspectée : six touches, logos Chrome/GitHub/YouTube et terminal visibles. Ouverture réelle des sites et du terminal non exécutée pendant ce contrôle. Aucun test UTP, aucune suppression de données.

Les SVG de marque et leur licence CC0 de projet sont conservés dans `docs/brand-icons/`, au commit indiqué. Le premier rendu Firefox avait des arcs SVG compacts mal interprétés ; les séparateurs ont été corrigés, puis ce logo a été retiré avec le remplacement par Chrome.

SHA-256 APK finale : `6cdd6d2491e0f109e2fdaa2ffb90237d1debd499baa49fc6b37e873b1b69bada`.

Carte de comptage des volumes déplacée après les cartes disque : `./gradlew lintDebug assembleDebug installDebug` réussi, mise à jour sur SM-S916B. Tests JVM non relancés pour ce déplacement visuel.
