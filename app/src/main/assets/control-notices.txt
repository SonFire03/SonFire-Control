# Composants SonFire Control 0.5.3

Composants Android directs : AndroidX Core KTX 1.13.1 ; Activity Compose 1.9.3 ; Lifecycle ViewModel Compose et Runtime Compose 2.8.7 ; Compose UI 1.7.4 ; Material 3 1.3.0 ; Kotlin Coroutines Android 1.9.0. Kotlin et plugin Compose : 2.0.21. Licences Apache-2.0 pour ces projets. Des dépendances AndroidX transitives sont également incluses par Gradle ; les versions résolues peuvent être inspectées avec `./gradlew :app:dependencies --configuration debugRuntimeClasspath`. Ce fichier n’est pas présenté comme un audit exhaustif des notices transitives.

Outils de compilation : Gradle Wrapper 8.7 (Apache-2.0), Android Gradle Plugin 8.6.1 ; JUnit 4.13.2 (EPL-1.0, tests seulement, non intégré à l’APK). [Texte Apache-2.0](docs/licenses/Apache-2.0.txt).

L’agent utilise uniquement la bibliothèque standard Python. Python, OpenSSL, ADB, pactl et nvidia-smi sont des programmes externes de la machine et ne sont pas redistribués dans l’APK. L’agent ne contient ni yt-dlp ni FFmpeg et ne reprend pas les binaires du downloader. Aucune image ou police tierce ajoutée ; icône vectorielle créée pour ce projet.

Depuis la 0.2.0, lsblk (util-linux) et Codex CLI sont également des programmes externes du PC, non embarqués ni redistribués avec le projet ou l’APK. Aucune nouvelle dépendance Android n’a été ajoutée. Les pictogrammes des quatre onglets sont des vecteurs créés dans les ressources du projet.

0.3.0 : playerctl 2.4.1 et pactl 17.0 observés sur le PC, programmes externes non embarqués dans l’APK. Le test MPRIS optionnel utilise dbus-python et PyGObject déjà installés ; ces bibliothèques ne sont pas redistribuées par le projet, et leurs versions/licences transitives n’ont pas fait l’objet d’un audit dans cette session. Aucune nouvelle dépendance Android ou bibliothèque Python de production installée.

0.5.3 : refonte Compose avec police système et vecteurs locaux créés pour le projet. Aucune bibliothèque, police, image, dépendance ni binaire tiers supplémentaire distribué.

Les icônes calculatrice et son du deck 0.5.3 sont des dessins vectoriels originaux dans les ressources Android. Aucune ressource Flaticon ni nouvelle dépendance distribuée pour ce deck.

## Logos de raccourcis — Simple Icons

Google Chrome, GitHub, YouTube : chemins vectoriels provenant du dépôt Simple Icons, commit `e451c581fccb01b56f47e1a77292bdd1fd95b1a4`, convertis de SVG en VectorDrawable. Projet sous CC0-1.0 ; copie de la licence et fichiers sources dans `docs/brand-icons/`. Les droits des marques restent à leurs titulaires. Usage pour identifier les destinations, sans affiliation. Aucun crédit ajouté à l’interface.

## Icônes Its Hover — 0.5.4

Copyright 2026 itshover. Apache-2.0. Tracés modifiés pour un rendu natif Compose. Révision 98237f797ee2bae270ca61d95527b14e201f69e8. Licence intégrale et provenance embarquées dans assets/third_party/itshover ; voir docs/itshover.md. Les mentions antérieures d’icônes originales décrivent les anciennes versions. Les ressources Flaticon déjà distribuées conservent leurs crédits.
