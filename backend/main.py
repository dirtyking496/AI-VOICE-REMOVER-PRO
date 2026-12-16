import json
import os, shutil, subprocess, tempfile, zipfile
from pathlib import Path
from urllib.request import Request as UrlRequest, urlopen
from urllib.error import HTTPError, URLError
from fastapi import FastAPI, File, HTTPException, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import FileResponse
from pydantic import BaseModel, Field
from starlette.background import BackgroundTask

app = FastAPI(title="AI Voice Remover Pro API", version="1.2.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["GET", "POST", "OPTIONS"],
    allow_headers=["*"],
)
MAX_BYTES = int(os.getenv("MAX_UPLOAD_BYTES", str(150 * 1024 * 1024)))
ALLOWED = {".mp3", ".wav", ".flac", ".m4a", ".ogg", ".aac", ".wma", ".aiff"}

@app.get("/")
def root():
    return {"app": "AI-VOICE-REMOVER-PRO", "status": "online", "health": "/health", "assistant": "/sylvainia/chat"}

@app.get("/health")
def health():
    return {"ok": True}

class ChatMessage(BaseModel):
    role: str
    content: str = Field(min_length=1, max_length=4000)

class ChatRequest(BaseModel):
    messages: list[ChatMessage] = Field(min_length=1, max_length=20)

@app.post("/sylvainia/chat")
def sylvainia_chat(payload: ChatRequest):
    """Relais sécurisé : la clé du fournisseur IA reste dans les variables Render."""
    api_key = os.getenv("OPENAI_API_KEY", "").strip()
    if not api_key:
        raise HTTPException(503, "SylvainIA n'est pas configuré : ajoute OPENAI_API_KEY dans les variables d'environnement Render.")
    history = []
    for item in payload.messages:
        if item.role not in ("user", "assistant"):
            raise HTTPException(400, "Rôle de message invalide.")
        history.append({"role": item.role, "content": item.content})
    body = {
        "model": os.getenv("OPENAI_MODEL", "gpt-4o-mini"),
        "messages": [
            {"role": "system", "content": (
                "Tu es SylvainIA, l'assistant intégré à AI-VOICE-REMOVER-PRO. "
                "Réponds en français clair et québécois naturel, avec des étapes pratiques. "
                "Aide surtout avec le retrait de voix, la séparation Demucs, les pistes vocals/drums/bass/other, "
                "les formats audio, l'importation et l'exportation, Android et le dépannage de l'application. "
                "N'affirme jamais avoir traité un fichier, modifié un compte ou déployé un serveur si ce n'est pas vrai. "
                "Si une information manque, demande-la simplement. Ne demande jamais à l'utilisateur de coller une clé secrète dans le clavardage."
            )}
        ] + history,
        "temperature": 0.5,
        "max_tokens": 700
    }
    endpoint = os.getenv("OPENAI_BASE_URL", "https://api.openai.com/v1/chat/completions").strip()
    request = UrlRequest(
        endpoint,
        data=json.dumps(body).encode("utf-8"),
        headers={"Authorization": f"Bearer {api_key}", "Content-Type": "application/json"},
        method="POST"
    )
    try:
        with urlopen(request, timeout=60) as response:
            result = json.loads(response.read().decode("utf-8"))
        answer = result["choices"][0]["message"]["content"].strip()
        if not answer:
            raise ValueError("Réponse vide")
        return {"reply": answer}
    except HTTPError as exc:
        detail = exc.read().decode("utf-8", errors="replace")[:500]
        raise HTTPException(502, f"Le fournisseur IA a répondu {exc.code}: {detail}")
    except (URLError, TimeoutError):
        raise HTTPException(504, "SylvainIA ne répond pas pour le moment. Réessaie dans quelques instants.")
    except (KeyError, IndexError, ValueError, json.JSONDecodeError):
        raise HTTPException(502, "Réponse invalide du fournisseur IA.")

def _validate_file(file: UploadFile):
    suffix = Path(file.filename or "audio").suffix.lower()
    if suffix not in ALLOWED:
        raise HTTPException(415, "Format audio non pris en charge")
    return suffix

async def _save_upload(file: UploadFile, work: Path, suffix: str):
    source = work / f"input{suffix}"
    size = 0
    with source.open("wb") as out:
        while chunk := await file.read(1024 * 1024):
            size += len(chunk)
            if size > MAX_BYTES:
                raise HTTPException(413, "Fichier trop volumineux")
            out.write(chunk)
    await file.close()
    if size == 0:
        raise HTTPException(400, "Fichier vide")
    return source

def _run_demucs(source: Path, output: Path, two_stems: bool = False):
    cmd = ["python", "-m", "demucs", "-n", "htdemucs"]
    if two_stems:
        cmd.append("--two-stems=vocals")
    cmd += ["--device", "cpu", "-o", str(output), str(source)]
    try:
        result = subprocess.run(
            cmd, capture_output=True, text=True,
            timeout=int(os.getenv("PROCESS_TIMEOUT", "7200"))
        )
    except subprocess.TimeoutExpired:
        raise HTTPException(504, "Le traitement a dépassé le délai autorisé")
    if result.returncode != 0:
        detail = (result.stderr or result.stdout or "Erreur Demucs")[-2500:]
        raise HTTPException(500, detail)

@app.post("/remove-voice")
async def remove_voice(file: UploadFile = File(...)):
    """Retourne le mix instrumental WAV avec la voix retirée."""
    suffix = _validate_file(file)
    work = Path(tempfile.mkdtemp(prefix="voice-remover-"))
    try:
        source = await _save_upload(file, work, suffix)
        output = work / "separated"
        _run_demucs(source, output, two_stems=True)
        instrumental = output / "htdemucs" / source.stem / "no_vocals.wav"
        if not instrumental.exists():
            raise HTTPException(500, "La piste instrumentale n'a pas été générée")
        return FileResponse(
            instrumental, media_type="audio/wav",
            filename=f"{source.stem}_instrumental.wav",
            background=BackgroundTask(shutil.rmtree, work, ignore_errors=True)
        )
    except HTTPException:
        shutil.rmtree(work, ignore_errors=True)
        raise
    except Exception as exc:
        shutil.rmtree(work, ignore_errors=True)
        raise HTTPException(500, f"Erreur interne : {exc}")

@app.post("/separate")
async def separate(file: UploadFile = File(...)):
    """Retourne une archive ZIP contenant voix, batterie, basse et autres instruments."""
    suffix = _validate_file(file)
    work = Path(tempfile.mkdtemp(prefix="voice-remover-"))
    try:
        source = await _save_upload(file, work, suffix)
        output = work / "separated"
        _run_demucs(source, output)
        stem_dir = output / "htdemucs" / source.stem
        names = ["vocals", "drums", "bass", "other"]
        missing = [name for name in names if not (stem_dir / f"{name}.wav").exists()]
        if missing:
            raise HTTPException(500, "Pistes manquantes : " + ", ".join(missing))
        archive = work / "AI-VOICE-REMOVER-PRO-stems.zip"
        with zipfile.ZipFile(archive, "w", compression=zipfile.ZIP_DEFLATED) as z:
            for name in names:
                z.write(stem_dir / f"{name}.wav", f"{name}.wav")
        return FileResponse(
            archive, media_type="application/zip", filename=archive.name,
            background=BackgroundTask(shutil.rmtree, work, ignore_errors=True)
        )
    except HTTPException:
        shutil.rmtree(work, ignore_errors=True)
        raise
    except Exception as exc:
        shutil.rmtree(work, ignore_errors=True)
        raise HTTPException(500, f"Erreur interne : {exc}")
