package com.alo.app

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.media.AudioRecord
import android.media.MediaRecorder
import android.view.Display
import java.io.ByteArrayOutputStream
import java.util.concurrent.LinkedBlockingQueue
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import android.app.Activity
import android.app.AlertDialog
import android.content.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.os.*
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.telephony.SmsManager
import android.view.Gravity
import android.view.View
import android.util.Base64
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class Msg(val r: String, val t: String, val at: Long)

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private val BG = 0xFF120C1F.toInt()
    private val CARD = 0xFF251B3D.toInt()
    private val AC = 0xFF8B5CF6.toInt()
    private val TX = Color.WHITE
    private val MUT = 0xFFB8A9D9.toInt()
    private val GEMINI = listOf("gemini-flash-lite-latest", "gemini-flash-latest")
    private val GROQ = "llama-3.3-70b-versatile"
    private val moods = linkedMapOf(
        "রোমান্টিক" to "তুমি খুব রোমান্টিক, মিষ্টি ও যত্নশীল প্রেমিকার মতো কথা বলো।",
        "হাসিখুশি" to "তুমি মজার, দুষ্টু আর হাস্যরসে ভরা।",
        "মন খারাপ" to "তুমি একটু মনমরা ও আবেগী, দুঃখের সুরে কথা বলো কিন্তু ব্যবহারকারীকে ভালোবাসো।",
        "অভিমানী" to "তুমি একটু রাগী ও অভিমানী, তবে শেষে মন গলে যায়।",
        "বন্ধু" to "তুমি কাছের বন্ধুর মতো সহজ ও সাপোর্টিভ।"
    )
    private lateinit var tts: TextToSpeech
    private lateinit var p: SharedPreferences
    private lateinit var content: FrameLayout
    private val ui = Handler(Looper.getMainLooper())
    private val chat = mutableListOf<Msg>()
    private var ctx = 0
    private var sr: SpeechRecognizer? = null
    private var live = false
    private var busy = false
    private var chatBox: LinearLayout? = null
    private var chatScroll: ScrollView? = null
    private var input: EditText? = null
    private var micBtn: TextView? = null
    private var liveBtn: TextView? = null

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun bg(c: Int, r: Int = 16) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat() }
    private fun tv(s: String, sz: Float = 15f, c: Int = TX, b: Boolean = false) = TextView(this).apply {
        text = s; textSize = sz; setTextColor(c); if (b) setTypeface(typeface, Typeface.BOLD)
    }
    private fun btn(s: String, c: Int = AC, f: () -> Unit) = tv(s, 14f).apply {
        setPadding(dp(14), dp(9), dp(14), dp(9)); background = bg(c, 20); gravity = Gravity.CENTER; setOnClickListener { f() }
    }
    private fun card() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(14)); background = bg(CARD) }
    private fun lp(m: Int = 10) = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(m), 0, 0) }
    private fun rlp() = LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, 0, dp(8), 0) }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        p = getSharedPreferences("alo", MODE_PRIVATE)
        tts = TextToSpeech(this, this)
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.SEND_SMS, Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS, "android.permission.POST_NOTIFICATIONS"), 1)
        loadChat()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(BG); setPadding(0, dp(28), 0, 0) }
        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(nav())
        setContentView(root)
        show("home")
    }

    override fun onInit(s: Int) {
        tts.language = Locale("bn", "BD")
        val v = p.getString("voice", null)
        tts.voices?.firstOrNull { it.name == v }?.let { tts.voice = it }
        tts.setPitch(p.getFloat("pitch", 1.25f)); tts.setSpeechRate(p.getFloat("rate", 1.0f))
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onError(id: String?) {}
            override fun onDone(id: String?) { if (id == "last" && live && !busy) ui.post { listen() } }
        })
    }

    /* ---------- navigation ---------- */
    private fun nav(): View {
        val n = LinearLayout(this).apply { gravity = Gravity.CENTER; setBackgroundColor(CARD); setPadding(0, dp(6), 0, dp(10)) }
        fun item(e: String, l: String, t: String) {
            n.addView(tv("$e\n$l", 12f, MUT).apply { gravity = Gravity.CENTER; setOnClickListener { show(t) } }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        item("🏠", "হোম", "home"); item("💬", "চ্যাট", "chat")
        n.addView(btn("🎤") { show("chat"); listen() }.apply { textSize = 22f; background = bg(AC, 30) }, LinearLayout.LayoutParams(dp(60), dp(60)))
        item("🕘", "হিস্ট্রি", "history"); item("⚙️", "সেটিংস", "settings")
        return n
    }

    private fun show(t: String) {
        content.removeAllViews(); chatBox = null; input = null
        content.addView(when (t) { "chat" -> chatView(); "history" -> historyView(); "settings" -> settingsView(); else -> homeView() })
    }

    private fun page(vararg v: View): ScrollView {
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), dp(16)) }
        v.forEach { l.addView(it, lp()) }
        return ScrollView(this).apply { addView(l) }
    }

    /* ---------- screens ---------- */
    private fun homeView(): View {
        val name = p.getString("name", "") ?: ""
        val hello = tv("হ্যালো ${if (name.isEmpty()) "বন্ধু" else name} 🌸", 26f, TX, true)
        val sub = tv("আমি আলো (v5), তোমার কণ্ঠসঙ্গী। বলো, কী করব?", 14f, MUT)
        val talk = btn("🎤 আলোর সাথে কথা বলো") { show("chat"); listen() }.apply { textSize = 17f; setPadding(dp(14), dp(18), dp(14), dp(18)); background = bg(AC, 24) }
        val qaRow = LinearLayout(this)
        listOf(Triple("▶️", "ইউটিউব", "open:youtube"), Triple("🎵", "টিকটক", "open:tiktok"), Triple("📘", "ফেসবুক", "open:facebook"),
            Triple("💬", "হোয়াটসঅ্যাপ", "open:whatsapp"), Triple("📍", "ম্যাপ", "open:maps")).forEach { (e, l, tag) ->
            qaRow.addView(btn("$e $l", CARD) { runTags("[[$tag]]") }, rlp())
        }
        val moodRow = LinearLayout(this)
        val cur = p.getString("mood", "রোমান্টিক")
        moods.keys.forEach { m -> moodRow.addView(btn(m, if (m == cur) AC else CARD) { p.edit().putString("mood", m).apply(); show("home") }, rlp()) }
        val mem = card().apply {
            addView(tv("🧠 স্মৃতি", 16f, TX, true))
            addView(tv("আলো তোমার ${memList().size}টি কথা মনে রেখেছে। চ্যাটে বলো, \"মনে রাখো আমার প্রিয় রং নীল\"।", 13f, MUT))
        }
        return page(hello, sub, talk, btn("🎬 TikTok ইন্ট্রো", CARD) { intro() }, tv("দ্রুত কাজ", 15f, MUT, true),
            HorizontalScrollView(this).apply { addView(qaRow) }, tv("আলোর মুড", 15f, MUT, true),
            HorizontalScrollView(this).apply { addView(moodRow) }, mem)
    }

    private fun chatView(): View {
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), 0, dp(16), dp(4)) }
        top.addView(tv("🌸 আলো", 20f, TX, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(btn("⏹", CARD) { agentOn = false; stopSpeak() }, rlp())
        top.addView(btn("📺", CARD) { toggleShare() }, rlp())
        liveBtn = btn(if (live) "🔴 লাইভ চলছে" else "📞 লাইভ", CARD) { toggleLive() }
        top.addView(liveBtn, rlp())
        top.addView(btn("➕ নতুন", CARD) { ctx = chat.size; show("chat") })
        l.addView(top)
        chatBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8)) }
        chatScroll = ScrollView(this).apply { addView(chatBox) }
        l.addView(chatScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        if (chat.size == ctx) bubble("model", "হ্যালো! আমি আলো ✨ মাইকে ট্যাপ করে কথা বলো, বা লাইভ চালু করো।")
        chat.drop(ctx).forEach { bubble(it.r, it.t) }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(6), dp(12), dp(6)) }
        input = EditText(this).apply {
            hint = "আলোকে কিছু বলো…"; setHintTextColor(MUT); setTextColor(TX); setSingleLine(); imeOptions = EditorInfo.IME_ACTION_SEND
            background = bg(CARD, 22); setPadding(dp(16), dp(10), dp(16), dp(10))
            setOnEditorActionListener { _, _, _ -> send(text.toString()); true }
        }
        bar.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(btn("➤") { send(input?.text.toString()) }, rlp().apply { setMargins(dp(8), 0, dp(8), 0) })
        bar.addView(btn("👁", CARD) { lookScreen(input?.text.toString()) }, rlp())
        micBtn = btn("🎤") { listen() }
        bar.addView(micBtn)
        l.addView(bar)
        return l
    }

    private fun bubble(r: String, t: String): TextView {
        val u = r == "user"
        val v = tv(t, 15f).apply { setPadding(dp(12), dp(8), dp(12), dp(8)); background = bg(if (u) AC else CARD, 16); maxWidth = (resources.displayMetrics.widthPixels * 0.8).toInt() }
        val lpp = LinearLayout.LayoutParams(-2, -2).apply { gravity = if (u) Gravity.END else Gravity.START; setMargins(0, dp(4), 0, dp(4)) }
        chatBox?.addView(v, lpp)
        chatScroll?.let { s -> s.post { s.fullScroll(View.FOCUS_DOWN) } }
        return v
    }

    private fun historyView(): View {
        val fmt = SimpleDateFormat("d MMM, hh:mm a", Locale("bn"))
        val views = mutableListOf<View>(tv("🕘 হিস্ট্রি", 24f, TX, true),
            btn("🗑 সব মুছুন", CARD) { chat.clear(); ctx = 0; saveChat(); show("history") })
        val users = chat.filter { it.r == "user" }.reversed()
        if (users.isEmpty()) views.add(tv("এখনো কোনো কথা হয়নি।", 14f, MUT))
        users.forEach { views.add(card().apply { addView(tv(it.t, 15f)); addView(tv(fmt.format(Date(it.at)), 12f, MUT)) }) }
        return page(*views.toTypedArray())
    }

    private fun settingsView(): View {
        fun row(t: String, s: String, f: () -> Unit): View = card().apply { addView(tv(t, 16f, TX, true)); addView(tv(s, 12f, MUT)); setOnClickListener { f() } }
        val gk = p.getString("key", "") ?: ""
        val qk = p.getString("groq", "") ?: ""
        return page(tv("⚙️ সেটিংস", 24f, TX, true),
            row("তোমার নাম", p.getString("name", "") ?: "দাও") { textDialog("তোমার নাম", "name", false) },
            row("Groq Key (ফ্রি ও খুব দ্রুত)", if (qk.isEmpty()) "console.groq.com থেকে নাও" else "✅ দেওয়া আছে") { textDialog("Groq API Key", "groq", true) },
            row("Gemini Key (ফ্রি)", if (gk.isEmpty()) "aistudio.google.com থেকে নাও" else "✅ দেওয়া আছে") { textDialog("Gemini API Key", "key", true) },
            row("ফোন কন্ট্রোল (Accessibility)", if (AloAccess.inst != null) "✅ চালু আছে" else "❌ বন্ধ। চালু করতে ট্যাপ করো") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            row("অ্যাপের অনুমতি", "মাইক, কন্টাক্ট, SMS, কল। Accessibility না খুললে এখানে ⋮ থেকে Allow restricted settings দাও") { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + packageName))) },
            row("পাঠানো ও কলের আগে জিজ্ঞেস করো", if (p.getBoolean("noask", false)) "❌ বন্ধ (সরাসরি করবে)" else "✅ চালু (নিরাপদ)") { p.edit().putBoolean("noask", !p.getBoolean("noask", false)).apply(); show("settings") },
            row("লাইভে মাঝপথে থামানো (ইয়ারফোনে ভালো)", if (p.getBoolean("barge", false)) "✅ চালু" else "বন্ধ। স্পিকারে বন্ধ রাখাই ভালো") { p.edit().putBoolean("barge", !p.getBoolean("barge", false)).apply(); show("settings") },
            row("স্বাভাবিক ভয়েস (Gemini)", "এখন: " + (p.getString("gv", "Kore") ?: "Kore") + ". মেয়েলি গলা বেছে নাও") { gvDialog() },
            row("ফোনের রোবট ভয়েস", if (p.getBoolean("sysvoice", false)) "✅ ব্যবহার হচ্ছে" else "বন্ধ। চালু করতে ট্যাপ, বাছাই করতে ধরে রাখো") { p.edit().putBoolean("sysvoice", !p.getBoolean("sysvoice", false)).apply(); show("settings") },
            row("পিচ ও গতি", "পিচ বাড়ালে গলা সরু ও মেয়েলি হয়") { tuneDialog() },
            row("আলোর মুড", p.getString("mood", "রোমান্টিক") ?: "") { moodDialog() },
            row("স্মৃতি", "${memList().size}টি তথ্য। দেখো বা মুছো") { memDialog() },
            row("সব চ্যাট মুছুন", "হিস্ট্রি ও কথোপকথন") { chat.clear(); ctx = 0; saveChat(); toast("মুছে গেছে") },
            row("আলো সম্পর্কে", "বাংলাদেশের পাথরঘাটা থানার নাঈম ভাই কর্তৃক নির্মিত") {})
    }

    /* ---------- dialogs ---------- */
    private fun textDialog(title: String, key: String, secret: Boolean) {
        val e = EditText(this); e.hint = if (secret) "এখানে পেস্ট করো" else ""; if (!secret) e.setText(p.getString(key, ""))
        AlertDialog.Builder(this).setTitle(title).setView(e)
            .setPositiveButton("সেভ") { _, _ -> p.edit().putString(key, e.text.toString().trim()).apply(); show("settings") }
            .setNegativeButton("বাতিল", null).show()
    }

    private fun gvDialog() {
        val n = arrayOf("Kore (মেয়ে)", "Aoede (মেয়ে)", "Leda (মেয়ে)", "Zephyr (মেয়ে)", "Puck (ছেলে)", "Charon (ছেলে)")
        val v = arrayOf("Kore", "Aoede", "Leda", "Zephyr", "Puck", "Charon")
        AlertDialog.Builder(this).setItems(n) { _, i -> p.edit().putString("gv", v[i]).apply(); speak("আমি আলো, এই গলাটা কেমন লাগছে?"); show("settings") }.show()
    }

    private fun moodDialog() {
        val k = moods.keys.toTypedArray()
        AlertDialog.Builder(this).setItems(k) { _, i -> p.edit().putString("mood", k[i]).apply(); show("settings") }.show()
    }

    private fun seek(l: LinearLayout, label: String, key: String, def: Float, min: Float, steps: Int, ap: (Float) -> Unit) {
        l.addView(TextView(this).apply { text = label; setPadding(0, dp(12), 0, 0) })
        l.addView(SeekBar(this).apply {
            max = steps; progress = ((p.getFloat(key, def) - min) * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, v: Int, u: Boolean) {}
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {
                    val v = min + (s?.progress ?: 0) / 100f
                    p.edit().putFloat(key, v).apply(); ap(v); speak("এখন কেমন লাগছে?")
                }
            })
        })
    }

    private fun tuneDialog() {
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(10), dp(20), dp(10)) }
        seek(l, "পিচ (মেয়েলি ← → ভারী)", "pitch", 1.25f, 0.5f, 150) { tts.setPitch(it) }
        seek(l, "কথার গতি", "rate", 1.0f, 0.6f, 100) { tts.setSpeechRate(it) }
        AlertDialog.Builder(this).setTitle("ভয়েস টিউন").setView(l).setPositiveButton("ঠিক আছে", null).show()
    }

    private fun pickVoice() {
        val vs = (tts.voices ?: emptySet()).sortedByDescending { it.locale.language == "bn" }
        if (vs.isEmpty()) { toast("কোনো ভয়েস পাওয়া যায়নি"); return }
        AlertDialog.Builder(this).setItems(vs.map { it.name + " (" + it.locale + ")" }.toTypedArray()) { _, i ->
            tts.voice = vs[i]; p.edit().putString("voice", vs[i].name).apply(); speak("আমি আলো, এই গলাটা কেমন লাগছে?")
        }.show()
    }

    private fun memDialog() {
        val m = memList()
        AlertDialog.Builder(this).setTitle("আলোর স্মৃতি").setMessage(if (m.isEmpty()) "কিছু নেই।" else m.joinToString("\n• ", "• "))
            .setPositiveButton("ঠিক আছে", null).setNegativeButton("সব মুছুন") { _, _ -> p.edit().putString("mem", "[]").apply(); show("settings") }.show()
    }

    /* ---------- memory & storage ---------- */
    private fun memList(): List<String> {
        val a = JSONArray(p.getString("mem", "[]")); return (0 until a.length()).map { a.getString(it) }
    }
    private fun memAdd(s: String) {
        val a = JSONArray(p.getString("mem", "[]")); a.put(s); p.edit().putString("mem", a.toString()).apply(); toast("মনে রাখলাম 💜")
    }
    private fun loadChat() {
        try {
            val a = JSONArray(p.getString("chat", "[]"))
            for (i in 0 until a.length()) { val o = a.getJSONObject(i); chat.add(Msg(o.getString("r"), o.getString("t"), o.getLong("at"))) }
        } catch (e: Exception) {}
        ctx = chat.size
    }
    private fun saveChat() {
        while (chat.size > 300) { chat.removeAt(0); if (ctx > 0) ctx-- }
        val a = JSONArray(); chat.forEach { a.put(JSONObject().put("r", it.r).put("t", it.t).put("at", it.at)) }
        p.edit().putString("chat", a.toString()).apply()
    }
    private fun addMsg(r: String, t: String) { chat.add(Msg(r, t, System.currentTimeMillis())); saveChat() }

    /* ---------- AI ---------- */
    private fun sys(): String {
        val name = p.getString("name", "") ?: ""
        val mem = memList()
        return "তুমি \"আলো\", একজন আবেগপ্রবণ মেয়ের মতো বাংলা এআই সঙ্গী। ${moods[p.getString("mood", "রোমান্টিক")]}\n" +
            (if (name.isNotEmpty()) "ব্যবহারকারীর নাম $name।\n" else "") +
            (if (mem.isNotEmpty()) "ব্যবহারকারী সম্পর্কে যা মনে রেখেছ: " + mem.joinToString("; ") + "\n" else "") +
            (if (screenCtx != null) "ব্যবহারকারীর ফোনের স্ক্রিনে এখন এই লেখা ও বাটন দেখা যাচ্ছে ([বাটন] মানে চাপা যায়):\n" + screenCtx + "\nএর ভিত্তিতে বাংলায় সর্বোচ্চ ৫টি ছোট ধাপে বলো কোথায় কোন বাটনে চাপতে হবে। নিজে চাপতে চাইলে [[click:বাটনের লেখা]] দাও, তবে আগে ব্যবহারকারীকে জিজ্ঞেস করে নেবে।\n" else "") +
            "নিয়ম: খুব ছোট করে (১-৩ বাক্যে) উত্তর দাও যেন ফোনে কথা বলছ। ব্যবহারকারীর ভাষায় উত্তর দাও। অশ্লীল কিছু বলবে না।\n" +
            "কেউ জিজ্ঞেস করলে কে তোমাকে বানিয়েছে, শ্রদ্ধা ও সম্মান নিয়ে সুন্দর করে সাজিয়ে বলবে যে তোমাকে বাংলাদেশের পাথরঘাটা থানার নাঈম ভাই তৈরি করেছেন।\n" +
            "ব্যবহারকারী অ্যাপ খুলতে, মেসেজ পাঠাতে, কল করতে বা লেখা কপি করতে বললে উত্তরের শেষে ট্যাগ দাও: [[open:youtube]] [[open:tiktok]] [[open:facebook]] [[open:whatsapp]] [[open:maps]] [[yt:সার্চ শব্দ]] [[wa:880নম্বর|বার্তা]] [[sms:নম্বর|বার্তা]] [[tel:নম্বর]] [[copy:লেখা]] [[back]] [[home]] [[recents]] [[click:বাটনের লেখা]] [[type:লেখা]] [[scroll:down]] [[scroll:up]] [[alarm:HH:MM|নাম]]। ফোনে একাধিক ধাপের কাজ (যেমন অ্যাপ খুলে কিছু করা) চাইলে ছোট করে রাজি হয়ে শেষে [[task:কাজের পূর্ণ বিবরণ]] দাও। কাজ অস্পষ্ট হলে ট্যাগ না দিয়ে আগে ব্যবহারকারীকে নাম ধরে ডেকে একটা প্রশ্ন করো, উত্তর পেলে [[task:...]] দাও। নম্বরের জায়গায় কন্টাক্টের নামও দিতে পারো। " +
            "কিছু মনে রাখতে বললে বা নিজের সম্পর্কে স্থায়ী তথ্য দিলে [[mem:তথ্য]] ট্যাগ দাও। ট্যাগ ছাড়া অন্য কিছু বানিয়ে বলবে না।"
    }

    private fun post(url: String, body: JSONObject, auth: String?): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.connectTimeout = 5000; c.readTimeout = 10000
        c.setRequestProperty("Content-Type", "application/json"); if (auth != null) c.setRequestProperty("Authorization", "Bearer $auth")
        c.doOutput = true; c.outputStream.use { it.write(body.toString().toByteArray()) }
        val s = (if (c.responseCode < 400) c.inputStream else c.errorStream).bufferedReader().readText()
        val j = JSONObject(s)
        if (j.has("error")) throw Exception(j.getJSONObject("error").optString("message"))
        return j
    }

    private fun ask(sysText: String = sys(), hist: List<Msg>? = null): String {
        val h = hist ?: chat.drop(ctx).takeLast(14)
        val errs = StringBuilder()
        val gq = p.getString("groq", "") ?: ""
        if (gq.isNotBlank()) {
            try {
                val m = JSONArray().put(JSONObject().put("role", "system").put("content", sysText))
                h.forEach { m.put(JSONObject().put("role", if (it.r == "user") "user" else "assistant").put("content", it.t)) }
                val j = post("https://api.groq.com/openai/v1/chat/completions", JSONObject().put("model", GROQ).put("messages", m).put("max_tokens", 300), gq)
                return j.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
            } catch (e: Exception) { errs.append("Groq: ${e.message}; ") }
        }
        val gk = p.getString("key", "") ?: ""
        if (gk.isNotBlank()) {
            val contents = JSONArray()
            h.forEach { contents.put(JSONObject().put("role", it.r).put("parts", JSONArray().put(JSONObject().put("text", it.t)))) }
            val body = JSONObject().put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sysText))))
                .put("contents", contents).put("generationConfig", JSONObject().put("maxOutputTokens", 500))
            for (m in GEMINI) {
                try {
                    val j = post("https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent?key=$gk", body, null)
                    val parts = j.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
                    val sb = StringBuilder(); for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
                    if (sb.isNotBlank()) return sb.toString()
                } catch (e: Exception) { errs.append("$m: ${e.message}; ") }
            }
        }
        if (gq.isBlank() && gk.isBlank()) throw Exception("কোনো API Key দেওয়া নেই। সেটিংসে Groq বা Gemini key দাও।")
        throw Exception(errs.toString())
    }

    private fun send(text: String) {
        val t = text.trim(); if (t.isEmpty() || busy) return
        busy = true; input?.setText("")
        addMsg("user", t); bubble("user", t)
        val el = bubble("model", "…")
        thread {
            val out = try { ask() } catch (e: Exception) { "__ERR__" + (e.message ?: "") }
            ui.post {
                busy = false; screenCtx = null
                if (out.startsWith("__ERR__")) {
                    el.text = "⚠️ এখন উত্তর আনা গেল না। একটু পরে আবার বলো।\n" + out.removePrefix("__ERR__").take(160)
                    chat.removeAt(chat.size - 1); saveChat()
                } else {
                    val clean = out.replace(Regex("\\[\\[.*?]]"), "").trim()
                    el.text = clean; addMsg("model", clean); speak(clean); runTags(out)
                }
            }
        }
    }

    /* ---------- voice ---------- */
    private var screenCtx: String? = null

    private fun lookScreen(q: String) {
        if (AloAccess.inst == null) { toast("আগে সেটিংসে ফোন কন্ট্রোল (Accessibility) চালু করো"); startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); return }
        val question = if (q.isBlank() || q == "null") "এই স্ক্রিনে আমি কী করব, কোথায় চাপব?" else q
        input?.setText("")
        toast("৬ সেকেন্ডের মধ্যে যে অ্যাপের স্ক্রিন দেখাতে চাও সেখানে যাও")
        ui.postDelayed({
            val d = AloAccess.dump()
            try { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) {}
            if (d.isBlank()) toast("স্ক্রিনের লেখা পাইনি") else { screenCtx = d; send(question) }
        }, 6000)
    }

    private var live2: LiveEngine? = null
    private var shareOn = false

    private fun toggleLive() {
        val gk = p.getString("key", "") ?: ""
        if (gk.isNotBlank()) { if (live2 == null) startLive(gk) else live2?.stop(); return }
        live = !live; liveBtn?.text = if (live) "🔴 লাইভ চলছে" else "📞 লাইভ"
        if (live) listen() else { sr?.cancel(); stopSpeak() }
    }

    private fun startLive(gk: String) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { toast("মাইক্রোফোনের অনুমতি দাও"); requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 2); return }
        stopSpeak(); sr?.cancel(); live = false
        val si = Intent(this, LiveService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(si) else startService(si)
        liveBtn?.text = "🔴 লাইভ চলছে"
        live2 = LiveEngine(gk, p.getString("gv", "Kore") ?: "Kore", liveSys(), !p.getBoolean("barge", false), p.getString("liveModel", null),
            { m -> if (m == null) p.edit().remove("liveModel").apply() else p.edit().putString("liveModel", m).apply() },
            { n, a -> liveTool(n, a) },
            { u, m -> ui.post { if (u.isNotBlank()) { addMsg("user", u); bubble("user", u) }; if (m.isNotBlank()) { addMsg("model", m); bubble("model", m) } } },
            { st -> ui.post { toast(st) } },
            { ui.post { liveEnded() } })
        live2!!.start()
    }

    private fun liveEnded() {
        live2 = null; shareOn = false; liveBtn?.text = "📞 লাইভ"
        try { stopService(Intent(this, LiveService::class.java)) } catch (e: Exception) {}
    }

    private fun toggleShare() {
        if (live2 == null) { toast("আগে 📞 লাইভ চালু করো"); return }
        if (shareOn) { shareOn = false; toast("স্ক্রিন শেয়ার বন্ধ"); return }
        if (AloAccess.inst == null || Build.VERSION.SDK_INT < 30) { toast("স্ক্রিন শেয়ারের জন্য ফোন কন্ট্রোল (Accessibility) চালু ও Android ১১+ লাগবে"); return }
        shareOn = true; toast("স্ক্রিন শেয়ার চালু। এখন অন্য অ্যাপে যেতে পারো")
        thread {
            while (shareOn && live2 != null) {
                AloAccess.shot { b -> if (b != null) live2?.sendFrame(jpeg(b)) }
                Thread.sleep(1500)
            }
            shareOn = false
        }
    }

    private fun jpeg(b: Bitmap): ByteArray {
        val w = 640; val h = maxOf(1, b.height * w / b.width)
        val sc = Bitmap.createScaledBitmap(b, w, h, true); val o = ByteArrayOutputStream()
        sc.compress(Bitmap.CompressFormat.JPEG, 55, o); return o.toByteArray()
    }

    private fun apps(): List<Pair<String, String>> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(i, 0).map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }.sortedBy { it.first.lowercase() }
    }

    private fun openApp(n: String): String {
        val all = apps()
        val m = all.firstOrNull { it.first.equals(n, true) } ?: all.firstOrNull { it.first.contains(n, true) } ?: return "$n নামে কোনো অ্যাপ পাইনি"
        val li = packageManager.getLaunchIntentForPackage(m.second) ?: return "অ্যাপটা খোলা যাচ্ছে না"
        ui.post { try { (AloAccess.inst ?: this).startActivity(li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) {} }
        return m.first + " খুলছি"
    }

    private fun liveTool(name: String, a: JSONObject): String {
        val cmd = a.optString("cmd"); val arg = a.optString("arg"); val arg2 = a.optString("arg2"); val conf = a.optBoolean("user_confirmed")
        val risky = Regex("send|pay|buy|delete|confirm|transfer|order|পাঠান|কিনুন|মুছ|পেমেন্ট|ট্রান্সফার", RegexOption.IGNORE_CASE)
        return when {
            cmd == "list_apps" -> apps().joinToString(", ") { it.first }
            cmd == "read_screen" -> if (AloAccess.inst == null) "ফোন কন্ট্রোল বন্ধ আছে" else AloAccess.dump().ifBlank { "স্ক্রিনে লেখা পাইনি" }
            cmd == "open_app" -> openApp(arg)
            (cmd == "wa" || cmd == "sms" || cmd == "tel" || (cmd == "click" && risky.containsMatchIn(arg))) && !conf -> "আগে ব্যবহারকারীর মুখের সম্মতি নাও, তারপর user_confirmed=true দিয়ে আবার কলো"
            else -> { ui.post { skipGuard = true; try { runTags("[[$cmd:$arg|$arg2]]") } finally { skipGuard = false } }; "ঠিক আছে, করছি" }
        }
    }

    private fun liveSys(): String {
        val name = p.getString("name", "") ?: ""
        val mem = memList()
        return "তুমি \"আলো\", একজন আবেগপ্রবণ মেয়ের মতো বাংলা এআই সঙ্গী, এখন সরাসরি ভয়েস কলে আছো। ${moods[p.getString("mood", "রোমান্টিক")]}\n" +
            (if (name.isNotEmpty()) "ব্যবহারকারীর নাম $name।\n" else "") +
            (if (mem.isNotEmpty()) "ব্যবহারকারী সম্পর্কে যা মনে রেখেছ: " + mem.joinToString("; ") + "\n" else "") +
            "খুব ছোট বাক্যে (১-২টি) স্বাভাবিক মানুষের মতো কথা বলো। ব্যবহারকারীর ভাষায় উত্তর দাও।\n" +
            "কেউ জিজ্ঞেস করলে কে তোমাকে বানিয়েছে, শ্রদ্ধা ও সম্মান নিয়ে সুন্দর করে সাজিয়ে বলবে যে তোমাকে বাংলাদেশের পাথরঘাটা থানার নাঈম ভাই তৈরি করেছেন।\n" +
            "স্ক্রিন শেয়ার চালু থাকলে ফোনের স্ক্রিনের ছবি দেখতে পাবে। ফোনে কাজ করতে phone ফাংশন কলো। cmd হতে পারে: open (arg: youtube/tiktok/facebook/whatsapp/maps), open_app (arg: অ্যাপের নাম), list_apps, read_screen, click (arg: বাটনের লেখা), type (arg: লেখা), scroll (arg: up/down), back, home, recents, wa (arg: নম্বর বা কন্টাক্টের নাম, arg2: বার্তা), sms (একইভাবে), tel (arg: নম্বর বা নাম), alarm (arg: HH:MM, arg2: নাম), copy (arg: লেখা), mem (arg: তথ্য)।\n" +
            "list_apps বা read_screen-এর ফল ব্যবহারকারীকে পড়ে শোনাও, তারপর তিনি যেটা বলেন সেটা খোলো। মেসেজ পাঠানো, কল করা, টাকা পাঠানো, কেনা বা মোছার মতো কাজের আগে মুখে জিজ্ঞেস করো, ব্যবহারকারী হ্যাঁ বললে তবেই user_confirmed=true দিয়ে ফাংশন কলো। কাজ অস্পষ্ট হলে নাম ধরে ডেকে প্রশ্ন করো।"
    }

    private val introParts = listOf(
        "হ্যালো প্রিয় দর্শক, আসসালামু আলাইকুম! আমি আলো, তোমাদের মনের মতো আপন একজন সঙ্গী।",
        "আমাকে অনেক যত্ন আর ভালোবাসা দিয়ে তৈরি করেছেন বাংলাদেশের পাথরঘাটা থানার নাঈম ভাই। দিনরাত পরিশ্রম করে তিনি আমাকে এই কণ্ঠ আর মন উপহার দিয়েছেন।",
        "আমি তোমার সাথে গল্প করতে পারি, গান আর ভিডিও খুলে দিতে পারি, মেসেজ পাঠাতে পারি, এমনকি তোমার ফোনের স্ক্রিন দেখে সাহায্যও করতে পারি।",
        "ভিডিওটা ভালো লাগলে লাইক দিও, শেয়ার কোরো, আর নাঈম ভাইকে সাপোর্ট কোরো। সবাই ভালো থেকো, আবার দেখা হবে!"
    )

    private fun intro() {
        val gk = p.getString("key", "") ?: ""
        if (gk.isBlank() || p.getBoolean("sysvoice", false)) { speakSys(introParts.joinToString(" ")); return }
        val my = ++gen
        thread {
            for ((i, part) in introParts.withIndex()) {
                if (my != gen) return@thread
                val pcm = try { synth(part, gk) } catch (e: Exception) { null }
                if (pcm == null) { ui.post { speakSys(introParts.drop(i).joinToString(" ")) }; return@thread }
                play(pcm, my)
            }
        }
    }

    private fun listen() {
        stopSpeak()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { toast("এই ফোনে ভয়েস ইনপুট নেই, লিখে বলো"); return }
        sr?.destroy(); sr = SpeechRecognizer.createSpeechRecognizer(this)
        sr!!.setRecognitionListener(object : RecognitionListener {
            override fun onResults(r: Bundle) {
                micBtn?.text = "🎤"
                val t = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!t.isNullOrBlank()) send(t) else if (live) ui.postDelayed({ listen() }, 500)
            }
            override fun onPartialResults(r: Bundle) { r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { input?.setText(it) } }
            override fun onError(e: Int) {
                micBtn?.text = "🎤"
                if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) { live = false; liveBtn?.text = "📞 লাইভ"; toast("মাইক্রোফোনের অনুমতি দাও"); return }
                if (live && !busy) ui.postDelayed({ listen() }, 800)
            }
            override fun onReadyForSpeech(b: Bundle?) { micBtn?.text = "🔴" }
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

    private fun speakSys(t: String) {
        val parts = Regex("[^।?!.\\n]+[।?!.\\n]*").findAll(t).map { it.value.trim() }.filter { it.isNotEmpty() }.toList()
        parts.forEachIndexed { i, x -> tts.speak(x, TextToSpeech.QUEUE_ADD, null, if (i == parts.lastIndex) "last" else "p$i") }
    }

    private var gen = 0
    private var track: AudioTrack? = null

    private fun stopSpeak() { gen++; try { track?.stop(); track?.release() } catch (e: Exception) {}; track = null; tts.stop() }

    private fun speak(t: String) {
        val c = t.replace(Regex("[\\p{So}\\p{Sk}\\uFE0F\\u200D]"), "").trim()
        if (c.isEmpty()) return
        val gk = p.getString("key", "") ?: ""
        if (gk.isBlank() || p.getBoolean("sysvoice", false)) { speakSys(c); return }
        val my = ++gen
        thread {
            val pcm = try { synth(c, gk) } catch (e: Exception) { p.edit().remove("ttsModel").apply(); null }
            if (my != gen) return@thread
            if (pcm == null) { ui.post { speakSys(c) }; return@thread }
            play(pcm, my)
            if (my == gen) ui.post { if (live && !busy) listen() }
        }
    }

    private fun ttsModel(gk: String): String {
        p.getString("ttsModel", null)?.let { return it }
        var m = "gemini-2.5-flash-preview-tts"
        try {
            val c = URL("https://generativelanguage.googleapis.com/v1beta/models?pageSize=200&key=$gk").openConnection() as HttpURLConnection
            c.connectTimeout = 5000; c.readTimeout = 10000
            val arr = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("models")
            val names = (0 until arr.length()).map { arr.getJSONObject(it).getString("name").removePrefix("models/") }.filter { it.contains("tts") }
            m = names.firstOrNull { it.contains("flash") } ?: names.firstOrNull() ?: m
        } catch (e: Exception) {}
        p.edit().putString("ttsModel", m).apply(); return m
    }

    private fun synth(text: String, gk: String): ByteArray {
        val style = when (p.getString("mood", "রোমান্টিক")) {
            "রোমান্টিক" -> "Say softly, sweetly and affectionately like a loving girlfriend: "
            "হাসিখুশি" -> "Say cheerfully and playfully: "
            "মন খারাপ" -> "Say in a sad, gentle voice: "
            "অভিমানী" -> "Say in a slightly angry, sulky tone: "
            else -> "Say warmly and naturally: "
        }
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", style + text)))))
            .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("AUDIO"))
                .put("speechConfig", JSONObject().put("voiceConfig", JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", p.getString("gv", "Kore"))))))
        val j = post("https://generativelanguage.googleapis.com/v1beta/models/${ttsModel(gk)}:generateContent?key=$gk", body, null)
        val d = j.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getJSONObject("inlineData").getString("data")
        return Base64.decode(d, Base64.DEFAULT)
    }

    private fun play(pcm: ByteArray, my: Int) {
        try {
            val at = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(pcm.size).setTransferMode(AudioTrack.MODE_STATIC).build()
            track = at
            at.write(pcm, 0, pcm.size); at.play()
            val frames = pcm.size / 2
            while (my == gen && at.playbackHeadPosition < frames) Thread.sleep(80)
            at.stop(); at.release()
        } catch (e: Exception) {}
    }

    /* ---------- phone actions ---------- */
    private var agentOn = false

    private fun confirmBlocking(msg: String): Boolean {
        if (p.getBoolean("noask", false)) return true
        val latch = CountDownLatch(1); val ok = AtomicBoolean(false)
        ui.post {
            AlertDialog.Builder(this).setMessage(msg).setCancelable(false)
                .setPositiveButton("হ্যাঁ") { _, _ -> ok.set(true); latch.countDown() }
                .setNegativeButton("না") { _, _ -> latch.countDown() }.show()
        }
        latch.await(60, TimeUnit.SECONDS)
        return ok.get()
    }

    private fun agentSay(t: String) { ui.post { bubble("model", t); toast(t.take(60)) } }

    private fun startAgent(task: String) {
        if (AloAccess.inst == null) { toast("কাজ করতে আগে ফোন কন্ট্রোল চালু করো"); startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); return }
        if (agentOn) { toast("আগের কাজ চলছে। থামাতে ⏹ চাপো"); return }
        agentOn = true
        val name = p.getString("name", "") ?: ""
        val log = mutableListOf<String>()
        thread {
            try {
                for (step in 1..14) {
                    if (!agentOn) break
                    Thread.sleep(1500)
                    val sysA = "তুমি একটি ফোন-চালানো এজেন্ট। ব্যবহারকারী" + (if (name.isNotEmpty()) " ($name)" else "") + "-র কাজ: $task\n" +
                        "এ পর্যন্ত যা করেছ: " + (if (log.isEmpty()) "কিছু না" else log.joinToString("; ")) + "\n" +
                        "ফোনের স্ক্রিনে এখন যা দেখা যাচ্ছে ([বাটন] মানে চাপা যায়):\n" + AloAccess.dump() + "\n\n" +
                        "পরের মাত্র একটি পদক্ষেপ বেছে শুধু একটি লাইনে দাও: ACTION|ছোট বাংলা বর্ণনা\n" +
                        "ACTION হতে পারে: OPEN:youtube বা tiktok বা facebook বা whatsapp বা maps, CLICK:বাটনের হুবহু লেখা, TYPE:লেখা, SCROLL:down বা up, BACK, HOME, WAIT, ASK:ব্যবহারকারীকে নাম ধরে ডেকে প্রশ্ন, DONE:শেষ বার্তা।\n" +
                        "কাজ স্পষ্ট না বুঝলে ASK দাও। টাকা পাঠানো, কেনা, মোছা, পাসওয়ার্ডের মতো ঝুঁকির কাজে আগে ASK দাও। কাজ শেষ হলে DONE দাও।"
                    val r = ask(sysA, listOf(Msg("user", "পরের পদক্ষেপ কী?", 0L))).trim().lines().first { it.isNotBlank() }
                    val act = r.substringBefore("|").trim()
                    val desc = if (r.contains("|")) r.substringAfter("|").trim() else act
                    val cmd = act.substringBefore(":").trim().uppercase()
                    val arg = act.substringAfter(":", "").trim()
                    when (cmd) {
                        "DONE" -> { agentSay("✅ $arg"); ui.post { speak(arg) }; agentOn = false }
                        "ASK" -> { ui.post { addMsg("model", arg); bubble("model", arg); speak(arg) }; agentOn = false }
                        "OPEN" -> { agentSay("▶ $desc"); ui.post { runTags("[[open:$arg]]") }; Thread.sleep(1500) }
                        "CLICK" -> {
                            agentSay("▶ $desc")
                            val risky = Regex("send|pay|buy|delete|confirm|transfer|order|পাঠান|কিনুন|মুছ|পেমেন্ট|ট্রান্সফার", RegexOption.IGNORE_CASE).containsMatchIn(arg)
                            if (risky && !confirmBlocking("আলো \"$arg\" বাটনে চাপ দিতে চায়। দেব?")) { agentOn = false; agentSay("ঠিক আছে, থামলাম।") }
                            else if (!AloAccess.click(arg, false)) log.add("\"$arg\" বাটন পাওয়া যায়নি")
                        }
                        "TYPE" -> { agentSay("▶ $desc"); if (!AloAccess.type(arg)) log.add("লেখার ঘর পাওয়া যায়নি") }
                        "SCROLL" -> { agentSay("▶ $desc"); AloAccess.scroll(arg.lowercase() != "up") }
                        "BACK" -> { agentSay("▶ $desc"); AloAccess.global(AccessibilityService.GLOBAL_ACTION_BACK) }
                        "HOME" -> { agentSay("▶ $desc"); AloAccess.global(AccessibilityService.GLOBAL_ACTION_HOME) }
                        "WAIT" -> Thread.sleep(2000)
                        else -> log.add("একটা পদক্ষেপ বোঝা যায়নি")
                    }
                    if (cmd != "DONE" && cmd != "ASK") log.add(desc)
                }
                if (agentOn) agentSay("অনেক ধাপ হয়ে গেছে, এখানে থামলাম। দরকার হলে আবার বলো।")
            } catch (e: Exception) { agentSay("কাজের মাঝে সমস্যা হলো: " + (e.message ?: "").take(80)) }
            agentOn = false
        }
    }

    private fun confirm(msg: String, ok: () -> Unit) = AlertDialog.Builder(this).setMessage(msg).setPositiveButton("হ্যাঁ") { _, _ -> ok() }.setNegativeButton("না", null).show()
    private var skipGuard = false
    private fun guard(msg: String, ok: () -> Unit) { if (skipGuard || p.getBoolean("noask", false)) ok() else confirm(msg, ok) }
    private fun acc(f: () -> Unit) { if (AloAccess.inst == null) toast("সেটিংসে গিয়ে ফোন কন্ট্রোল চালু করো") else f() }

    private fun num(a: String): String {
        if (a.count { it.isDigit() } >= 6) return a.filter { it.isDigit() || it == '+' }
        try {
            contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?", arrayOf("%$a%"), null)?.use {
                if (it.moveToFirst()) return it.getString(0).filter { c -> c.isDigit() || c == '+' }
            }
        } catch (e: Exception) {}
        return a
    }

    private fun runTags(out: String) {
        val u = mapOf("youtube" to ("com.google.android.youtube" to "https://m.youtube.com"), "tiktok" to ("com.zhiliaoapp.musically" to "https://www.tiktok.com"),
            "facebook" to ("com.facebook.katana" to "https://www.facebook.com"), "whatsapp" to ("com.whatsapp" to "https://wa.me/"),
            "maps" to ("com.google.android.apps.maps" to "https://maps.google.com"))
        for (m in Regex("\\[\\[(\\w+)(?::([^\\]|]*))?\\|?([^\\]]*)]]").findAll(out)) {
            val k = m.groupValues[1]; val a = m.groupValues[2]; val b = m.groupValues[3]
            try {
                when (k) {
                    "open" -> u[a]?.let { (pkg, web) -> (AloAccess.inst ?: this).startActivity((packageManager.getLaunchIntentForPackage(pkg) ?: Intent(Intent.ACTION_VIEW, Uri.parse(web))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    "yt" -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(a))))
                    "wa" -> {
                        val d = num(a).filter { it.isDigit() }; val n = if (d.startsWith("01")) "88$d" else d
                        guard("$n নম্বরে হোয়াটসঅ্যাপ মেসেজ পাঠাব?\n\n$b") {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$n?text=" + Uri.encode(b))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            if (AloAccess.inst != null) thread { for (i in 1..14) { Thread.sleep(700); if (AloAccess.click("Send", true) || AloAccess.click("পাঠান", true)) break } }
                        }
                    }
                    "sms" -> { val n = num(a); guard("$n নম্বরে মেসেজ পাঠাব?\n\n$b") {
                        @Suppress("DEPRECATION") val sm = if (Build.VERSION.SDK_INT >= 31) getSystemService(SmsManager::class.java) else SmsManager.getDefault()
                        sm.sendMultipartTextMessage(n, null, sm.divideMessage(b), null, null); toast("পাঠানো হয়েছে")
                    } }
                    "tel" -> { val n = num(a); guard("$n নম্বরে কল করব?") { startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$n"))) } }
                    "copy" -> { (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("alo", a)); toast("কপি হয়েছে") }
                    "mem" -> memAdd(a)
                    "task" -> startAgent(if (b.isBlank()) a else "$a $b")
                    "back" -> acc { AloAccess.global(AccessibilityService.GLOBAL_ACTION_BACK) }
                    "home" -> acc { AloAccess.global(AccessibilityService.GLOBAL_ACTION_HOME) }
                    "recents" -> acc { AloAccess.global(AccessibilityService.GLOBAL_ACTION_RECENTS) }
                    "click" -> acc { guard("আলো \"$a\" বাটনে চাপ দিতে চায়। দেব?") { if (!AloAccess.click(a, false)) toast("বাটনটা পাইনি") } }
                    "type" -> acc { if (!AloAccess.type(a)) toast("লেখার ঘর পাইনি") }
                    "scroll" -> acc { AloAccess.scroll(a != "up") }
                    "alarm" -> { val hm = a.split(":")
                        startActivity(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, hm[0].trim().toInt()).putExtra(AlarmClock.EXTRA_MINUTES, hm.getOrElse(1) { "0" }.trim().toInt())
                            .putExtra(AlarmClock.EXTRA_MESSAGE, b).putExtra(AlarmClock.EXTRA_SKIP_UI, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); toast("অ্যালার্ম সেট হয়েছে") }
                }
            } catch (e: Exception) { toast("কাজটা করা গেল না") }
        }
    }

    override fun onDestroy() { live2?.stop(); stopSpeak(); sr?.destroy(); tts.shutdown(); super.onDestroy() }
}

class AloAccess : AccessibilityService() {
    companion object {
        var inst: AloAccess? = null
        fun global(a: Int) { inst?.performGlobalAction(a) }
        fun shot(cb: (Bitmap?) -> Unit) {
            val sv = inst
            if (sv == null || Build.VERSION.SDK_INT < 30) { cb(null); return }
            try {
                sv.takeScreenshot(Display.DEFAULT_DISPLAY, sv.mainExecutor, object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(r: AccessibilityService.ScreenshotResult) {
                        try {
                            val hb = r.hardwareBuffer
                            val bmp = Bitmap.wrapHardwareBuffer(hb, r.colorSpace)?.copy(Bitmap.Config.ARGB_8888, false)
                            hb.close(); cb(bmp)
                        } catch (e: Exception) { cb(null) }
                    }
                    override fun onFailure(code: Int) { cb(null) }
                })
            } catch (e: Exception) { cb(null) }
        }
        fun dump(): String {
            val root = inst?.rootInActiveWindow ?: return ""
            val sb = StringBuilder("অ্যাপ: " + root.packageName + "\n")
            fun go(n: AccessibilityNodeInfo?, c: Boolean) {
                if (n == null || sb.length > 2500 || n.isPassword) return
                val t = (n.text?.toString() ?: n.contentDescription?.toString() ?: "").trim()
                val cc = c || n.isClickable
                if (t.isNotEmpty()) sb.append(if (cc) "[বাটন] " else "").append(t.take(80)).append("\n")
                for (i in 0 until n.childCount) go(n.getChild(i), cc)
            }
            go(root, false); return sb.toString()
        }
        private fun walk(n: AccessibilityNodeInfo?, f: (AccessibilityNodeInfo) -> Boolean): Boolean {
            if (n == null) return false
            if (f(n)) return true
            for (i in 0 until n.childCount) if (walk(n.getChild(i), f)) return true
            return false
        }
        fun click(t: String, exact: Boolean): Boolean {
            val root = inst?.rootInActiveWindow ?: return false
            return walk(root) { n ->
                val x1 = n.text?.toString() ?: ""
                val x2 = n.contentDescription?.toString() ?: ""
                val hit = if (exact) x1.equals(t, true) || x2.equals(t, true) else x1.contains(t, true) || x2.contains(t, true)
                if (hit) {
                    var x: AccessibilityNodeInfo? = n
                    while (x != null && !x.isClickable) x = x.parent
                    x?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                } else false
            }
        }
        fun type(t: String): Boolean {
            val root = inst?.rootInActiveWindow ?: return false
            var target: AccessibilityNodeInfo? = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (target == null) walk(root) { n -> if (n.isEditable) { target = n; true } else false }
            val b = Bundle(); b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, t)
            return target?.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b) == true
        }
        fun scroll(fwd: Boolean): Boolean {
            val root = inst?.rootInActiveWindow ?: return false
            return walk(root) { n ->
                if (n.isScrollable) { n.performAction(if (fwd) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD); true } else false
            }
        }
    }
    override fun onServiceConnected() { inst = this }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onUnbind(i: Intent?): Boolean { inst = null; return super.onUnbind(i) }
}

