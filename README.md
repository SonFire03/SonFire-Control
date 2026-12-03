<p align="center">
  <img src="docs/assets/sonfire-control.svg" alt="" width="860">
</p>

<h1 align="center">SonFire Control</h1>
<p align="center"><strong>Ton téléphone Android devient un tableau de bord pour ton PC Linux.</strong><br>
Surveille la machine, ajuste le son et pilote les commandes courantes, depuis une connexion USB chiffrée.</p>

<p align="center">
  <a href="https://github.com/SonFire03/SonFire-Control/releases/latest"><strong>Télécharger l’APK</strong></a> ·
  <a href="https://www.virustotal.com/gui/file/c8b05fe470a2ad60e84ed02d617ce05dbe3c195979be3348e92900c99425924e">Analyse VirusTotal</a> ·
  <a href="docs/guide.md">Guide technique</a> ·
  <a href="LICENSE">Licence MIT</a>
</p>

**Android 8+ · Agent Linux en Python · USB avec ADB · Kotlin et Jetpack Compose**

## Aperçu

[![Démo SonFire Control : confirmation de l’appairage USB, puis réglage du volume d’un lecteur fictif.](docs/demo/sonfire-control-demo.gif)](docs/demo/sonfire-control-demo.mp4)

*15 secondes, sans son. La fenêtre d’appairage est isolée et les données affichées sont fictives.* [Version MP4](docs/demo/sonfire-control-demo.mp4)

- **Surveiller** le CPU, la mémoire, le GPU, les disques, le réseau et les capteurs disponibles.
- **Piloter** le son par application, les commandes multimédias et les actions de session confirmées depuis Android.
- **Consulter** les quotas et l’activité Codex si le CLI Codex est installé et connecté sur le PC.

<details>
<summary>Voir les autres écrans</summary>

**Supervision** : [Tableau de bord](docs/captures/apercu.png) · [Disques](docs/captures/disques.png) · [Capteurs](docs/captures/capteurs.png) · [Processus](docs/captures/processus.png)

**Pilotage** : [Vue Contrôle](docs/captures/controle.png) · [Commandes système](docs/captures/commandes.png) · [Mixeur audio](docs/captures/mixeur.png)

**Suivi** : [Vue Codex](docs/captures/codex.png)

</details>

## Démarrage rapide

1. **Android :** installe l’APK signée depuis la [dernière release](https://github.com/SonFire03/SonFire-Control/releases/latest).
2. **Linux :** installe Python 3.10+, OpenSSL et ADB. Branche ton téléphone en USB et autorise le débogage pour ton PC de confiance.
3. **Depuis la racine du dépôt :** lance la commande ci-dessous sans `sudo`, puis confirme l’appairage sur ton téléphone.

```bash
git clone https://github.com/SonFire03/SonFire-Control.git
cd SonFire-Control
./run.sh
```

Si tu avais installé une APK de développement, la version officielle a une autre signature et ne peut pas la remplacer directement. Consulte les [notes de la release 0.7.0](https://github.com/SonFire03/SonFire-Control/releases/tag/v0.7.0) avant toute désinstallation.

## Compatibilité

| Statut | Ce que cela veut dire |
| --- | --- |
| **Pris en charge** | Android 8 ou plus (API 26), PC Linux avec Python 3.10+, OpenSSL et ADB, câble USB de données. |
| **Testé sur appareil** | Appairage confirmé à l’écran et connexion USB chiffrée établie sur un téléphone Android, avec une variante de test séparée. |
| **À vérifier sur appareil** | Installation propre de l’APK de distribution, validation sur Android 8 à 12 et essais sur d’autres téléphones et distributions Linux. |

## Sécurité et téléchargement

L’agent écoute sur la machine locale, sans écouteur réseau ni repli Wi-Fi automatique. L’appairage utilise USB, TLS et un jeton de session ; toute nouvelle paire d’identifiants demande une confirmation sur le téléphone. Le panneau Codex, facultatif, passe par le CLI du PC pour lire les compteurs.

Pour l’APK **0.7.0** : [empreinte SHA-256](https://github.com/SonFire03/SonFire-Control/releases/download/v0.7.0/SHA256SUMS.txt) · [rapport VirusTotal](https://www.virustotal.com/gui/file/c8b05fe470a2ad60e84ed02d617ce05dbe3c195979be3348e92900c99425924e). Le rapport concerne cette APK précise.

## Documentation

[Guide et historique technique](docs/guide.md) · [Architecture](docs/architecture.md) · [Tests et limites](docs/testing.md)

Code sous [licence MIT](LICENSE). Les composants tiers conservent leurs [licences et mentions](THIRD_PARTY_NOTICES.md).
