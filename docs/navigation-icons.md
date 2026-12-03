# Icônes de navigation SonFire

Les icônes de navigation sont dessinées dans le code Compose (`SonFireNavIcon.kt`), sans fichier Flaticon, Lottie, police ni dépendance supplémentaire. Aucun crédit Flaticon ne s’applique à ces dessins originaux.

L’animation de sélection dure 240 ms : déplacement de la flèche, des curseurs ou des barres, ou apparition d’un détail selon l’onglet. Elle n’utilise aucune boucle et suit l’échelle de durée des animations Compose du système. Les couleurs proviennent du thème existant. Les libellés accessibles restent portés par les onglets ; les dessins sont décoratifs.

Cette modification concerne uniquement la navigation principale. Les autres icônes et les lecteurs restent inchangés. Une éventuelle intégration future de fichiers tiers exigera de vérifier séparément leur licence.

## Vérification du 7 novembre 2026

`./gradlew testDebugUnitTest lintDebug assembleDebug` : succès pour les deux applications. Aucun test connecté UTP exécuté. Les changements sont limités aux dessins de navigation et à leur appel. La fluidité visuelle des transitions sur appareil reste à évaluer.