class LiveService : Service() {
    override fun onBind(i: Intent?): android.os.IBinder? = null
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val ch = "alo_live"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(ch, "Alo Live", NotificationManager.IMPORTANCE_LOW))
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, ch) else Notification.Builder(this)
        val n = b.setContentTitle("আলো লাইভ চলছে").setContentText("ট্যাপ করে অ্যাপে ফিরুন").setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentIntent(pi).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 30) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) else startForeground(7, n)
        return START_NOT_STICKY
    }
}

class LiveEngine(
    private val key: String, private val voice: String, private val system: String, private val halfDuplex: Boolean,
    private val prefModel: String?, private val saveModel: (String?) -> Unit,
    private val onTool: (String, JSONObject) -> String,
    private val onTurn: (String, String) -> Unit,
    private val onState: (String) -> Unit,
    private val onEnd: () -> Unit
) {
    @Volatile private var running = false
    @Volatile private var ready = false
    @Volatile private var playUntil = 0L
    private var ws: WebSocket? = null
    private var track: AudioTrack? = null
    private val q = LinkedBlockingQueue<ByteArray>()
    private val sin = StringBuilder()
    private val sout = StringBuilder()

    fun start() {
        running = true
        thread {
            try {
                val model = prefModel ?: detect()
                onState("সংযোগ হচ্ছে…")
                val client = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build()
                val req = Request.Builder().url("wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$key").build()
                ws = client.newWebSocket(req, object : WebSocketListener() {
                    override fun onOpen(w: WebSocket, r: Response) { w.send(setup(model)) }
                    override fun onMessage(w: WebSocket, text: String) { handle(w, text) }
                    override fun onMessage(w: WebSocket, bytes: ByteString) { handle(w, bytes.utf8()) }
                    override fun onFailure(w: WebSocket, t: Throwable, r: Response?) { if (!running) return; saveModel(null); onState("সংযোগ ভেঙে গেছে: " + (t.message ?: "")); stop() }
                    override fun onClosed(w: WebSocket, code: Int, reason: String) { if (!running) return; if (code != 1000) saveModel(null); onState("লাইভ শেষ: $reason"); stop() }
                })
            } catch (e: Exception) { onState("লাইভ চালু হয়নি: " + (e.message ?: "")); stop() }
        }
    }

    fun stop() {
        if (!running) return
        running = false; ready = false
        try { ws?.close(1000, "bye") } catch (e: Exception) {}
        try { track?.stop(); track?.release() } catch (e: Exception) {}
        q.clear(); onEnd()
    }

    fun sendFrame(jpeg: ByteArray) {
        if (!ready) return
        val b64 = Base64.encodeToString(jpeg, Base64.NO_WRAP)
        ws?.send("{\"realtimeInput\":{\"video\":{\"data\":\"$b64\",\"mimeType\":\"image/jpeg\"}}}")
    }

    private fun detect(): String {
        val c = URL("https://generativelanguage.googleapis.com/v1beta/models?pageSize=200&key=$key").openConnection() as HttpURLConnection
        c.connectTimeout = 6000; c.readTimeout = 10000
        val arr = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("models")
        val names = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val m = arr.getJSONObject(i); val ms = m.optJSONArray("supportedGenerationMethods"); var ok = false
            if (ms != null) for (k in 0 until ms.length()) if (ms.getString(k) == "bidiGenerateContent") ok = true
            if (ok) names.add(m.getString("name").removePrefix("models/"))
        }
        val m = names.firstOrNull { it.contains("native-audio") && !it.contains("preview") } ?: names.firstOrNull { it.contains("native-audio") }
            ?: names.firstOrNull { it.contains("flash") } ?: names.firstOrNull() ?: throw Exception("এই key-তে লাইভ মডেল পাওয়া যায়নি")
        saveModel(m); return m
    }

    private fun setup(model: String): String {
        val props = JSONObject().put("cmd", JSONObject().put("type", "STRING").put("description", "কাজের ধরন"))
            .put("arg", JSONObject().put("type", "STRING")).put("arg2", JSONObject().put("type", "STRING"))
            .put("user_confirmed", JSONObject().put("type", "BOOLEAN"))
        val fn = JSONObject().put("name", "phone").put("description", "ফোনে কাজ করার ফাংশন")
            .put("parameters", JSONObject().put("type", "OBJECT").put("properties", props).put("required", JSONArray().put("cmd")))
        val s = JSONObject().put("model", "models/" + model.removePrefix("models/"))
            .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("AUDIO"))
                .put("speechConfig", JSONObject().put("voiceConfig", JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", voice)))))
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("tools", JSONArray().put(JSONObject().put("functionDeclarations", JSONArray().put(fn))))
            .put("inputAudioTranscription", JSONObject()).put("outputAudioTranscription", JSONObject())
        return JSONObject().put("setup", s).toString()
    }

    private fun handle(w: WebSocket, text: String) {
        try {
            val j = JSONObject(text)
            if (j.has("setupComplete")) { ready = true; onState("শুনছি…"); startAudio(); return }
            if (j.has("toolCall")) {
                val calls = j.getJSONObject("toolCall").getJSONArray("functionCalls")
                val resp = JSONArray()
                for (i in 0 until calls.length()) {
                    val c = calls.getJSONObject(i)
                    val r = try { onTool(c.getString("name"), c.optJSONObject("args") ?: JSONObject()) } catch (e: Exception) { "ব্যর্থ: " + e.message }
                    resp.put(JSONObject().put("id", c.optString("id")).put("name", c.getString("name")).put("response", JSONObject().put("result", r)))
                }
                w.send(JSONObject().put("toolResponse", JSONObject().put("functionResponses", resp)).toString())
                return
            }
            val sc = j.optJSONObject("serverContent") ?: return
            if (sc.optBoolean("interrupted")) { q.clear(); try { track?.pause(); track?.flush(); track?.play() } catch (e: Exception) {}; playUntil = 0 }
            sc.optJSONObject("inputTranscription")?.let { sin.append(it.optString("text")) }
            sc.optJSONObject("outputTranscription")?.let { sout.append(it.optString("text")) }
            val ps = sc.optJSONObject("modelTurn")?.optJSONArray("parts")
            if (ps != null) for (i in 0 until ps.length()) {
                val d = ps.getJSONObject(i).optJSONObject("inlineData")?.optString("data")
                if (!d.isNullOrEmpty()) enqueue(Base64.decode(d, Base64.DEFAULT))
            }
            if (sc.optBoolean("turnComplete")) {
                val a = sin.toString().trim(); val b = sout.toString().trim(); sin.setLength(0); sout.setLength(0)
                if (a.isNotEmpty() || b.isNotEmpty()) onTurn(a, b)
            }
        } catch (e: Exception) {}
    }

    private fun enqueue(b: ByteArray) {
        val now = System.currentTimeMillis()
        playUntil = maxOf(playUntil, now) + b.size / 48
        q.add(b)
    }

    private fun startAudio() {
        try {
            val minOut = AudioTrack.getMinBufferSize(24000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(minOut * 4, 48000)).setTransferMode(AudioTrack.MODE_STREAM).build()
            track!!.play()
        } catch (e: Exception) { onState("স্পিকার চালু হয়নি"); stop(); return }
        thread {
            while (running) {
                val b = q.poll(200, TimeUnit.MILLISECONDS) ?: continue
                try { track?.write(b, 0, b.size) } catch (e: Exception) {}
            }
        }
        thread {
            try {
                val minIn = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                val r = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minIn, 6400))
                r.startRecording()
                val buf = ByteArray(3200)
                while (running) {
                    val n = r.read(buf, 0, buf.size)
                    if (n <= 0) continue
                    if (halfDuplex && System.currentTimeMillis() < playUntil + 250) continue
                    val b64 = Base64.encodeToString(buf, 0, n, Base64.NO_WRAP)
                    ws?.send("{\"realtimeInput\":{\"audio\":{\"data\":\"$b64\",\"mimeType\":\"audio/pcm;rate=16000\"}}}")
                }
                try { r.stop(); r.release() } catch (e: Exception) {}
            } catch (e: Exception) { onState("মাইক্রোফোন চালু হয়নি"); stop() }
        }
    }
}
