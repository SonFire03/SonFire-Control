# Architecture

Application Kotlin/Compose/Material 3 avec ControlModel (ViewModel), StateFlow et coroutines. L’état d’appairage n’est pas persisté, aucun mot de passe et aucune base de données. Activité singleTop : un réappairage remplace la session courante. Le polling à 2 secondes est limité à l’activité au premier plan. Les lectures et commandes passent par HttpsURLConnection sur Dispatchers.IO, avec délais et taille de réponse plafonnée. Les commandes sont désactivées hors connexion ou pendant une autre commande.

Agent Python standard, HTTPS ThreadingHTTPServer sur loopback, API GET /v1/status et POST /v1/action. Authentification Bearer avec comparaison constante, POST plafonné à 1 Kio, pas de CORS, pas de shell construit à partir de données. Les mutations sont sérialisées. Chaque valeur indisponible est null, jamais une valeur simulée. CPU est une différence entre deux lectures, RAM utilise MemAvailable, disque concerne /. Les outils audio/GPU ont un délai maximal de 5 secondes et leur absence est tolérée. La locale des sorties de pactl/nvidia-smi est fixée à C. Les applications autorisées sont des chemins détectés côté PC, pas des chemins fournis par Android.

Le script agent crée un jeton nouveau, un certificat local et une redirection ADB USB. L’application utilise un magasin de confiance limité au certificat reçu ; aucune désactivation globale du contrôle TLS ou du nom d’hôte. Arrêt de l’agent : son propre mapping est retiré ; les autres mappings sont préservés. Pas de lancement automatique au démarrage Linux dans cette version.

Sources vérifiées : [ADB reverse et transport USB](https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/main/docs/user/adb.1.md), [sécurité réseau Android](https://developer.android.com/privacy-and-security/security-config). Les versions des dépendances Android reprennent celles déjà compilées dans le projet local, sans mise à niveau implicite.

## Évolution 0.2.0

Modules `disks.py` et `codex_usage.py` séparés de l’API locale. Inventaire lsblk JSON des volumes montés, usage lu par shutil.disk_usage, exclusions EFI/loop et déduplication par chemin de périphérique. Pas de lecture du contenu des fichiers ni de montage. Erreur d’un volume : valeurs nulles ; erreur globale d’inventaire : liste marquée indisponible sans interrompre CPU/RAM.

Un worker Codex indépendant effectue une lecture officielle toutes les 60 secondes ; délai borné à 15 secondes, processus enfant terminé et attendu après lecture. Initialisation JSON-RPC, puis seulement account/rateLimits/read et account/usage/read. Aucune méthode thread/start, turn/start, login, envoi d’email ou consommation de crédit. Les champs transmis à Android sont une allowlist de compteurs, pas les réponses brutes. Les noms de compte, courriels, credentials et objets de crédit ne sont pas relayés. Une lecture échouée conserve éventuellement la dernière valeur avec statut stale et son ancienne date.

Le protocole HTTPS /v1/status est étendu de manière additive avec disks, disksStatus, codex et sampledAt. L’application traite l’absence de ces champs comme un ancien agent, pas comme zéro disque ou zéro quota certifié. Quatre onglets Compose, retour en tête de liste à chaque changement d’onglet et densité de grille tenant compte de la taille de police.

Référence : [documentation officielle OpenAI Codex App Server](https://learn.chatgpt.com/docs/app-server), consultée le 7 novembre 2026. Un test réel de lecture sur ce PC a confirmé la disponibilité des deux fenêtres de quota et de l’activité en tokens. Il ne s’agit ni d’une API de facturation ni d’une garantie de disponibilité avec tous les modes de connexion.

## Évolution 0.3.0

ProcessMonitor utilise /proc/PID/stat pour les noms courts, ticks de CPU et RSS ; ne lit pas cmdline/environ. Seuls les processus appartenant à l’utilisateur de l’agent sont listés. Le CPU par processus est normalisé par l’écart des compteurs CPU globaux, pas par un seul cœur. Les identités comprennent PID et startTicks. La fermeture ouvre un pidfd puis revérifie propriétaire, identité et protections avant SIGTERM ; aucun kill forcé ni privilège supplémentaire. Les processus disparus/changés sont refusés, avec 409 lorsque l’identité n’est plus valide.

DiskActivity suit les compteurs /proc/diskstats par major:minor reçu de lsblk. Les secteurs comptables valent 512 octets. Différences sur horloge monotone, inconnues au premier échantillon, après retrait ou remise à zéro ; activité plafonnée à 100 %. Inventaire des montages toutes les 15 s et débits à chaque collecte. Ne pas sommer aveuglément partitions et disques parents : seules les entrées d’inventaire existantes sont affichées.

MediaBridge utilise exclusivement des arguments structurés playerctl/pactl. Métadonnées limitées à titre/artiste/état ; pas d’URL de média ni d’image distante. Worker séparé pour ne pas bloquer CPU/RAM. Les actions ciblent un lecteur explicitement choisi et encore présent. Les clés opaques des flux audio changent avec leur identité ; l’inventaire est relu avant un changement de volume. Aucune saisie de commande libre.

AndroidViewModel conserve les préférences compact/maintien d’écran dans SharedPreferences privés. L’activité observe l’état dans STARTED et gère uniquement FLAG_KEEP_SCREEN_ON ; onStop annule le polling, invalide l’état connecté et retire le flag. Le flag n’est ajouté que si mode compact + préférence + connexion valide. Aucun WakeLock, réglage système ou service au premier plan supplémentaire.

Sources : [compteurs noyau Linux](https://docs.kernel.org/admin-guide/iostats.html), [signal.pidfd_send_signal](https://docs.python.org/3/library/signal.html#signal.pidfd_send_signal), [playerctl](https://github.com/altdesktop/playerctl), [spécification MPRIS](https://specifications.freedesktop.org/mpris/latest/Player_Interface.html).

## Interface 0.4.0

ControlDesign.kt centralise palette, typographie, surfaces, badges et jauges. Dashboard.kt porte la navigation et les vues de lecture ; OptionsUi.kt conserve les commandes, filtres et affichage compact. Le ViewModel et l’agent restent inchangés. Les animations interpolent les jauges vers une mesure reçue ; aucun compteur numérique ou pourcentage de progression fictif n’est généré. Les préférences de maintien d’écran et les confirmations de fermeture gardent leur logique précédente. Voir ui-0.4.md.

## Paysage 0.6.0

La fenêtre plus large que haute active une coque latérale et une grille calculée après réservation de la navigation. Les dimensions et l’échelle de police déterminent 1/2/4 colonnes ; les cartes conservent une largeur lisible. Portrait : mêmes composants, mêmes règles de densité. État de page et état de défilement sauvegardés par Compose, pas de verrouillage d’orientation dans MainActivity.

Le panneau Contrôle propose un deck réduit et LandscapeMediaConsole avec les mêmes méthodes du modèle (sélecteur MPRIS, précédent/play-pause/suivant, mute et volume). Aucune nouvelle commande agent. Le volume réellement reçu peut dépasser 100 %, reste affiché comme tel et n’est modifié que par action explicite. Les états indisponibles restent désactivés. CompactDashboard reste accessible volontairement.

Les scènes synthétiques sont limitées à src/debug et les scénarios à src/androidTest. Le modèle accepte un nom de préférences injecté ; le constructeur Android de production utilise toujours control-ui. La fixture ne démarre aucune connexion et ne lit aucune session utilisateur. Captures PixelCopy de sa seule fenêtre.
