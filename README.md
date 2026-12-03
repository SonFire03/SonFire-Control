# SonFire Control

Application Android de supervision et de contrôle d’un PC Linux relié en USB. Le projet associe une interface Kotlin/Jetpack Compose à un agent Python côté PC.

**Démo :** dans Contrôle, régler le volume d’une application, puis ouvrir Capteurs pour consulter les températures et la vitesse des ventilateurs disponibles. Les commandes de session s’appuient sur les autorisations Linux ; elles ne nécessitent pas de faire tourner l’agent en root.

## Captures d’écran

![Vue d’ensemble : CPU, mémoire, GPU, réseau et stockage](docs/captures/apercu.png)

![Volume par application et sélection de la sortie audio](docs/captures/mixeur.png)

<details>
<summary>Voir les six autres écrans</summary>

**Raccourcis d’applications et commandes multimédias**

![Raccourcis d’applications et commandes multimédias](docs/captures/controle.png)

**Commandes de session et choix de la sortie audio**

![Commandes de session et choix de la sortie audio](docs/captures/commandes.png)

**Températures et vitesse de ventilation**

![Températures et vitesse de ventilation](docs/captures/capteurs.png)

**Occupation et activité des volumes**

![Occupation et activité des volumes](docs/captures/disques.png)

**Recherche de processus et tri par CPU ou RAM**

![Recherche de processus et tri par CPU ou RAM](docs/captures/processus.png)

**Suivi des quotas Codex et de l’activité en tokens**

![Suivi des quotas Codex et de l’activité en tokens](docs/captures/codex.png)

</details>

## Version 0.7.0

Aperçu propose les débits réseau par interface, des courbes de réception et d’envoi et les compteurs cumulés de l’interface. « Tout voir » développe les interfaces supplémentaires. Les capteurs Linux hwmon exposent les températures et vitesses de ventilateurs accessibles. Un seuil critique fourni par le capteur déclenche un avertissement visuel.

Contrôle propose les sorties audio détectées. Choisir une sortie modifie la sortie par défaut et déplace les flux existants. Une erreur partielle est signalée et permet de réessayer. Le mixeur par application reste disponible. Verrouillage, veille et extinction demandent confirmation puis utilisent les autorisations normales de la session Linux.

Les débits par application et les notifications thermiques en arrière-plan ne sont pas implémentés. Les températures de disque nécessitent un capteur hwmon accessible. L’accès SMART privilégié et le réglage des ventilateurs ne sont pas implémentés.

# SonFire Control 0.6.0 — tableau de bord paysage

En tournant le téléphone : navigation latérale, en-tête compact, CPU/RAM/GPU/espace libre en rangée, graphe et disques côte à côte. Le panneau Contrôle place les applications à gauche et un lecteur compact avec volume à droite. Les grandes polices réduisent le nombre de colonnes ; le contenu reste défilable. Couleurs et présentation portrait conservées. Le mode compact volontaire garde sa présentation propre.

## Icônes 0.5.4

Navigation et actions courantes harmonisées avec Its Hover, rendues en Compose. Couleurs, logos et contrôles spécialisés conservés. Licence et provenance : [docs/itshover.md](docs/itshover.md).

# SonFire Control 0.5.3

Tableau de bord Android pour PC Linux, relié **par câble USB avec ADB**. Projet autonome dans ce dossier, distinct de SonFire Downloader (`fr.sonfire.control`). Aucun compte SonFire ni accès Wi-Fi requis. Les mesures matérielles restent locales. L’onglet Codex interroge les services officiels via le CLI Codex déjà connecté sur le PC ; Internet sur le PC est nécessaire pour cet onglet seulement. Nécessite un câble de données et le débogage USB autorisé pour ce PC.

## Nouveaux raccourcis 0.5.3

Terminal lance le premier terminal installé dans cette liste : gnome-terminal, kgx, konsole, xfce4-terminal, x-terminal-emulator, xterm. GitHub et YouTube ouvrent leurs URL fixes dans le navigateur par défaut du PC via xdg-open. Les touches sont exposées seulement si le programme requis est détecté. Aucun argument, URL ou commande libre reçu depuis Android n’est exécuté.

Chrome, GitHub et YouTube utilisent leurs silhouettes de marque issues de Simple Icons, embarquées localement ; provenance et licence dans `docs/brand-icons/`. Les marques restent à leurs titulaires. Terminal utilise un pictogramme de terminal original. La palette générale reste identique.

