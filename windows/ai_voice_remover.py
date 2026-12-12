import os, sys, threading, traceback, subprocess, tempfile
from pathlib import Path
import tkinter as tk
from tkinter import filedialog, messagebox, ttk
import torch
import soundfile as sf
import numpy as np
from demucs.separate import main as demucs_main

APP = "AI VOICE REMOVER PRO"
def run_demucs(source, outdir, device, status):
    old_argv = sys.argv[:]
    try:
        sys.argv = ["demucs", "-n", "htdemucs", "--device", device, "-o", str(outdir), str(source)]
        demucs_main()
    finally:
        sys.argv = old_argv
    stem = outdir / "htdemucs" / Path(source).stem
    for name in ("vocals", "drums", "bass", "other"):
        if not (stem / (name + ".wav")).exists():
            raise RuntimeError("Piste manquante : " + name)
    return stem

class App:
    def __init__(self, root):
        self.root=root; root.title(APP); root.geometry("650x440"); root.minsize(560,380); root.configure(bg="#101010")
        self.source=None; self.output=Path.home()/"Music"/"AI-VOICE-REMOVER-PRO"; self.output.mkdir(parents=True,exist_ok=True)
        tk.Label(root,text=APP,font=("Segoe UI",22,"bold"),fg="#ff3948",bg="#101010").pack(pady=(22,4))
        tk.Label(root,text="Séparation musicale par IA • traitement local",fg="#dddddd",bg="#101010").pack(pady=(0,20))
        self.file_label=tk.Label(root,text="Aucun fichier audio sélectionné",fg="#cccccc",bg="#242424",wraplength=580,padx=12,pady=14)
        self.file_label.pack(fill="x",padx=24)
        self.btn(root,"CHOISIR UN FICHIER AUDIO",self.pick).pack(fill="x",padx=24,pady=10)
        self.btn(root,"RETIRER LA VOIX • EXPORTER L'INSTRUMENTAL",lambda:self.start("instrumental")).pack(fill="x",padx=24,pady=6)
        self.btn(root,"SÉPARER EN 4 PISTES",lambda:self.start("stems")).pack(fill="x",padx=24,pady=6)
        self.status=tk.StringVar(value="Prêt. Le premier traitement peut télécharger le modèle IA.")
        tk.Label(root,textvariable=self.status,fg="#eeeeee",bg="#101010",wraplength=590).pack(padx=24,pady=14)
        self.progress=ttk.Progressbar(root,mode="indeterminate"); self.progress.pack(fill="x",padx=24,pady=4)
        tk.Label(root,text="Les fichiers restent sur cet ordinateur. Aucune API ni serveur payant requis.",fg="#888888",bg="#101010",wraplength=590).pack(pady=10)
    def btn(self,parent,text,fn):
        return tk.Button(parent,text=text,command=fn,bg="#a7192b",fg="white",activebackground="#d52b3d",activeforeground="white",relief="flat",font=("Segoe UI",10,"bold"),pady=12)
    def pick(self):
        p=filedialog.askopenfilename(filetypes=[("Fichiers audio","*.mp3 *.wav *.flac *.m4a *.ogg *.aac *.wma *.aiff"),("Tous les fichiers","*.*")])
        if p: self.source=Path(p); self.file_label.config(text=p)
    def start(self,mode):
        if not self.source: messagebox.showwarning(APP,"Choisis d'abord un fichier audio."); return
        self.progress.start(12); self.status.set("Analyse IA en cours… Ne ferme pas l'application.")
        threading.Thread(target=self.process,args=(mode,),daemon=True).start()
    def process(self,mode):
        try:
            device="cuda" if torch.cuda.is_available() else "cpu"
            stem=run_demucs(self.source,self.output/"separated",device,self.status)
            if mode=="stems":
                dest=self.output/(self.source.stem+"_4_pistes")
                dest.mkdir(exist_ok=True)
                for n in ("vocals","drums","bass","other"):
                    import shutil; shutil.copy2(stem/(n+".wav"),dest/(n+".wav"))
                msg="Quatre pistes WAV enregistrées dans : "+str(dest)
            else:
                arrays=[]; sr=None
                for n in ("drums","bass","other"):
                    data,rate=sf.read(stem/(n+".wav"),dtype="float32",always_2d=True)
                    if sr is None: sr=rate
                    if rate!=sr: raise RuntimeError("Fréquences audio incompatibles.")
                    arrays.append(data)
                length=min(map(len,arrays)); mix=sum(a[:length] for a in arrays)
                peak=np.max(np.abs(mix))
                if peak>1: mix=mix/peak*0.99
                dest=self.output/(self.source.stem+"_instrumental.wav")
                sf.write(dest,mix,sr,subtype="PCM_24")
                msg="Musique sans voix exportée : "+str(dest)
            self.root.after(0,lambda:self.done(msg))
        except Exception as e:
            detail=str(e)
            self.root.after(0,lambda:self.fail(detail))
    def done(self,msg):
        self.progress.stop(); self.status.set(msg); messagebox.showinfo(APP,msg)
    def fail(self,msg):
        self.progress.stop(); self.status.set("Erreur : "+msg); messagebox.showerror(APP,msg)
if __name__=="__main__":
    root=tk.Tk(); App(root); root.mainloop()
