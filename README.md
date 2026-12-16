# AI-VOICE-REMOVER-PRO

Application de séparation audio par IA (Demucs), avec interface Web, application Android et installateur Windows. L'application Android inclut aussi SylvainIA, un assistant conversationnel pour l'utilisation et le dépannage audio.

## Architecture

- **Web (Vercel)** : interface statique légère à la racine (index.html).
- **API IA (Render ou autre serveur Docker/Python)** : code dans backend/; Demucs traite l'audio et le point de terminaison SylvainIA relaie les conversations au fournisseur IA.
- **Android** : projet Android Studio dans android/; l'application envoie l'audio et les messages à l'API.
- **Windows** : application de bureau et script d'installateur dans windows/.

## Déploiement Web sur Vercel

Connecter le dépôt GitHub dirtyking496/AI-VOICE-REMOVER-PRO à un projet Vercel. Garder le répertoire racine à la racine du dépôt et laisser le framework sur Other / aucun framework. Vercel sert directement index.html.

## Déploiement de l'API IA

Le fichier render.yaml décrit un service Docker utilisant backend/Dockerfile. Le traitement Demucs utilise le CPU et demande plusieurs Go de RAM; vérifier les limites et le prix du fournisseur d'hébergement.

Après déploiement, copier l'URL HTTPS du service dans l'application Android.

### Configuration de SylvainIA

Dans les variables d'environnement du service Render, ajouter :

- `OPENAI_API_KEY` : clé API du fournisseur compatible OpenAI.
- `OPENAI_MODEL` : facultatif; valeur par défaut `gpt-4o-mini`.
- `OPENAI_BASE_URL` : facultatif; par défaut `https://api.openai.com/v1/chat/completions`.

La clé API doit rester uniquement dans les variables d'environnement du serveur. Ne jamais la mettre dans l'APK, dans le code Android ou dans GitHub. SylvainIA répond en français et aide principalement avec l'application et le traitement audio.

## Fonctions audio

- Retirer la voix et exporter le mix instrumental en WAV.
- Séparer en quatre pistes : voix, batterie, basse et autres instruments.
- Formats : MP3, WAV, FLAC, M4A, OGG, AAC, WMA et AIFF (selon FFmpeg).
- Modèle Demucs htdemucs sur CPU.
- Limite d'envoi API par défaut : 150 Mo.

## API

- `GET /health`
- `POST /remove-voice` avec un champ multipart `file` : retourne un WAV instrumental.
- `POST /separate` avec un champ multipart `file` : retourne un ZIP avec vocals.wav, drums.wav, bass.wav et other.wav.
- `POST /sylvainia/chat` avec un tableau de messages `role/content` : retourne `{"reply":"..."}`.

## Android

Ouvrir le dossier `android/` dans Android Studio, laisser Gradle terminer la synchronisation, puis lancer sur Android 8.0 ou plus récent. Le traitement audio et les réponses de SylvainIA nécessitent un serveur HTTPS actif.

Un workflow GitHub Actions construit automatiquement un APK debug lorsque les fichiers Android changent sur une branche qui déclenche le workflow. L'APK est publié comme artefact du workflow.

## Windows

Voir `windows/README.md` pour lancer l'application et générer l'installateur.
