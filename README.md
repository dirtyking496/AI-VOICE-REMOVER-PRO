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

## Utilisation gratuite recommandée — Google Colab

Aucun serveur Render payant n'est nécessaire. Ouvrir directement le notebook :
[AI-VOICE-REMOVER-PRO — Google Colab](https://colab.research.google.com/github/dirtyking496/AI-VOICE-REMOVER-PRO/blob/main/colab/AI-VOICE-REMOVER-PRO-Colab.ipynb).

1. Dans Colab, choisir **Exécution → Modifier le type d'exécution → GPU** si un GPU gratuit est disponible.
2. Exécuter les cellules dans l'ordre.
3. Importer le ou les fichiers audio.
4. Choisir **2 pistes** pour obtenir voix + instrumental, ou **4 pistes** pour obtenir voix, batterie, basse et autres instruments.
5. Télécharger l'archive ZIP créée.

**Limites du gratuit :** Google décide de la disponibilité du GPU, les sessions peuvent expirer ou être interrompues et les quotas peuvent varier. Cette méthode traite les fichiers dans Colab; elle ne transforme pas Colab en API permanente pour l'interface web ou l'application Android.

## Serveur personnel (facultatif)

Le backend Docker dans `backend/` peut être lancé sur un ordinateur personnel ou un serveur que tu possèdes déjà. Il faut plusieurs Go de mémoire (4 Go minimum recommandé). Cela évite un abonnement d'hébergement tiers, mais l'ordinateur doit rester allumé et accessible pour recevoir les fichiers.

L'interface web conserve la connexion à une API personnelle comme option avancée. Le mode Colab gratuit fonctionne séparément et ne nécessite aucune adresse de serveur.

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