## Applications et lecteur 0.5.1

L’onglet Contrôle réserve le deck aux applications détectées sur le PC : grandes touches à icônes originales avec animation d’appui. Les catégories et les touches média, volumes prédéfinis, actualisation Codex et mode compact ont été retirés de ce deck. Codex et le mode compact restent accessibles à leurs emplacements habituels.

Une carte lecteur regroupe le sélecteur de source, le titre et l’artiste disponibles, l’état de lecture, les commandes précédent / lecture-pause / suivant et le volume principal. Le pourcentage réel est affiché, même au-dessus de 100 %. Dans ce cas, une note signale l’amplification PC : le curseur règle entre 0 et 100 %, sans modifier automatiquement la valeur existante. Le bouton couper/rétablir le son est accompagné d’une icône. Les flux audio par application restent en dessous.

Les commandes existantes et les protections restent identiques. La grille s’adapte au paysage et aux grandes polices. Aucun fichier Flaticon, nouvelle dépendance, macro ou commande shell libre ajouté.

## Démarrage automatique du PC

Installation dans votre session Linux normale, avec le téléphone USB branché et autorisé :

```bash
cd $HOME/projects/recuplink/sonfire-control
./deploy/install-autostart.sh
./deploy/install-autostart.sh --status
```

Le service utilisateur `sonfire-control.service` démarre à l’ouverture de session après chaque redémarrage, se relance après un arrêt inattendu (5 secondes) et vérifie la reconnexion USB toutes les 3 secondes. Le téléphone enregistré pendant l’installation reste le seul appairé automatiquement. Débrancher le câble ou ne pas brancher le téléphone au démarrage n’arrête plus l’agent. ADB doit rester autorisé et l’application installée. Aucun repli Wi-Fi. Aucun sudo ni maintien d’un service avant connexion à votre session graphique.

Ne pas lancer `./run.sh` en parallèle du service (même port). Pour le réappairage après un arrêt du processus Android : `systemctl --user restart sonfire-control.service`. Pour arrêter : `systemctl --user stop sonfire-control.service`. Pour désactiver le démarrage automatique : `systemctl --user disable --now sonfire-control.service`.

Le service conserve les protections TLS et les identifiants éphémères. Les sorties de diagnostic ne contiennent ni jeton ni certificat d’appairage. Le PC éteint ou en veille ne fournit aucune mesure ; après reprise, la reconnexion est retentée. Un redémarrage complet du PC doit encore être confirmé par l’utilisateur.

## Première utilisation

Prérequis PC : Linux avec /proc, Python 3.10+, OpenSSL, Android platform-tools (adb). `pactl` permet le contrôle PulseAudio/PipeWire ; `nvidia-smi` fournit les métriques NVIDIA si disponible. Lancer dans votre session graphique normale, sans sudo. Java 17 et SDK Android 35/build-tools sont nécessaires pour reconstruire l’APK.

```bash
cd $HOME/projects/recuplink/sonfire-control
./gradlew testDebugUnitTest lintDebug assembleDebug
./gradlew installDebug
./run.sh
```

L’agent sélectionne un unique téléphone USB autorisé, crée une redirection ADB et ouvre l’application avec un jeton temporaire et son certificat TLS. Le premier appairage et tout changement d’identifiants doivent être confirmés sur le téléphone. N’acceptez que si vous venez de lancer l’agent sur votre PC de confiance. Une reconnexion avec les mêmes identifiants n’affiche pas de nouvelle demande. Aucun code ou cookie à envoyer à un tiers. Avec plusieurs appareils : `./run.sh --serial NUMERO_USB`. Déverrouiller le téléphone pour voir le tableau de bord.

Gardez le terminal de l’agent ouvert. Après une reconnexion du câble, appuyez sur Entrée dans ce terminal pour recréer la redirection et réappairer. Ctrl+C arrête l’agent et retire sa redirection. Ne pas lancer deux agents sur le même port ; `--port 18766` permet un autre port local si nécessaire. Ne pas utiliser `adb reverse --remove-all` : cela pourrait affecter d’autres applications.

## Interface 0.4.0

Refonte visuelle en conservant les couleurs de la 0.3 : fond #090D16, surfaces #151C2B, violet #B4A7FF, cyan #67E8CE, bleu #83BDFF et ambre #FFD28A.

