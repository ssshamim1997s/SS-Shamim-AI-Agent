package com.ss.shami
import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.os.*
import android.speech.*
import android.speech.tts.*
import org.json.*
import java.util.Locale

class AgentService : Service() {
    companion object { const val LISTEN = "LISTEN" }
    private val main = Handler(Looper.getMainLooper())
    private lateinit var tts: TextToSpeech
    private var rec: SpeechRecognizer? = null
    @Volatile private var busy = false
    @Volatile private var listenAfter = false
    private val prefs by lazy { getSharedPreferences("p", 0) }

    private val SYSTEM = """You are "SS Shami", a female AI assistant that fully controls an Android phone (Oppo/Vivo) for the user.
Each turn you get the user's command, the last action result, and the current screen (UI elements with [click]/[input] and @x,y center).
Reply with ONE JSON object only, no other text:
{"say":"short spoken sentence in the user's language (Bangla if user spoke Bangla, else English)","action":"...","arg":"...","arg2":"..."}
Actions: open_app(arg=app name), call(arg=number), call_name(arg=contact name), sms(arg=number,arg2=text), whatsapp(arg=intl number,arg2=text; then tap the send button),
url(arg), flashlight(arg=on/off), alarm(arg=HH:MM 24h), volume(arg=up/down), wifi_panel, bluetooth_settings, settings,
tap_text(arg=visible text), tap_xy(arg=x,arg2=y), type(arg=text into focused/first input), enter, scroll_down, scroll_up, back, home, recents,
notifications, quick_settings, screenshot, lock, wait, ask(arg unused; say = question to the user), done(say = final result).
Rules: one action per turn. Use the screen to decide the next step. When the task is finished use done. Keep "say" very short.
NEVER operate banking, mobile-banking, bKash, Nagad, Rocket, Upay, wallet or payment apps, and never read or enter OTPs/PINs/passwords. If asked, use done and politely refuse.
Do not do harmful or illegal things."""

    override fun onCreate() {
        super.onCreate()
        val ch = "shami"
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(ch, "Shami", NotificationManager.IMPORTANCE_LOW))
        val pi = PendingIntent.getService(this, 0, Intent(this, AgentService::class.java).setAction(LISTEN), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, ch).setContentTitle("SS Shami AI Agent").setContentText("Tap 'Bolun' to speak")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now).addAction(Notification.Action.Builder(null, "🎤 Bolun", pi).build()).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) else startForeground(1, n)
        tts = TextToSpeech(this) { }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onError(id: String?) {}
            override fun onDone(id: String?) { if (listenAfter) { listenAfter = false; listen() } }
        })
    }
    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int { if (i?.action == LISTEN) listen(); return START_STICKY }
    override fun onBind(i: Intent?): IBinder? = null

    private fun speak(t: String, thenListen: Boolean = false) = main.post {
        val bn = Regex("[\u0980-\u09FF]").containsMatchIn(t)
        val loc = if (bn) Locale("bn", "BD") else Locale.US
        tts.language = loc; tts.setPitch(1.2f)
        tts.voices?.firstOrNull { it.locale.language == loc.language && (it.name.contains("female", true) || it.name.contains("tpf")) }?.let { tts.voice = it }
        listenAfter = thenListen
        tts.speak(t, TextToSpeech.QUEUE_ADD, null, "u" + System.nanoTime())
    }

    private fun listen() = main.post {
        if (busy) return@post
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { speak("Speech recognition not available. Install Google app."); return@post }
        rec?.destroy(); rec = SpeechRecognizer.createSpeechRecognizer(this)
        val lang = if (prefs.getBoolean("en", false)) "en-US" else "bn-BD"
        rec!!.setRecognitionListener(object : RecognitionListener {
            override fun onResults(r: Bundle?) {
                val t = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (t.isNullOrBlank()) speak("Bujhte parini, abar bolun") else run(t)
            }
            override fun onError(e: Int) { speak("Bujhte parini, abar bolun") }
            override fun onReadyForSpeech(p: Bundle?) {}; override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}; override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}; override fun onPartialResults(b: Bundle?) {}; override fun onEvent(t: Int, b: Bundle?) {}
        })
        rec!!.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang))
    }

    private fun screen() = AccessSvc.inst?.dump() ?: "ERROR: Accessibility service is OFF"

    private fun run(goal: String) = Thread {
        busy = true
        try {
            val key = prefs.getString("key", "") ?: ""
            if (key.isBlank()) { speak("API key din"); return@Thread }
            val msgs = JSONArray()
            var next = "Command: $goal\n\nScreen:\n${screen()}"
            for (step in 1..15) {
                val pk = AccessSvc.inst?.pkg() ?: ""
                if (Actions.blocked(pk)) { AccessSvc.inst?.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME); speak("Ami banking app e kaj korte pari na."); return@Thread }
                msgs.put(JSONObject().put("role", "user").put("content", next))
                val reply = Claude.call(key, SYSTEM, msgs)
                msgs.put(JSONObject().put("role", "assistant").put("content", reply))
                if (msgs.length() > 9) { msgs.remove(1); msgs.remove(1) }
                val j = JSONObject(reply.substring(reply.indexOf('{'), reply.lastIndexOf('}') + 1))
                val say = j.optString("say"); val a = j.optString("action")
                if (a == "ask") { speak(say, true); return@Thread }
                if (say.isNotBlank()) speak(say)
                if (a == "done") return@Thread
                val res = Actions.exec(this, j)
                Thread.sleep(1800)
                next = "Result: $res\n\nScreen:\n${screen()}"
            }
            speak("Kaj ses korte parlam na.")
        } catch (e: Exception) { speak("Error hoyeche: " + (e.message ?: "").take(80)) }
        finally { busy = false }
    }.start()

    override fun onDestroy() { tts.shutdown(); rec?.destroy(); super.onDestroy() }
}
