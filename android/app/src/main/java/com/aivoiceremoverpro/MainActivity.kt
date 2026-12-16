package com.aivoiceremoverpro

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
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
    private lateinit var chatInput: EditText
    private lateinit var chatLog: TextView
    private lateinit var sendChat: Button
    private val chatHistory = mutableListOf<Pair<String, String>>()
    private var selected: Uri? = null
    private var resultFile: File? = null
    private var instrumentalFile: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(12,12,12)
        window.navigationBarColor = Color.BLACK
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(Color.rgb(12,12,12))
        }
        val title = TextView(this).apply {
            text = "AI VOICE\nREMOVER PRO"
            textSize = 29f
            setTextColor(Color.rgb(255,55,65))
            gravity = Gravity.CENTER
            setPadding(0,20,0,24)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        root.addView(title, LinearLayout.LayoutParams(-1, -2))
        root.addView(makeButton("ⓘ  AIDE • COMPATIBILITÉ ET LIMITES") {
            android.app.AlertDialog.Builder(this)
                .setTitle("AI Voice Remover Pro — Aide")
                .setMessage(
                    "INSTALLATION ET COMPATIBILITÉ\n" +
                    "• Android 8.0 (API 26) ou plus récent.\n" +
                    "• Le projet Android se trouve dans le dossier android/.\n" +
                    "• Pour créer l’APK : ouvrir android/ dans Android Studio, synchroniser Gradle, puis Build > Build APK(s).\n\n" +
                    "TRAITEMENT AUDIO\n" +
                    "• Une connexion Internet et une API HTTPS active sont nécessaires.\n" +
                    "• Taille maximale d’envoi : 150 Mo par défaut.\n" +
                    "• Formats : MP3, WAV, FLAC, M4A, OGG, AAC, WMA et AIFF.\n" +
                    "• Les pistes séparées sont : voix, batterie, basse et autres instruments.\n\n" +
                    "SYLVAINIA\n" +
                    "• L'assistant nécessite OPENAI_API_KEY configurée sur le serveur Render.\n" +
                    "• La clé ne doit jamais être saisie dans l'application ni publiée dans GitHub."
                )
                .setPositiveButton("Compris", null)
                .show()
        })
        server = EditText(this).apply {
            setText(prefs.getString("server", ""))
            hint = "URL HTTPS de ton serveur Render"
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setSingleLine(true)
            setPadding(14,12,14,12)
            setBackgroundColor(Color.rgb(35,35,35))
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
        }
        root.addView(server, LinearLayout.LayoutParams(-1,-2))
        root.addView(makeButton("1  •  IMPORTER UN FICHIER AUDIO") {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type = "audio/*"
                addCategory(Intent.CATEGORY_OPENABLE)
            }
            startActivityForResult(i,pickAudio)
        })
        root.addView(makeButton("2  •  RETIRER LA VOIX — GARDER LA MUSIQUE") { removeVoice() })
        root.addView(makeButton("3  •  SÉPARER EN 4 PISTES IA") { separate() })
        root.addView(makeButton("4  •  ENREGISTRER LA MUSIQUE SANS VOIX") {
            instrumentalFile?.let {
                val i=Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    type="audio/wav"
                    putExtra(Intent.EXTRA_TITLE,it.name)
                }
                startActivityForResult(i,saveInstrumental)
            } ?: toast("Retire d'abord la voix")
        })
        root.addView(makeButton("5  •  ENREGISTRER LES 4 PISTES") {
            resultFile?.let {
                val i=Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    type="application/zip"
                    putExtra(Intent.EXTRA_TITLE,it.name)
                }
                startActivityForResult(i,saveZip)
            } ?: toast("Fais d'abord une séparation")
        })
        status = TextView(this).apply {
            text = "Prêt. Choisis un fichier audio."
            textSize=15f
            setTextColor(Color.LTGRAY)
            setPadding(4,24,4,0)
        }
        root.addView(status)
        val note = TextView(this).apply {
            text="Sortie : voix • batterie • basse • autres instruments\nLe traitement IA nécessite une connexion Internet."
            setTextColor(Color.GRAY)
            textSize=13f
            setPadding(4,18,4,18)
        }
        root.addView(note)

        val divider = View(this).apply { setBackgroundColor(Color.rgb(90,25,32)) }
        root.addView(divider, LinearLayout.LayoutParams(-1,2))
        val assistantTitle = TextView(this).apply {
            text = "SYLVAINIA"
            textSize = 23f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(255,65,75))
            gravity = Gravity.CENTER
            setPadding(0,22,0,4)
        }
        root.addView(assistantTitle)
        val subtitle = TextView(this).apply {
            text = "Ton assistant IA • Aide audio et dépannage"
            textSize = 13f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0,0,0,14)
        }
        root.addView(subtitle)
        chatLog = TextView(this).apply {
            text = "SylvainIA : Salut ! Je peux t'aider à retirer une voix, séparer les instruments ou régler un problème dans l'application."
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(14,14,14,14)
            setBackgroundColor(Color.rgb(29,29,29))
        }
        root.addView(chatLog, LinearLayout.LayoutParams(-1,-2))
        chatInput = EditText(this).apply {
            hint = "Écris ton message à SylvainIA…"
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setPadding(14,12,14,12)
            setBackgroundColor(Color.rgb(35,35,35))
            minLines = 2
            maxLines = 4
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        val inputParams = LinearLayout.LayoutParams(-1,-2)
        inputParams.topMargin = 10
        root.addView(chatInput,inputParams)
        sendChat = makeButton("ENVOYER À SYLVAINIA") { sendSylvainIA() }
        root.addView(sendChat)
        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun makeButton(label: String, action: () -> Unit) = Button(this).apply {
        text=label
        setTextColor(Color.WHITE)
        setBackgroundColor(Color.rgb(170,20,32))
        isAllCaps=false
        val p=LinearLayout.LayoutParams(-1,-2)
        p.topMargin=12
        layoutParams=p
        setOnClickListener { action() }
    }

    private fun toast(s:String) = Toast.makeText(this,s,Toast.LENGTH_LONG).show()

    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=Activity.RESULT_OK || data?.data==null) return
        val uri = data.data!!
        if(requestCode==pickAudio) {
            selected=uri
            status.text="Fichier sélectionné : ${audioUploadName(uri)}"
            return
        }
        val source = when(requestCode) {
            saveZip -> resultFile
            saveInstrumental -> instrumentalFile
            else -> null
        } ?: return
        try {
            contentResolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { it.copyTo(out) }
            } ?: throw Exception("Impossible d'ouvrir le fichier de destination")
            status.text="Fichier enregistré sur le téléphone."
            toast("Enregistrement terminé")
        } catch(e:Exception) {
            toast("Erreur d'enregistrement : ${e.message}")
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

    private fun apiBase(): String? {
        val base = server.text.toString().trim().trimEnd('/')
        if (!base.startsWith("https://")) {
            toast("Entre l'URL HTTPS du serveur Render")
            return null
        }
        getSharedPreferences("settings", MODE_PRIVATE).edit().putString("server",base).apply()
        return base
    }

    private fun sendSylvainIA() {
        val message = chatInput.text.toString().trim()
        if (message.isEmpty()) return
        val base = apiBase() ?: return
        chatInput.setText("")
        chatHistory.add("user" to message)
        appendChat("TOI", message)
        sendChat.isEnabled = false
        sendChat.text = "SYLVAINIA RÉFLÉCHIT…"
        Thread {
            try {
                val messages = JSONArray()
                chatHistory.takeLast(16).forEach { (role, content) ->
                    messages.put(JSONObject().put("role",role).put("content",content))
                }
                val json = JSONObject().put("messages",messages).toString()
                val body = json.toRequestBody("application/json; charset=utf-8".toMediaType())
                val request = Request.Builder().url("$base/sylvainia/chat").post(body).build()
                client.newCall(request).execute().use { response ->
                    val responseText = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val detail = try { JSONObject(responseText).optString("detail", "Erreur serveur ${response.code}") } catch (_:Exception) { "Erreur serveur ${response.code}" }
                        throw Exception(detail)
                    }
                    val answer = JSONObject(responseText).optString("reply","").trim()
                    if (answer.isEmpty()) throw Exception("Réponse vide de SylvainIA")
                    chatHistory.add("assistant" to answer)
                    runOnUiThread { appendChat("SYLVAINIA",answer) }
                }
            } catch(e:Exception) {
                runOnUiThread {
                    appendChat("ERREUR", e.message ?: "Connexion impossible")
                    toast("SylvainIA : connexion impossible")
                }
            } finally {
                runOnUiThread {
                    sendChat.isEnabled = true
                    sendChat.text = "ENVOYER À SYLVAINIA"
                }
            }
        }.start()
    }

    private fun appendChat(who: String, message: String) {
        val existing = chatLog.text.toString()
        chatLog.text = "$existing\n\n$who : $message"
    }

    private fun removeVoice() {
        val uri=selected ?: run { toast("Importe d'abord un fichier audio"); return }
        val base=apiBase() ?: return
        status.text="Préparation du fichier…"
        Thread {
            val temp=File(cacheDir,"upload_audio")
            try {
                val input=contentResolver.openInputStream(uri) ?: throw Exception("Impossible de lire le fichier")
                input.use { src -> temp.outputStream().use { src.copyTo(it) } }
                val body=MultipartBody.Builder().setType(MultipartBody.FORM)
                    .addFormDataPart("file",audioUploadName(uri),temp.asRequestBody("application/octet-stream".toMediaType())).build()
                val request=Request.Builder().url("$base/remove-voice").post(body).build()
                runOnUiThread { status.text="IA : retrait de la voix en cours… Patiente quelques minutes." }
                client.newCall(request).execute().use { response ->
                    if(!response.isSuccessful) throw Exception("Serveur ${response.code}: ${response.body?.string()?.take(500)}")
                    val target=File(cacheDir,"instrumental.wav")
                    response.body?.byteStream()?.use { src -> FileOutputStream(target).use { src.copyTo(it) } }
                        ?: throw Exception("Réponse audio vide")
                    instrumentalFile=target
                }
                runOnUiThread { status.text="Terminé ! La musique sans voix est prête à enregistrer."; toast("Voix retirée avec l'IA") }
            } catch(e:Exception) {
                runOnUiThread { status.text="Erreur : ${e.message}"; toast("Échec du retrait de voix") }
            } finally { temp.delete() }
        }.start()
    }

    private fun separate() {
        val uri=selected ?: run { toast("Importe d'abord un fichier audio"); return }
        val base=apiBase() ?: return
        status.text="Préparation du fichier…"
        Thread {
            val temp=File(cacheDir,"upload_audio")
            try {
                val input=contentResolver.openInputStream(uri) ?: throw Exception("Impossible de lire le fichier")
                input.use { src -> temp.outputStream().use { src.copyTo(it) } }
                val body=MultipartBody.Builder().setType(MultipartBody.FORM)
                    .addFormDataPart("file",audioUploadName(uri),temp.asRequestBody("application/octet-stream".toMediaType())).build()
                val request=Request.Builder().url("$base/separate").post(body).build()
                runOnUiThread { status.text="Séparation IA en cours… Cela peut prendre plusieurs minutes." }
                client.newCall(request).execute().use { response ->
                    if(!response.isSuccessful) throw Exception("Serveur ${response.code}: ${response.body?.string()?.take(500)}")
                    val target=File(cacheDir,"AI-VOICE-REMOVER-PRO-stems.zip")
                    response.body?.byteStream()?.use { src -> FileOutputStream(target).use { src.copyTo(it) } }
                        ?: throw Exception("Réponse vide")
                    resultFile=target
                }
                runOnUiThread { status.text="Terminé ! Les 4 pistes sont prêtes. Appuie sur Enregistrer."; toast("Séparation terminée") }
            } catch(e:Exception) {
                runOnUiThread { status.text="Erreur : ${e.message}"; toast("Échec du traitement") }
            } finally { temp.delete() }
        }.start()
    }
}