- Barre de connexion fixe avec le PC connecté, accès au mode compact et menu Déconnecter ; navigation flottante à cinq onglets.
- Aperçu avec quatre cartes CPU/RAM/GPU/espace libre des volumes connus, jauges et graphique construit à partir des échantillons réels.
- Cartes de volumes avec taux d’occupation, capacités et blocs lecture/écriture ; aide disponible à la demande.
- Quotas Codex en cadrans, durées et échéances communiquées par le service ; nombres de tokens abrégés avec valeur exacte conservée dans la carte.
- Lignes de processus plus denses, recherche, tri CPU/RAM et menu d’actions avant la confirmation existante.
- Lecteur multimédia, volumes et raccourcis redessinés ; vue compacte avec tableau des disques et réglage de maintien d’écran dans une barre fixe.
- Animations légères des jauges et de la sélection ; les chiffres affichés restent ceux des mesures. Aucune donnée de démonstration ou nouvelle source de télémétrie.

Cette passe ne modifie pas le moteur de commandes, la collecte Linux ni le protocole USB. Le ViewModel a été comparé à la version précédente et reste identique. [Vérifications de la refonte](docs/ui-0.4.md).

## Nouveautés fonctionnelles 0.3.0

- **Processus** : recherche par nom/PID, tri CPU ou mémoire, RSS et part de CPU de votre session Linux. Jusqu’à 200 processus sont envoyés, en privilégiant les consommateurs CPU/RAM ; aucun argument de commande n’est transmis. Fermer demande confirmation, vérifie propriétaire et identité de démarrage, puis envoie SIGTERM via pidfd. L’agent, ses ancêtres et certains services du bureau sont protégés. Ce n’est pas un arrêt forcé : le programme peut ignorer le signal. Les pertes de données non enregistrées restent possibles lors de la fermeture choisie par l’utilisateur.
- **Activité des volumes** : lecture/écriture en octets par seconde et activité calculées à partir de /proc/diskstats pour chaque volume affiché. Les débits sont une moyenne sur l’intervalle réel de collecte ; la première mesure et les compteurs réinitialisés restent inconnus. Il s’agit du volume/partition, pas d’un benchmark du disque physique complet. L’activité du noyau reste une mesure indicative, notamment avec les accès parallèles.
- **Multimédia** : choix d’un lecteur MPRIS, titre/artiste lorsqu’ils sont fournis, lecture/pause, précédent/suivant via playerctl. Pas de repli vers un autre lecteur si celui choisi disparaît. Le volume par application utilise les flux audio actifs de pactl (16 premiers), avec vérification du flux avant modification ; un programme peut avoir plusieurs flux. Les fonctionnalités varient selon le lecteur.
- **Mode compact** : bouton dans l’en-tête, indicateurs CPU/RAM/GPU/Codex et débits des volumes. Maintien d’écran activable, limité à cette vue au premier plan avec connexion valide. Quitter par le bouton ou Retour. Aucun réglage de veille global ni luminosité modifié ; les deux préférences du mode sont stockées dans l’application.

Le contrôle de processus nécessite le support pidfd de Linux/Python. `playerctl` est facultatif mais nécessaire aux commandes MPRIS ; `pactl` fournit les flux audio. L’agent continue de collecter les autres mesures si ces données ne sont pas disponibles.

## Fonctions

Interface à cinq onglets : **Aperçu**, **Disques**, **Codex**, **Processus**, **Contrôle**. Cartes de performances, jauges, graphique CPU et navigation dédiée ; la grille s’adapte aux grandes tailles de texte.

- Tous les volumes locaux montés détectés par lsblk : nom, point de montage, système de fichiers, capacité, utilisés et libres. Pas de montage automatique ni d’écriture sur les disques. Les doublons de montage, EFI et volumes loop/snap sont masqués. Actualisation toutes les 15 secondes ; un disque retiré ou inaccessible ne bloque pas les autres compteurs.
- Usage Codex : pourcentages des fenêtres de quota et dates de réinitialisation **communiqués par le service**, plus tokens cumulés et dernier jour d’activité rapporté si disponibles. Les durées de fenêtre ne sont pas supposées. Lecture toutes les 60 secondes ou bouton Actualiser ; en cas d’échec après une lecture réussie, l’ancienne valeur est indiquée comme périmée.
- Aucun mot de passe, clé API ou jeton d’authentification Codex envoyé à Android. L’agent ne lit pas les conversations ni les fichiers d’authentification : il utilise le CLI officiel en lecture seule, sans créer de thread ni de tour de modèle. Les tokens affichés sont une mesure d’activité, pas un prix et pas une conversion du quota. Le dernier jour rapporté peut être hier : sa date est affichée telle quelle.

