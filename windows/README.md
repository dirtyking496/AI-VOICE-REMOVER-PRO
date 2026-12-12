# AI VOICE REMOVER PRO — Windows

Application de bureau Windows 10/11 64 bits. Le moteur Demucs traite les fichiers localement : aucun compte, API ou serveur payant n'est requis après installation.

## Fonctions
- Retirer la voix et exporter l'instrumental en WAV PCM 24 bits.
- Séparer voix, batterie, basse et autres instruments en quatre WAV.
- Détection CUDA NVIDIA si disponible; sinon traitement CPU. Les GPU AMD sont actuellement traités via CPU (pas d'accélération AMD garantie).
- Les modèles Demucs sont téléchargés au premier traitement et nécessitent Internet à ce moment-là.

## Construire
Le workflow GitHub Actions `Build Windows installer` construit l'installateur. Dans GitHub > Actions, lancer ce workflow et télécharger l'artefact `AI-VOICE-REMOVER-PRO-Windows-Installer`.

L'installateur est x64 et volumineux en raison de PyTorch. Il n'est pas encore signé numériquement. Tester sur Windows 10/11 avant distribution publique.
