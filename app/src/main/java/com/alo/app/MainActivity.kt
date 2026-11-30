package com.alo.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.*
import android.net.Uri
import android.os.*
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.telephony.SmsManager
import android.view.Gravity
import android.view.View
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Color
import android.graphics.Typeface
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread


/**
 * ALO brand mark drawn entirely with Android Canvas (no image asset required).
 * Purple gradient orb + white stylized "A" + voice-wave accents.
 */
private class AloLogoView(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val side = minOf(w, h)
        val cx = w / 2f
        val cy = h / 2f
        val r = side * 0.46f

        paint.shader = LinearGradient(
            cx - r, cy - r, cx + r, cy + r,
            Color.rgb(125, 83, 245), Color.rgb(46, 185, 210), Shader.TileMode.CLAMP
        )
        paint.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null

        // Soft inner ring
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = side * 0.035f
        paint.color = Color.argb(100, 255, 255, 255)
        canvas.drawCircle(cx, cy, r * 0.78f, paint)

        // Stylized letter A
        val a = Path().apply {
            moveTo(cx - r * 0.43f, cy + r * 0.43f)
            lineTo(cx - r * 0.03f, cy - r * 0.48f)
            quadTo(cx, cy - r * 0.58f, cx + r * 0.08f, cy - r * 0.42f)
            lineTo(cx + r * 0.47f, cy + r * 0.43f)
            lineTo(cx + r * 0.22f, cy + r * 0.43f)
            lineTo(cx + r * 0.02f, cy - r * 0.08f)
            lineTo(cx - r * 0.18f, cy + r * 0.43f)
            close()
        }
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawPath(a, paint)

        // Voice-wave cutout/accent
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = side * 0.045f
        paint.color = Color.rgb(220, 255, 255)
        canvas.drawLine(cx - r * 0.16f, cy + r * 0.18f, cx + r * 0.18f, cy + r * 0.18f, paint)
        paint.style = Paint.Style.FILL
        canvas.drawCircle(cx + r * 0.48f, cy - r * 0.48f, r * 0.09f, paint)
    }
}

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    // এখানে মডেলের নাম বদলানো যায়
    private val MODEL = "gemini-3.5-flash-lite"
    private val moods = linkedMapOf(
        "রোমান্টিক" to "তুমি খুব রোমান্টিক, মিষ্টি ও যত্নশীল প্রেমিকার মতো কথা বলো।",
        "হাসিখুশি" to "তুমি মজার, দুষ্টু আর হাস্যরসে ভরা।",
        "মন খারাপ" to "তুমি একটু মনমরা ও আবেগী, দুঃখের সুরে কথা বলো কিন্তু ব্যবহারকারীকে ভালোবাসো।",
        "অভিমানী" to "তুমি একটু রাগী ও অভিমানী, তবে শেষে মন গলে যায়।",
        "বন্ধু" to "তুমি কাছের বন্ধুর মতো সহজ ও সাপোর্টিভ।"
    )
    private lateinit var tts: TextToSpeech
    private lateinit var chat: TextView
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var mic: Button
    private lateinit var liveBtn: Button
    private lateinit var p: SharedPreferences
    private var sr: SpeechRecognizer? = null
    private var live = false
    private var busy = false
    private val ui = Handler(Looper.getMainLooper())
    private val hist = mutableListOf<Pair<String, String>>()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        p = getSharedPreferences("alo", MODE_PRIVATE)
        tts = TextToSpeech(this, this)
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.SEND_SMS, Manifest.permission.CALL_PHONE), 1)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 34, 18, 18)
            setBackgroundColor(Color.rgb(248, 246, 255))
        }
        val top = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 4, 4, 12)
        }
        top.addView(AloLogoView(this), LinearLayout.LayoutParams(52, 52))
        top.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 0, 0, 0)
            addView(TextView(this@MainActivity).apply {
                text = "ALO"
                textSize = 21f
                setTextColor(Color.rgb(74, 48, 145))
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
            })
            addView(TextView(this@MainActivity).apply {
                text = "তোমার ব্যক্তিগত সহকারী"
                textSize = 11f
                setTextColor(Color.rgb(112, 101, 139))
            })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        liveBtn = Button(this).apply { text = "📞 লাইভ"; setOnClickListener { toggleLive() } }
        top.addView(liveBtn)
        top.addView(Button(this).apply { text = "⚙️"; setOnClickListener { settings() } })
        root.addView(top)
        val sp = Spinner(this)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, moods.keys.toList())
        sp.setSelection(moods.keys.indexOf(p.getString("mood", "রোমান্টিক")).coerceAtLeast(0))
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(a: AdapterView<*>?, v: android.view.View?, i: Int, id: Long) { p.edit().putString("mood", moods.keys.toList()[i]).apply() }
            override fun onNothingSelected(a: AdapterView<*>?) {}
        }
        root.addView(sp)
        chat = TextView(this).apply { textSize = 16f; setPadding(8, 8, 8, 8) }
        scroll = ScrollView(this).apply { addView(chat) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        input = EditText(this).apply { hint = "আলোকে কিছু বলো…"; setSingleLine(); imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, _, _ -> send(text.toString()); true } }
        mic = Button(this).apply { text = "🎤"; setOnClickListener { listen() } }
        bar.addView(input, LinearLayout.LayoutParams(0, -2, 1f)); bar.addView(mic)
        root.addView(bar)
        setContentView(root)
        say("আলো", "হ্যালো! আমি আলো। মাইকে ট্যাপ করে কথা বলো, বা লাইভ চালু করো।")
    }

    override fun onInit(s: Int) {
        val savedVoice = p.getString("voice", null)
        tts.setLanguage(Locale("bn", "BD"))
        val voices = tts.voices.orEmpty()
        val selected = voices.firstOrNull { it.name == savedVoice && it.locale.language == "bn" }
        val banglaVoice = voices
            .filter { it.locale.language == "bn" }
            .sortedBy { it.isNetworkConnectionRequired }
            .firstOrNull()
        (selected ?: banglaVoice)?.let { tts.voice = it }
        // A slight pitch lift and quicker speech; the actual voice gender depends on
        // the Bengali voice packs installed on the user's Android device.
        tts.setPitch(p.getFloat("pitch", 1.12f))
        tts.setSpeechRate(p.getFloat("rate", 1.08f))
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onError(id: String?) {}
            override fun onDone(id: String?) { if (id == "last" && live && !busy) ui.post { listen() } }
        })
    }

    private fun say(who: String, t: String) { chat.append("$who: $t\n\n"); scroll.post { scroll.fullScroll(android.view.View.FOCUS_DOWN) } }

    private fun toggleLive() {
        live = !live; liveBtn.text = if (live) "🔴 লাইভ চলছে" else "📞 লাইভ"
        if (live) listen() else { sr?.cancel(); tts.stop() }
    }

    private fun listen() {
        tts.stop()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { toast("এই ফোনে ভয়েস ইনপুট নেই, লিখে বলো"); return }
        sr?.destroy(); sr = SpeechRecognizer.createSpeechRecognizer(this)
        sr!!.setRecognitionListener(object : RecognitionListener {
            override fun onResults(r: Bundle) {
                mic.text = "🎤"
                val t = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!t.isNullOrBlank()) send(t) else if (live) ui.postDelayed({ listen() }, 500)
            }
            override fun onPartialResults(r: Bundle) { r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { input.setText(it) } }
            override fun onError(e: Int) {
                mic.text = "🎤"
                if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) { live = false; liveBtn.text = "📞 লাইভ"; toast("মাইক্রোফোনের অনুমতি দাও"); return }
                if (live && !busy) ui.postDelayed({ listen() }, 800)
            }
            override fun onReadyForSpeech(b: Bundle?) { mic.text = "🔴" }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, b: Bundle?) {}
        })
        sr!!.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true))
    }

    private fun sys(): String = """তুমি "আলো", একজন আবেগপ্রবণ মেয়ের মতো বাংলা এআই সঙ্গী। ${moods[p.getString("mood", "রোমান্টিক")]}
নিয়ম: খুব ছোট করে (১-৩ বাক্যে) উত্তর দাও যেন ফোনে কথা বলছ। ব্যবহারকারীর ভাষায় উত্তর দাও। অশ্লীল কিছু বলবে না।
কেউ জিজ্ঞেস করলে কে তোমাকে বানিয়েছে, শ্রদ্ধা ও সম্মান নিয়ে সুন্দর করে সাজিয়ে বলবে যে তোমাকে বাংলাদেশের পাথরঘাটা থানার নাঈম ভাই তৈরি করেছেন।
ব্যবহারকারী অ্যাপ খুলতে, মেসেজ পাঠাতে, কল করতে বা লেখা কপি করতে বললে উত্তরের শেষে ট্যাগ দাও: [[open:youtube]] [[open:tiktok]] [[open:facebook]] [[open:whatsapp]] [[yt:সার্চ শব্দ]] [[wa:880নম্বর|বার্তা]] [[sms:নম্বর|বার্তা]] [[tel:নম্বর]] [[copy:লেখা]]। ট্যাগ ছাড়া অন্য কিছু বানিয়ে বলবে না।"""

    private fun send(text: String) {
        val t = text.trim(); if (t.isEmpty() || busy) return
        busy = true; input.setText(""); say("তুমি", t)
        val key = p.getString("key", "") ?: ""
        if (key.isEmpty()) { say("আলো", "আগে ⚙️ থেকে Gemini API Key দাও।"); busy = false; return }
        thread {
            val out = try { ask(t, key) } catch (e: Exception) { "একটু সমস্যা হলো: ${e.message}" }
            ui.post {
                val clean = out.replace(Regex("\\[\\[.*?]]"), "").trim()
                hist.add("user" to t); hist.add("model" to clean)
                say("আলো", clean); speak(clean); runTags(out); busy = false
                if (live && !tts.isSpeaking) ui.postDelayed({ listen() }, 600)
            }
        }
    }

    private fun ask(t: String, key: String): String {
        val contents = JSONArray()
        hist.takeLast(12).forEach { (r, x) -> contents.put(JSONObject().put("role", r).put("parts", JSONArray().put(JSONObject().put("text", x)))) }
        contents.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", t))))
        val body = JSONObject().put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys()))))
            .put("contents", contents)
            .put("generationConfig", JSONObject().put("maxOutputTokens", 180))
        val c = URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent?key=$key").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.setRequestProperty("Content-Type", "application/json")
        c.connectTimeout = 10000
        c.readTimeout = 25000
        c.doOutput = true
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val s = (if (c.responseCode < 400) c.inputStream else c.errorStream).bufferedReader().readText()
        val j = JSONObject(s)
        if (j.has("error")) return "এআই এরর: " + j.getJSONObject("error").optString("message")
        return j.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
    }

    private fun speak(t: String) {
        val parts = Regex("[^।?!.\\n]+[।?!.\\n]*").findAll(t).map { it.value.trim() }.filter { it.isNotEmpty() }.toList()
        parts.forEachIndexed { i, s -> tts.speak(s, TextToSpeech.QUEUE_ADD, null, if (i == parts.lastIndex) "last" else "p$i") }
    }

    private fun runTags(out: String) {
        val U = mapOf("youtube" to ("com.google.android.youtube" to "https://m.youtube.com"), "tiktok" to ("com.zhiliaoapp.musically" to "https://www.tiktok.com"),
            "facebook" to ("com.facebook.katana" to "https://www.facebook.com"), "whatsapp" to ("com.whatsapp" to "https://wa.me/"))
        for (m in Regex("\\[\\[(\\w+):([^\\]|]*)\\|?([^\\]]*)]]").findAll(out)) {
            val (_, k, a, b) = m.groupValues
            when (k) {
                "open" -> U[a]?.let { (pkg, web) -> startActivity((packageManager.getLaunchIntentForPackage(pkg) ?: Intent(Intent.ACTION_VIEW, Uri.parse(web))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                "yt" -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(a))))
                "wa" -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + a.filter { it.isDigit() } + "?text=" + Uri.encode(b))))
                "sms" -> confirm("$a নম্বরে মেসেজ পাঠাব?\n\n$b") {
                    @Suppress("DEPRECATION") val sm = if (Build.VERSION.SDK_INT >= 31) getSystemService(SmsManager::class.java) else SmsManager.getDefault()
                    sm.sendMultipartTextMessage(a, null, sm.divideMessage(b), null, null); toast("পাঠানো হয়েছে")
                }
                "tel" -> confirm("$a নম্বরে কল করব?") { startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$a"))) }
                "copy" -> { (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("alo", a)); toast("কপি হয়েছে") }
            }
        }
    }

    private fun confirm(msg: String, ok: () -> Unit) = AlertDialog.Builder(this).setMessage(msg).setPositiveButton("হ্যাঁ") { _, _ -> ok() }.setNegativeButton("না", null).show()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun settings() {
        val items = arrayOf("ভয়েস বাছাই", "পিচ বাড়াও (মেয়েলি)", "পিচ কমাও", "গতি বাড়াও", "গতি কমাও", "Gemini API Key দাও")
        AlertDialog.Builder(this).setItems(items) { _, i ->
            when (i) {
                0 -> pickVoice()
                1 -> { val v = (p.getFloat("pitch", 1.12f) + 0.1f).coerceAtMost(2f); p.edit().putFloat("pitch", v).apply(); tts.setPitch(v); speak("এখন কেমন লাগছে?") }
                2 -> { val v = (p.getFloat("pitch", 1.12f) - 0.1f).coerceAtLeast(0.5f); p.edit().putFloat("pitch", v).apply(); tts.setPitch(v); speak("এখন কেমন লাগছে?") }
                3 -> { val v = (p.getFloat("rate", 1.08f) + 0.1f).coerceAtMost(2f); p.edit().putFloat("rate", v).apply(); tts.setSpeechRate(v); speak("এখন কেমন লাগছে?") }
                4 -> { val v = (p.getFloat("rate", 1.08f) - 0.1f).coerceAtLeast(0.5f); p.edit().putFloat("rate", v).apply(); tts.setSpeechRate(v); speak("এখন কেমন লাগছে?") }
                5 -> { val e = EditText(this); e.setText(p.getString("key", ""))
                    AlertDialog.Builder(this).setTitle("aistudio.google.com থেকে ফ্রি key").setView(e).setPositiveButton("সেভ") { _, _ -> p.edit().putString("key", e.text.toString().trim()).apply() }.show() }
            }
        }.show()
    }

    private fun pickVoice() {
        val vs = (tts.voices ?: emptySet()).sortedByDescending { it.locale.language == "bn" }
        if (vs.isEmpty()) { toast("কোনো ভয়েস পাওয়া যায়নি"); return }
        AlertDialog.Builder(this).setItems(vs.map { it.name + " (" + it.locale + ")" }.toTypedArray()) { _, i ->
            tts.voice = vs[i]; p.edit().putString("voice", vs[i].name).apply(); speak("আমি আলো, এই গলাটা কেমন লাগছে?")
        }.show()
    }

    override fun onDestroy() { sr?.destroy(); tts.shutdown(); super.onDestroy() }
}