- CPU mesuré par différence de compteurs /proc/stat, RAM disponible et espace des volumes montés.
- Historique de 40 mesures CPU réelles, aucune donnée de démonstration dans l’application.
- GPU NVIDIA, utilisation et température quand nvidia-smi fonctionne ; indisponible sinon.
- Volume système (réglage 0–100 %) et mode muet via pactl. Un volume PC déjà supérieur à 100 % est affiché tel quel ; le curseur est limité à 100 %.
- Raccourcis fixes détectés : Chrome, Fichiers (Nautilus), Calculatrice GNOME, Terminal, GitHub et YouTube (via xdg-open). Pas de commande libre ni d’argument utilisateur exécuté.
- Arrêt de l’actualisation lorsque l’application passe en arrière-plan. Les commandes deviennent indisponibles en cas de rupture de connexion ; les dernières valeurs ne sont pas présentées comme des mesures actives.

Cette version ne comporte pas encore de transfert de fichiers, d’arrêt du PC, de Wake-on-LAN, de raccourcis arbitraires, de GPU AMD/Intel ou de version Windows. Elle ne fonctionne pas directement en USB sans ADB.

## Connexion et données

L’agent écoute exclusivement sur `127.0.0.1:18765`. `adb reverse --no-rebind` dirige le port local du téléphone vers le PC USB, après vérification que le transport ADB est USB. Aucun écouteur LAN. Aucun repli Wi-Fi.

TLS est activé avec certificat local auto-signé (clé privée dans `agent/.runtime`, permissions restrictives), fourni à l’application pendant l’appairage USB. L’application fait confiance uniquement à ce certificat pour cette connexion et conserve la vérification du nom 127.0.0.1. HTTP en clair est interdit. Un jeton aléatoire de 256 bits, renouvelé au démarrage, protège toutes les routes. Certificat et jeton sont conservés uniquement en mémoire sur Android : après un arrêt du processus Android, réappairer depuis le terminal de l’agent ou redémarrer le service utilisateur.

ADB doit déjà être autorisé par l’utilisateur. Le PC et le téléphone doivent être de confiance ; les paramètres d’appairage passent par une commande ADB locale et peuvent être accessibles à des processus privilégiés sur ces appareils. Ce projet n’est pas un outil de protection contre un PC ou un téléphone compromis. La clé privée TLS reste sur le PC, aucun jeton n’est écrit dans les journaux de l’agent. Le certificat de développement local expire au bout de 365 jours ; arrêter l’agent puis régénérer sa paire certificat/clé et réappairer lorsqu’il expire.

## Compteurs Codex

Installer/connecter Codex sur le PC avec les procédures habituelles de Codex si nécessaire ; l’application ne demande aucun cookie ni identifiant. Le CLI doit être dans le PATH de l’agent. Vérification réalisée avec codex-cli 0.167.0 et les méthodes officielles `account/rateLimits/read` et `account/usage/read` sur le transport stdio de `codex app-server`. Certaines versions du CLI ou modes de connexion ne fournissent pas les deux familles de compteurs : l’interface affiche alors les données disponibles et ne crée pas de valeurs de remplacement.

