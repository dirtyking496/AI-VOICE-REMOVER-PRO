package com.aivoiceremoverpro

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private val pickAudio = 10
    private val saveZip = 11
    private val saveInstrumental = 12
    private val client = OkHttpClient.Builder().connectTimeout(30, TimeUnit.SECONDS).readTimeout(2, TimeUnit.HOURS).writeTimeout(30, TimeUnit.MINUTES).build()
    private lateinit var status: TextView
    private lateinit var server: EditText
    private var selected: Uri? = null
    private var resultFile: File? = null
    private var instrumentalFile: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(12,12,12); window.navigationBarColor = Color.BLACK
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 28, 24, 24); setBackgroundColor(Color.rgb(12,12,12)) }
        val title = TextView(this).apply { text = "AI VOICE\nREMOVER PRO"; textSize = 29f; setTextColor(Color.rgb(255,55,65)); gravity = Gravity.CENTER; setPadding(0,20,0,24); typeface = android.graphics.Typeface.DEFAULT_BOLD }
        root.addView(title, LinearLayout.LayoutParams(-1, -2))
        val help = makeButton("ⓘ  AIDE • COMPATIBILITÉ ET LIMITES") {
            android.app.AlertDialog.Builder(this)
                .setTitle("AI Voice Remover Pro — Aide")
                .setMessage(
                    "INSTALLATION ET COMPATIBILITÉ\n" +
                    "• Android 8.0 (API 26) ou plus récent.\n" +
                    "• Le projet Android se trouve dans le dossier android/.\n" +
                    "• Pour créer l’APK : ouvrir android/ dans Android Studio, laisser Gradle terminer la synchronisation, puis choisir Build > Build APK(s).\n" +
                    "• Aucun APK précompilé n’est fourni dans le dépôt : Android Studio doit le générer.\n\n" +
                    "CONDITIONS D’UTILISATION\n" +
                    "• Une connexion Internet est obligatoire. Le traitement IA s’effectue sur le serveur, pas directement sur le téléphone.\n" +
                    "• Une adresse HTTPS valide de l’API doit être saisie dans l’application.\n" +
                    "• Le serveur doit être démarré et accessible pour effectuer une séparation.\n\n" +
                    "LIMITES ACTUELLES\n" +
                    "• Taille maximale d’envoi côté API : 150 Mo.\n" +
                    "• Le traitement peut prendre plusieurs minutes selon la durée du morceau, la charge et les ressources du serveur.\n" +
                    "• Le traitement peut échouer si le serveur manque de mémoire, de temps ou de ressources CPU.\n" +
                    "• Formats acceptés par l’API : MP3, WAV, FLAC, M4A, OGG, AAC, WMA et AIFF.\n" +
                    "• Les quatre pistes générées sont : voix, batterie, basse et autres instruments.\n" +
                    "• L’application ne fonctionne pas hors ligne."
                )
                .setPositiveButton("Compris", null)
                .show()
        }
        root.addView(help)
        server = EditText(this).apply { setText(prefs.getString("server", "")); hint = "URL HTTPS de ton serveur Render"; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE); setSingleLine(true); setPadding(14,12,14,12); setBackgroundColor(Color.rgb(35,35,35)) }
        root.addView(server, LinearLayout.LayoutParams(-1,-2))
        val choose = makeButton("1  •  IMPORTER UN FICHIER AUDIO") { val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type = "audio/*"; addCategory(Intent.CATEGORY_OPENABLE) }; startActivityForResult(i,pickAudio) }
        root.addView(choose)
        root.addView(makeButton("2  •  RETIRER LA VOIX — GARDER LA MUSIQUE") { removeVoice() })
        val process = makeButton("3  •  SÉPARER EN 4 PISTES IA") { separate() }
        root.addView(process)
        root.addView(makeButton("4  •  ENREGISTRER LA MUSIQUE SANS VOIX") {
            instrumentalFile?.let { val i=Intent(Intent.ACTION_CREATE_DOCUMENT).apply { type="audio/wav"; putExtra(Intent.EXTRA_TITLE,it.name) }; startActivityForResult(i,saveInstrumental) } ?: toast("Retire d'abord la voix")
        })
        val save = makeButton("3  •  ENREGISTRER LES 4 PISTES") { resultFile?.let { val i=Intent(Intent.ACTION_CREATE_DOCUMENT).apply { type="application/zip"; putExtra(Intent.EXTRA_TITLE,it.name) }; startActivityForResult(i,saveZip) } ?: toast("Fais d'abord une séparation") }
        root.addView(save)
        status = TextView(this).apply { text = "Prêt. Choisis un fichier audio."; textSize=15f; setTextColor(Color.LTGRAY); setPadding(4,24,4,0) }
        root.addView(status)
        val note = TextView(this).apply { text="Sortie : voix • batterie • basse • autres instruments\nLe traitement IA nécessite une connexion Internet."; setTextColor(Color.GRAY); textSize=13f; setPadding(4,22,4,0) }
        root.addView(note)
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun makeButton(label: String, action: () -> Unit) = Button(this).apply {
        text=label; setTextColor(Color.WHITE); setBackgroundColor(Color.rgb(170,20,32)); isAllCaps=false
        val p=LinearLayout.LayoutParams(-1,-2); p.topMargin=16; layoutParams=p; setOnClickListener { action() }
    }
    private fun toast(s:String) = Toast.makeText(this,s,Toast.LENGTH_LONG).show()

    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=Activity.RESULT_OK || data?.data==null) return
        if(requestCode==pickAudio){ selected=data.data; status.text="Fichier sélectionné : ${selected}" }
        if(requestCode==saveZip || requestCode==saveInstrumental){
            val source = if(requestCode==saveZip) resultFile else instrumentalFile
            try { contentResolver.openOutputStream(data.data!!)?.use { out -> source?.inputStream()?.use { it.copyTo(out) } }; status.text="Fichier enregistré sur le téléphone."; toast("Enregistrement terminé") } catch(e:Exception){ toast("Erreur : ${e.message}") }
        }
        if(requestCode==saveZip){
            val uri=data.data!!; try { contentResolver.openOutputStream(uri)?.use { out -> resultFile?.inputStream()?.use { it.copyTo(out) } }; status.text="Archive enregistrée sur le téléphone."; toast("Enregistrement terminé") } catch(e:Exception){ toast("Erreur d'enregistrement : ${e.message}") }
        }
    }

    private fun audioUploadName(uri: Uri): String {
        var name: String? = null
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) name = cursor.getString(0)
        }
        if (!name.isNullOrBlank() && name!!.contains(".") && !name!!.endsWith(".")) return name!!
        val extension = when (contentResolver.getType(uri)?.lowercase()) {
            "audio/mpeg", "audio/mp3" -> "mp3"
            "audio/wav", "audio/x-wav", "audio/wave" -> "wav"
            "audio/flac", "audio/x-flac" -> "flac"
            "audio/mp4", "audio/x-m4a" -> "m4a"
            "audio/ogg", "application/ogg" -> "ogg"
            "audio/aac", "audio/aacp" -> "aac"
            "audio/x-ms-wma" -> "wma"
            "audio/aiff", "audio/x-aiff" -> "aiff"
            else -> "wav"
        }
        return "audio_upload.$extension"
    }


    private fun removeVoice() {
        val uri=selected ?: run { toast("Importe d'abord un fichier audio"); return }
        val base=server.text.toString().trim().trimEnd('/')
        if(!base.startsWith("https://")){ toast("Entre l'URL HTTPS du serveur IA"); return }
        getSharedPreferences("settings", MODE_PRIVATE).edit().putString("server",base).apply()
        status.text="Préparation du fichier…"
        Thread {
            val temp=File(cacheDir,"upload_audio")
            try {
                val input=contentResolver.openInputStream(uri) ?: throw Exception("Impossible de lire le fichier")
                input.use { src -> temp.outputStream().use { src.copyTo(it) } }
                val body=MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart("file",audioUploadName(uri),temp.asRequestBody("application/octet-stream".toMediaType())).build()
                val request=Request.Builder().url("$base/remove-voice").post(body).build()
                runOnUiThread { status.text="IA : retrait de la voix en cours… Patiente quelques minutes." }
                client.newCall(request).execute().use { response ->
                    if(!response.isSuccessful) throw Exception("Serveur ${response.code}: ${response.body?.string()?.take(500)}")
                    val target=File(cacheDir,"instrumental.wav")
                    response.body?.byteStream()?.use { src -> FileOutputStream(target).use { src.copyTo(it) } } ?: throw Exception("Réponse audio vide")
                    instrumentalFile=target
                }
                runOnUiThread { status.text="Terminé ! La musique sans voix est prête à enregistrer."; toast("Voix retirée avec l'IA") }
            } catch(e:Exception) { runOnUiThread { status.text="Erreur : ${e.message}"; toast("Échec du retrait de voix") } }
            finally { temp.delete() }
        }.start()
    }

    private fun separate() {
        val uri=selected ?: run { toast("Importe d'abord un fichier audio"); return }
        val base=server.text.toString().trim().trimEnd('/')
        if(!base.startsWith("https://")){ toast("Entre l'URL HTTPS de l'API Render"); return }
        getSharedPreferences("settings", MODE_PRIVATE).edit().putString("server",base).apply()
        status.text="Préparation du fichier…"
        Thread {
            try {
                val input=contentResolver.openInputStream(uri) ?: throw Exception("Impossible de lire le fichier")
                val temp=File(cacheDir,"upload_audio"); input.use { src -> temp.outputStream().use { src.copyTo(it) } }
                val uploadName = audioUploadName(uri)
                val body=MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart("file",uploadName,temp.asRequestBody("application/octet-stream".toMediaType())).build()
                val request=Request.Builder().url("$base/separate").post(body).build()
                runOnUiThread { status.text="Séparation IA en cours… Cela peut prendre plusieurs minutes." }
                client.newCall(request).execute().use { response ->
                    if(!response.isSuccessful) throw Exception("Serveur ${response.code}: ${response.body?.string()?.take(500)}")
                    val target=File(cacheDir,"AI-VOICE-REMOVER-PRO-stems.zip")
                    response.body?.byteStream()?.use { src -> FileOutputStream(target).use { src.copyTo(it) } } ?: throw Exception("Réponse vide")
                    resultFile=target
                }
                temp.delete(); runOnUiThread { status.text="Terminé ! Les 4 pistes sont prêtes. Appuie sur Enregistrer."; toast("Séparation terminée") }
            } catch(e:Exception) { runOnUiThread { status.text="Erreur : ${e.message}"; toast("Échec du traitement") } }
        }.start()
    }
}
