# AI-VOICE-REMOVER-PRO

Application Android de séparation audio par IA (Demucs). Le dépôt contient le projet Android Studio et une API Python FastAPI.

## Fonctions
- Import audio depuis le téléphone (MP3, WAV, FLAC, M4A, OGG, AAC selon FFmpeg).
- Séparation en quatre stems : voix, batterie, basse et autres instruments.
- Traitement Demucs `htdemucs` sur CPU.
- Téléchargement d'une archive ZIP contenant les pistes WAV.
- Interface sombre rouge/noir.

## Déploiement de l'API sur Render
Le fichier `render.yaml` décrit le service Docker. Demucs/PyTorch est lourd : prévoir une instance avec plusieurs Go de RAM (4 Go minimum recommandé, davantage pour les gros fichiers). Une instance gratuite peut ne pas suffire et le déploiement peut entraîner des frais. Vérifier le prix dans Render avant de créer/mettre à niveau une instance.

Après déploiement, copier l'URL HTTPS du service dans l'application.

## Ouvrir l'application
Ouvrir le dossier `android/` dans Android Studio, laisser Gradle synchroniser, puis lancer sur un appareil Android 8.0 ou plus récent. L'APK n'est pas précompilé dans ce dépôt : il est généré par Android Studio (`Build > Build APK(s)`).

## Limites
Le traitement audio se fait sur le serveur, pas directement sur le téléphone. Les fichiers sont temporaires sur le serveur et supprimés après le traitement. La qualité dépend du fichier source et du modèle Demucs; aucune séparation IA ne peut garantir une séparation parfaite.

## API
- `GET /health`
- `POST /separate` avec un champ multipart `file`; retourne un ZIP avec `vocals.wav`, `drums.wav`, `bass.wav`, `other.wav`.

Ne publiez jamais de clés ou de secrets dans le dépôt.