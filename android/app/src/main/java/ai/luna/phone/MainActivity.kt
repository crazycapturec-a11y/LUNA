package ai.luna.phone

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.MessageCallback
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var log: LinearLayout
    private lateinit var input: EditText
    private lateinit var modelStatus: TextView
    private lateinit var tts: TextToSpeech
    private val worker = Executors.newSingleThreadExecutor()
    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var busy = false
    private val voiceRequest = 47
    private val audioPermissionRequest = 48
    private val modelPickerRequest = 49
    private val modelFile get() = File(filesDir, "luna-model.litertlm")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 30, 24, 20); setBackgroundColor(0xFFFFFFFF.toInt()) }
        page.addView(TextView(this).apply { text = "✳  Luna"; textSize = 24f; setTextColor(0xFF3978D4.toInt()) })
        page.addView(TextView(this).apply { text = "Private, on-device AI assistant"; textSize = 14f; setTextColor(0xFF666A70.toInt()); setPadding(0, 4, 0, 12) })
        modelStatus = TextView(this).apply { text = "Choose a compatible .litertlm model to start local AI."; textSize = 12f; setTextColor(0xFF555B63.toInt()); setPadding(0, 0, 0, 8) }
        page.addView(modelStatus)
        page.addView(Button(this).apply { text = "Choose local AI model (.litertlm)"; setOnClickListener { chooseModel() } })
        page.addView(Button(this).apply { text = "Enable optional app-control permission"; setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } })
        page.addView(TextView(this).apply { text = "App control is optional. Luna asks before each visible-text tap. Do not enable Accessibility unless you want this feature."; textSize = 11f; setTextColor(0xFF777D84.toInt()); setPadding(2, 0, 2, 8) })
        val scroll = ScrollView(this)
        log = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(log)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        input = EditText(this).apply { hint = "Talk to your local AI…"; maxLines = 3 }
        page.addView(input)
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        controls.addView(Button(this).apply { text = "🎙 Speak"; setOnClickListener { listen() } }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        controls.addView(Button(this).apply { text = "Send"; setOnClickListener { handle(input.text.toString()); input.text.clear() } }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        page.addView(controls)
        setContentView(page)
        addLine("Choose a LiteRT-LM compatible model file to load the local language model. Model loading can take a little while.")
        if (modelFile.exists()) loadModel()
    }

    private fun chooseModel() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/octet-stream"
        }
        try { startActivityForResult(intent, modelPickerRequest) } catch (_: Exception) { toast("Could not open the file picker.") }
    }

    @Deprecated("Handled for compatibility with document picker and speech recognition results")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        when (requestCode) {
            modelPickerRequest -> copyModel(data.data!!)
            voiceRequest -> {
                val words = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
                input.setText(words); handle(words)
            }
        }
    }

    private fun copyModel(uri: Uri) {
        modelStatus.text = "Copying model into app storage…"
        worker.execute {
            try {
                contentResolver.openInputStream(uri).use { source ->
                    requireNotNull(source) { "Unable to read selected file." }
                    modelFile.outputStream().use { destination -> source.copyTo(destination) }
                }
                runOnUiThread { addLine("Local model copied. Loading it on-device…"); loadModel() }
            } catch (e: Exception) {
                runOnUiThread { modelStatus.text = "Model copy failed."; toast(e.message ?: "Could not copy model.") }
            }
        }
    }

    private fun loadModel() {
        modelStatus.text = "Loading local model… (first load may take several seconds)"
        worker.execute {
            try {
                conversation?.close(); engine?.close()
                val newEngine = Engine(EngineConfig(modelPath = modelFile.absolutePath, backend = Backend.CPU(), cacheDir = cacheDir.absolutePath))
                newEngine.initialize()
                val newConversation = newEngine.createConversation()
                engine = newEngine
                conversation = newConversation
                runOnUiThread { modelStatus.text = "Local model ready · prompts stay on this device"; addLine("Luna: Your local model is ready. Ask me something.") }
            } catch (e: Exception) {
                runOnUiThread { modelStatus.text = "Model could not load. Check that it is a compatible .litertlm file."; addLine("Model load error: ${e.message ?: "unknown error"}") }
            }
        }
    }

    override fun onInit(status: Int) { if (status == TextToSpeech.SUCCESS) tts.language = Locale.getDefault() }

    private fun listen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), audioPermissionRequest); return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        try { startActivityForResult(intent, voiceRequest) } catch (_: Exception) { toast("Speech recognition isn't available on this phone.") }
    }

    private fun handle(raw: String) {
        val text = raw.trim()
        if (text.isEmpty() || busy) return
        addLine("You: $text")
        val lower = text.lowercase(Locale.getDefault())
        when {
            lower.startsWith("open ") -> openApp(text.substringAfter("open ").trim())
            lower.startsWith("tap ") -> proposeTap(text.substringAfter("tap ").trim())
            lower == "help" -> reply("I can chat with the on-device model, open installed apps with ‘open Maps’, or propose one visible-text tap with ‘tap Search’. I ask before taps and don't automate sends, purchases, or deletion.")
            else -> chatLocally(text)
        }
    }

    private fun chatLocally(text: String) {
        val active = conversation
        if (active == null) { reply("Choose a compatible .litertlm model first. The model runs locally after you select it."); return }
        busy = true
        modelStatus.text = "Luna is thinking…"
        worker.execute {
            try {
                active.sendMessageAsync(text, object : MessageCallback {
                    override fun onMessage(message: Message) {
                        val answer = message.toString()
                        runOnUiThread {
                            addLine("Luna: $answer")
                            if (::tts.isInitialized) tts.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "luna-local-reply")
                        }
                    }
                    override fun onDone() { runOnUiThread { busy = false; modelStatus.text = "Local model ready · prompts stay on this device" } }
                    override fun onError(throwable: Throwable) { runOnUiThread { busy = false; modelStatus.text = "Local model ready"; addLine("Local AI error: ${throwable.message ?: "generation failed"}") } }
                })
            } catch (e: Exception) {
                runOnUiThread { busy = false; modelStatus.text = "Local model ready"; addLine("Local AI error: ${e.message ?: "generation failed"}") }
            }
        }
    }

    private fun openApp(query: String) {
        val pm = packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        val match = apps.firstOrNull { it.loadLabel(pm).toString().equals(query, true) }
            ?: apps.firstOrNull { it.loadLabel(pm).toString().contains(query, true) }
        if (match == null) { reply("I couldn't find an installed app matching ‘$query’. Try its launcher name."); return }
        val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
        if (launch == null) reply("I couldn't open that app.") else {
            addLine("Luna: Opening ${match.loadLabel(pm)}.")
            startActivity(launch)
        }
    }

    private fun proposeTap(label: String) {
        if (LunaAccessibilityServiceRef.instance == null) {
            reply("App-control is off. Enable Luna under Accessibility settings, then come back. Android requires this permission for visible UI interaction."); return
        }
        android.app.AlertDialog.Builder(this).setTitle("Allow Luna to tap?")
            .setMessage("Tap the visible control matching ‘$label’ in the current app? Review the screen first. Luna will not submit forms or confirm purchases.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Tap once") { _, _ ->
                val succeeded = LunaAccessibilityServiceRef.instance?.clickVisibleText(label) == true
                reply(if (succeeded) "Tapped ‘$label’." else "I couldn't find a visible clickable control named ‘$label’.")
            }.show()
    }

    private fun reply(text: String) {
        addLine("Luna: $text")
        if (::tts.isInitialized) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "luna-reply")
    }
    private fun addLine(text: String) { log.addView(TextView(this).apply { this.text = text; textSize = 15f; setTextColor(0xFF24272B.toInt()); setPadding(4, 10, 4, 10) }) }
    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    override fun onDestroy() {
        if (::tts.isInitialized) { tts.stop(); tts.shutdown() }
        worker.execute { conversation?.close(); engine?.close() }
        worker.shutdown()
        super.onDestroy()
    }
}