Source : [documentation officielle OpenAI, serveur Codex](https://learn.chatgpt.com/docs/app-server#6-rate-limits-chatgpt). Pour diagnostiquer sans ouvrir la connexion USB : `./run.sh --diagnose`. Cette commande affiche uniquement les compteurs autorisés et volumes, pas les secrets ou conversations.

Après une mise à jour de l’agent, utiliser `systemctl --user restart sonfire-control.service` si le démarrage automatique est installé ; sinon arrêter son ancienne instance avec Ctrl+C et relancer `./run.sh` pour réappairer l’application. Ne pas démarrer une seconde instance sur le même port.

## Tests et livrable

```bash
python3 -m unittest discover -s agent -v
./run.sh --check-media  # facultatif : lecteur de test, nécessite dbus-python et PyGObject du PC
./gradlew testDebugUnitTest lintDebug assembleDebug
```

APK : `app/build/outputs/apk/debug/app-debug.apk`. Signature debug uniquement ; conserver le même certificat pour les mises à jour de développement. Pour une future release, créer et conserver sa propre clé hors du dépôt ; ne pas réutiliser la clé debug comme signature de production.

Voir [tests et limites vérifiés](docs/testing.md), [architecture](docs/architecture.md) et [composants](THIRD_PARTY_NOTICES.md). Ne jamais utiliser de tâche UTP connectée sur le téléphone personnel : elle peut désinstaller l’application.

### Orientation, débits et alertes
Dans ⋮ → Réglages, choisissez l’orientation automatique (selon le système), paysage ou portrait. La luminosité et les barres Android continuent à se régler dans la même fenêtre.
Les débits réseau peuvent être affichés en Mo/s ou Mb/s décimaux, avec 1 Mo = 8 Mb.
Activez les alertes pour afficher une icône orange dans l’en-tête lorsqu’une température reçue atteint le seuil choisi, ou qu’un volume a un pourcentage libre inférieur ou égal au seuil. Touchez l’icône pour lire la liste. Les valeurs absentes ou reçues hors connexion ne déclenchent aucune alerte. Ces alertes sont visibles pendant l’utilisation de l’application.

### Langue de l’application
Dans ⋮ → Réglages → Écran et affichage, le sélecteur propose le français, l’anglais, le chinois simplifié, le japonais, l’hindi, le russe, l’arabe, l’allemand, l’espagnol et le portugais. « Indien » est interprété ici comme hindi. « Langue du téléphone » rétablit le choix du système, avec repli français pour les langues sans traduction.
Sur Android 13 ou ultérieur, le choix utilise les langues par application d’Android. Sur les versions précédentes, la préférence locale recrée l’activité avec la configuration choisie. L’arabe utilise la direction droite à gauche.
Les traductions initiales des textes embarqués ont été générées automatiquement, puis certains libellés de commandes et de réglages ont été corrigés. La relecture exhaustive par des locuteurs reste à effectuer. Les noms de processus, titres multimédias, chemins et autres données reçues du PC gardent leur contenu d’origine.
Validation : python3 scripts/check-locales.py. Les ressources de dix langues et la direction arabe sont contrôlées par le runner Android sur fixtures. Le dernier contrôle a réussi avec 18 vérifications Android, ainsi que les tests JVM, lintDebug et assembleDebug. Le choix de langue doit encore être testé sur Android 8 à 12.

Le contrôle de sélection et de conservation de la langue sur les préférences isolées a également réussi sur Galaxy S23+ : 19 vérifications Android au total. Les 306 textes par traduction et les arguments de formatage ont été contrôlés avec scripts/check-locales.py.

### Capteurs en paysage
L’onglet utilise une grille dimensionnée à la largeur, à la hauteur disponible et à la taille de texte. Les températures et ventilateurs sont visibles ensemble. Le titre de chaque carte identifie le composant et son libellé de sonde, avec une valeur en °C ou RPM. La couleur orange indique un dépassement du seuil critique transmis par la sonde.
Un appui ouvre le nom complet, le seuil disponible et les relevés observés pendant la consultation. L’icône d’information explique les unités. Si la liste dépasse la capacité de la grille, des boutons de pages permettent de tout consulter sans compresser les valeurs.
Vérifications sur Galaxy S23+ : onze sondes synthétiques visibles simultanément, détail d’une sonde et pagination avec trente sondes supplémentaires. Les 19 contrôles Android, tests unitaires, lint et assembleDebug ont réussi. Les traductions des nouveaux libellés et arguments sont contrôlées par scripts/check-locales.py.

### Tablette autorisée par ADB sans fil
Après l’association Android et adb connect, l’agent peut sélectionner explicitement cet appareil :
```sh
./run.sh --serial 192.168.1.22:42893 --port 18766
```
Utilisez l’adresse de connexion actuellement affichée par Android. Le port 18766 évite un conflit avec un autre agent déjà démarré sur le port par défaut. La liaison conserve le tunnel adb reverse et le serveur TLS lié à 127.0.0.1. La sélection automatique reste réservée aux appareils USB. La tablette doit déjà être autorisée et connectée dans adb devices. Le port ADB de la tablette peut changer au prochain démarrage du débogage sans fil.

## Licence

Le code du projet est sous [licence MIT](LICENSE). Les composants tiers conservent leurs licences et leurs mentions dans [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
