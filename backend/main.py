import os, shutil, subprocess, tempfile, zipfile
from pathlib import Path
from fastapi import FastAPI, File, HTTPException, UploadFile
from fastapi.responses import FileResponse
from starlette.background import BackgroundTask

app = FastAPI(title="AI Voice Remover Pro API", version="1.0.0")
MAX_BYTES = int(os.getenv("MAX_UPLOAD_BYTES", str(150 * 1024 * 1024)))
ALLOWED = {".mp3", ".wav", ".flac", ".m4a", ".ogg", ".aac", ".wma", ".aiff"}

@app.get("/")
def root():
    return {"app": "AI-VOICE-REMOVER-PRO", "status": "online", "health": "/health"}

@app.get("/health")
def health():
    return {"ok": True}


@app.post("/remove-voice")
async def remove_voice(file: UploadFile = File(...)):
    """Retourne le mix instrumental WAV avec la voix retirée."""
    suffix = Path(file.filename or "audio").suffix.lower()
    if suffix not in ALLOWED:
        raise HTTPException(415, "Format audio non pris en charge")
    work = Path(tempfile.mkdtemp(prefix="voice-remover-"))
    try:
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
        output = work / "separated"
        cmd = ["python", "-m", "demucs", "-n", "htdemucs", "--two-stems=vocals", "--device", "cpu", "-o", str(output), str(source)]
        try:
            result = subprocess.run(cmd, capture_output=True, text=True, timeout=int(os.getenv("PROCESS_TIMEOUT", "7200")))
        except subprocess.TimeoutExpired:
            raise HTTPException(504, "Le traitement a dépassé le délai autorisé")
        if result.returncode != 0:
            raise HTTPException(500, (result.stderr or result.stdout or "Erreur Demucs")[-2500:])
        instrumental = output / "htdemucs" / source.stem / "no_vocals.wav"
        if not instrumental.exists():
            raise HTTPException(500, "La piste instrumentale n'a pas été générée")
        return FileResponse(instrumental, media_type="audio/wav", filename=f"{source.stem}_instrumental.wav", background=BackgroundTask(shutil.rmtree, work, ignore_errors=True))
    except HTTPException:
        shutil.rmtree(work, ignore_errors=True)
        raise
    except Exception as exc:
        shutil.rmtree(work, ignore_errors=True)
        raise HTTPException(500, f"Erreur interne : {exc}")

@app.post("/separate")
async def separate(file: UploadFile = File(...)):
    suffix = Path(file.filename or "audio").suffix.lower()
    if suffix not in ALLOWED:
        raise HTTPException(415, "Format audio non pris en charge")
    work = Path(tempfile.mkdtemp(prefix="voice-remover-"))
    try:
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
        output = work / "separated"
        cmd = ["python", "-m", "demucs", "-n", "htdemucs", "--device", "cpu", "-o", str(output), str(source)]
        try:
            result = subprocess.run(cmd, capture_output=True, text=True, timeout=int(os.getenv("PROCESS_TIMEOUT", "7200")))
        except subprocess.TimeoutExpired:
            raise HTTPException(504, "Le traitement a dépassé le délai autorisé")
        if result.returncode != 0:
            detail = (result.stderr or result.stdout or "Erreur Demucs")[-2500:]
            raise HTTPException(500, detail)
        stem_dir = output / "htdemucs" / source.stem
        names = ["vocals", "drums", "bass", "other"]
        missing = [name for name in names if not (stem_dir / f"{name}.wav").exists()]
        if missing:
            raise HTTPException(500, "Pistes manquantes : " + ", ".join(missing))
        archive = work / "AI-VOICE-REMOVER-PRO-stems.zip"
        with zipfile.ZipFile(archive, "w", compression=zipfile.ZIP_DEFLATED) as z:
            for name in names:
                z.write(stem_dir / f"{name}.wav", f"{name}.wav")
        return FileResponse(archive, media_type="application/zip", filename=archive.name,
                            background=BackgroundTask(shutil.rmtree, work, ignore_errors=True))
    except HTTPException:
        shutil.rmtree(work, ignore_errors=True)
        raise
    except Exception as exc:
        shutil.rmtree(work, ignore_errors=True)
        raise HTTPException(500, f"Erreur interne : {exc}")
