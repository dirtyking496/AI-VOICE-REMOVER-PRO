# AI-VOICE-REMOVER-PRO

Application de séparation audio par IA (Demucs), avec interface Web, application Android et installateur Windows.

## Architecture

- **Web (Vercel)** : interface statique légère à la racine (index.html). Aucun paquet PyTorch/Demucs n'est installé sur Vercel.
- **API IA (Render ou autre serveur Docker/Python)** : code dans backend/; c'est ici que Demucs et PyTorch sont installés et exécutés.
- **Android** : projet Android Studio dans android/; l'application envoie l'audio à l'API IA.
- **Windows** : application de bureau et script d'installateur dans windows/.

## Déploiement Web sur Vercel

Connecter le dépôt GitHub dirtyking496/AI-VOICE-REMOVER-PRO à un projet Vercel. Garder le répertoire racine du projet à la racine du dépôt. Laisser le framework sur Other / aucun framework, sans commande d'installation Python ni commande de build. Vercel sert directement index.html.

L'interface Web demande l'URL HTTPS du serveur IA et la mémorise sur l'appareil.

## Déploiement de l'API IA

Le fichier render.yaml décrit un service Docker utilisant backend/Dockerfile. Il faut une instance avec plusieurs Go de RAM (4 Go minimum recommandé, davantage pour les gros fichiers). Le traitement Demucs peut entraîner des frais d'hébergement : vérifier le prix du plan avant de créer ou mettre à niveau une instance.

Après déploiement, copier l'URL HTTPS du service dans l'interface Web ou dans l'application Android.

## Fonctions

- Retirer la voix et exporter le mix instrumental en WAV.
- Séparer en quatre pistes : voix, batterie, basse et autres instruments.
- Formats audio : MP3, WAV, FLAC, M4A, OGG, AAC, WMA et AIFF (selon FFmpeg).
- Modèle Demucs htdemucs sur CPU.
- Limite d'envoi API par défaut : 150 Mo.

## API

- GET /health
- POST /remove-voice avec un champ multipart file : retourne un WAV instrumental.
- POST /separate avec un champ multipart file : retourne un ZIP avec vocals.wav, drums.wav, bass.wav, other.wav.

L'API autorise les requêtes CORS depuis l'interface Web. Ne publiez jamais de clés ou de secrets dans le dépôt.

## Android

Ouvrir le dossier android/ dans Android Studio, laisser Gradle synchroniser, puis lancer sur Android 8.0 ou plus récent. Le traitement IA se fait sur le serveur, pas directement sur le téléphone.

## Windows

Voir windows/README.md pour lancer l'application et générer l'installateur.
