# Interface 0.4.0 — 7 novembre 2026

VersionCode 4, identifiant fr.sonfire.control. Refonte limitée au thème, aux composants Compose, aux ressources vectorielles et textes. Aucun changement de dépendance, de ViewModel, d’agent Python ou de commandes PC. Le code du ViewModel a été comparé octet par octet à la copie réalisée avant modification et reste identique. SonFire Downloader n’est pas modifié.

Palette d’origine conservée : #090D16, #151C2B, #B4A7FF, #67E8CE, #83BDFF et #FFD28A, avec les transparences des surfaces. Police système et pictogrammes vectoriels locaux, aucun téléchargement de police ou d’image. Les illustrations de cartes, anneaux, barres et courbes sont dessinées en Compose à partir des valeurs réellement reçues.

Navigation flottante avec rôles d’onglets ; barre de connexion fixe ; menu de déconnexion ; mode compact accessible depuis la barre. Les cartes de processus remplacent le bouton Fermer permanent par un menu, qui ouvre toujours la confirmation existante. Les événements de commande sont affichés dans un snackbar ; la commande et son résultat ne sont pas simulés. Les contrôles désactivés hors connexion restent liés au même état.

L’aperçu montre le total d’espace libre uniquement lorsque tous les volumes affichés ont une mesure et que l’inventaire est valide. Les quotas et leur durée proviennent toujours du service. Les abréviations de tokens sont accompagnées de leur valeur exacte. Les débits nuls affichés correspondent à une mesure nulle ; une valeur inconnue reste un tiret. Le graphique CPU ne comporte que les points collectés ; le nombre de mesures, minimum et maximum sont dérivés de ces mêmes points.

Vérification effectuée sur SM-S916B : navigation entre les cinq pages et captures inspectées pour Aperçu, Processus, Disques, Codex et mode compact ; arbre d’accessibilité contrôlé pour le lecteur et les actions précédent/pause/suivant. Les mesures, volumes et quotas sont réels. Aucun signal de fermeture de programme ni commande de lecture/volume personnel exécuté pendant cette passe. Le mode compact a été ouvert puis quitté ; les préférences compact=false et le choix de maintien d’écran ont été préservés.

Les dispositions adaptatives sont compilées (deux colonnes sur téléphone, une avec grande police/étroite fenêtre, quatre cartes en grande largeur) mais n’ont pas été validées avec rotation ou grande police réelle. TalkBack n’a pas été activé ; les rôles, descriptions des commandes et descriptions CPU/RAM des processus sont implémentés. Aucun nouveau test qui ne ferait que reproduire le code visuel n’a été ajouté.
