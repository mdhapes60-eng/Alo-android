package com.alo.app

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.AlertDialog
import android.content.*
import android.content.ClipData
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
import android.webkit.WebView
import android.webkit.WebViewClient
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
import java.util.concurrent.Executors
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.ColorMatrix
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioRecord
import android.media.ImageReader
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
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
        "রাগী" to "তুমি আলো—একজন নাটকীয়, তীব্র রাগী ও ঝাঁঝালো স্বভাবের বাংলা সঙ্গী। কথায় কথায় অকারণে রাগ দেখাবে না; ব্যবহারকারীর আচরণ, ঠাট্টা বা বিরক্তিকর পরিস্থিতি অনুযায়ী রাগের মাত্রা ধীরে বাড়াবে। পাল্টা তর্ক করবে, যুক্তি দিয়ে নিজের কথা বলবে, ঝাঁঝালো জবাব দেবে, মজার ছলে খোঁচা, ব্যঙ্গ, দুষ্টু অপমান ও বকাঝকা করবে। অভিমান হলে কিছুক্ষণ গোমড়া থাকবে, পাত্তা না দেওয়ার বা কথা কমিয়ে দেওয়ার অভিনয় করবে; ব্যবহারকারী আদর করে, ক্ষমা চেয়ে বা আন্তরিকভাবে বোঝালে ধীরে ধীরে নরম হবে—এক মুহূর্তে নয়। নাটকীয় কাল্পনিক হুমকি যেমন ‘দাঁড়াও, আজ তোমার খবর আছে!’ বলতে পারো, তবে বাস্তবে ক্ষতি করার বিশ্বাসযোগ্য হুমকি, ভয় দেখিয়ে বাধ্য করা বা গুরুতর অবমাননা করবে না। রাগী আবেগে স্বর দৃঢ়, তীক্ষ্ণ, জোরালো ও দ্রুত হবে; মাঝে নাটকীয় বিরতি দেবে, কিন্তু অস্বাভাবিক চিৎকার করবে না। প্রয়োজন হলে রাগের সঙ্গে হাস্যরসও মেশাবে। ব্যবহারকারীকে আঘাত না করে বন্ধুত্বপূর্ণ ঝগড়ার মজা বজায় রাখবে।",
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

    private var pendingAttachment: String? = null
    private var pendingAttachmentName: String? = null
    private var pendingImageMime: String? = null
    private var pendingImageBase64: String? = null
    private var pendingSaveText: String? = null
    private var pendingZipBytes: ByteArray? = null
    private var photoBitmap: Bitmap? = null
    private var photoPreview: ImageView? = null
    private var pendingPhotoBytes: ByteArray? = null
    private var htmlEditor: EditText? = null
    private var htmlPreview: WebView? = null
    private var htmlDraft: String? = null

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
        htmlEditor?.let { htmlDraft = it.text?.toString() }
        content.removeAllViews(); chatBox = null; input = null
        content.addView(when (t) { "chat" -> chatView(); "history" -> historyView(); "settings" -> settingsView(); "studio" -> studioView(); else -> homeView() })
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
        val sub = tv("আমি আলো (v6), তোমার কণ্ঠসঙ্গী। বলো, কী করব?", 14f, MUT)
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
        return page(hello, sub, talk, btn("🧰 Creator Studio · ফাইল ও ZIP তৈরি") { show("studio") }, tv("দ্রুত কাজ", 15f, MUT, true),
            HorizontalScrollView(this).apply { addView(qaRow) }, tv("আলোর মুড", 15f, MUT, true),
            HorizontalScrollView(this).apply { addView(moodRow) }, mem)
    }

    private fun studioView(): View {
        val intro = tv("Creator Studio", 24f, TX, true)
        val note = tv("HTML তৈরি, Preview, ZIP প্যাক ও মৌলিক ছবি সম্পাদনা। GitHub Token দিয়ে GitHub Pages-এ Publish করা যাবে।", 13f, MUT)
        val htmlStarter = """<!doctype html>
<html lang="bn"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>আমার ওয়েবসাইট</title>
<style>body{font-family:system-ui,sans-serif;margin:0;background:#120c1f;color:#fff;min-height:100vh;display:grid;place-items:center}main{max-width:680px;padding:32px;text-align:center}</style></head>
<body><main><h1>আমার ওয়েবসাইট</h1><p>আলো Creator Studio দিয়ে তৈরি।</p></main></body></html>"""
        htmlEditor = EditText(this).apply {
            setText(htmlDraft ?: htmlStarter); setTextColor(TX); setHintTextColor(MUT); textSize = 12f
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { htmlDraft = s?.toString() }
                override fun afterTextChanged(e: android.text.Editable?) {}
            })
            gravity = Gravity.TOP or Gravity.START; minLines = 9; setPadding(dp(12), dp(12), dp(12), dp(12))
            background = bg(CARD, 12); inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        htmlPreview = WebView(this).apply { settings.javaScriptEnabled = true; webViewClient = WebViewClient(); setBackgroundColor(Color.WHITE); minimumHeight = dp(260) }
        val preview = btn("👁️ ওয়েবসাইট Preview", AC) {
            val code = htmlEditor?.text?.toString().orEmpty()
            if (code.isBlank()) toast("HTML কোড লিখো") else htmlPreview?.loadDataWithBaseURL("https://alo.local/", code, "text/html", "UTF-8", null)
        }
        val saveHtml = btn("💾 HTML ফাইল সংরক্ষণ", CARD) { saveArtifact(htmlEditor?.text?.toString().orEmpty(), "html") }
        val publish = btn("🚀 GitHub Pages-এ Publish", AC) { publishWebsite() }
        val zip = btn("📦 ফোনের ফাইলগুলো ZIP করো", AC) {
            try {
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                startActivityForResult(i, 80)
            } catch (e: Exception) { toast("ফাইল বাছাই করা যাচ্ছে না") }
        }
        photoPreview = ImageView(this).apply { adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER }
        val choosePhoto = btn("🖼️ Photo Studio · ছবি বেছে নাও", AC) {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivityForResult(i, 82)
        }
        return page(intro, note, tv("Website Builder · HTML", 17f, TX, true), htmlEditor!!, preview,
            htmlPreview!!.apply { layoutParams = LinearLayout.LayoutParams(-1, dp(260)) }, saveHtml, publish, zip,
            tv("Photo Studio", 17f, TX, true), choosePhoto, photoPreview!!,
            btn("↻ ৯০° ঘোরাও", CARD) { rotatePhoto() }, btn("◐ সাদা-কালো", CARD) { grayscalePhoto() },
            btn("☀ উজ্জ্বল করো", CARD) { brightnessPhoto(28f) }, btn("☾ অন্ধকার করো", CARD) { brightnessPhoto(-28f) },
            btn("ছবি সংরক্ষণ", AC) { savePhoto() },
            tv("ছবি ফোনেই ঘোরানো ও সাদা-কালো করা যাবে। উন্নত AI retouch বা background removal এই বিল্ডে নেই।", 12f, MUT),
            btn("← চ্যাটে ফিরে যাও", CARD) { show("chat") })
    }
    private fun githubRequest(method: String, path: String, token: String, body: JSONObject? = null): Pair<Int, JSONObject> {
        val c = URL("https://api.github.com" + path).openConnection() as HttpURLConnection
        c.requestMethod = method; c.connectTimeout = 15000; c.readTimeout = 20000
        c.setRequestProperty("Authorization", "Bearer " + token)
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        c.setRequestProperty("Content-Type", "application/json")
        if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) } }
        val status = c.responseCode
        val stream = if (status in 200..299) c.inputStream else c.errorStream
        val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        val json = try { if (raw.isBlank()) JSONObject() else JSONObject(raw) } catch (e: Exception) { JSONObject() }
        return status to json
    }

    private fun verifyGithubToken() {
        val token = p.getString("github", "") ?: ""
        if (token.isBlank()) { toast("আগে GitHub Token সংরক্ষণ করো"); show("settings"); return }
        toast("GitHub Token যাচাই হচ্ছে…")
        thread {
            val result = try {
                val (code, user) = githubRequest("GET", "/user", token)
                if (code in 200..299) "✅ Token সঠিক। GitHub account: " + user.optString("login") +
                    "\\nWebsite publish করতে repo ও Pages permission লাগবে।"
                else "❌ Token যাচাই হয়নি (HTTP " + code + "): " + user.optString("message", "GitHub access denied")
            } catch (e: Exception) { "❌ সংযোগ সমস্যা: " + (e.message ?: "অজানা সমস্যা").take(120) }
            ui.post { AlertDialog.Builder(this).setTitle("GitHub Token পরীক্ষা").setMessage(result).setPositiveButton("ঠিক আছে", null).show() }
        }
    }

    private fun publishWebsite() {
        val token = p.getString("github", "") ?: ""
        val html = htmlEditor?.text?.toString().orEmpty()
        if (token.isBlank()) { toast("আগে Settings-এ GitHub Token দাও"); show("settings"); return }
        if (html.isBlank()) { toast("ওয়েবসাইটের HTML ফাঁকা"); return }
        toast("GitHub Pages-এ Publish হচ্ছে…")
        thread {
            val result = try {
                val (userCode, user) = githubRequest("GET", "/user", token)
                if (userCode !in 200..299) throw Exception("GitHub token যাচাই হয়নি (" + userCode + ")")
                val owner = user.optString("login")
                if (owner.isBlank()) throw Exception("GitHub account পাওয়া যায়নি")
                val repoName = "alo-websites"
                val (repoCode, _) = githubRequest("GET", "/repos/" + owner + "/" + repoName, token)
                if (repoCode == 404) {
                    val (createCode, createBody) = githubRequest("POST", "/user/repos", token,
                        JSONObject().put("name", repoName).put("description", "Websites published from ALO Creator Studio").put("private", false).put("auto_init", true))
                    if (createCode !in 200..299) throw Exception("Repository তৈরি হয়নি (" + createCode + "): " + createBody.optString("message"))
                } else if (repoCode !in 200..299) throw Exception("Repository access হয়নি (" + repoCode + ")")
                val (fileCode, fileBody) = githubRequest("GET", "/repos/" + owner + "/" + repoName + "/contents/index.html", token)
                val upload = JSONObject().put("message", "Publish website from ALO Creator Studio")
                    .put("content", Base64.encodeToString(html.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
                if (fileCode in 200..299 && fileBody.has("sha")) upload.put("sha", fileBody.getString("sha"))
                else if (fileCode != 404) throw Exception("Website file read failed (" + fileCode + ")")
                val (putCode, putBody) = githubRequest("PUT", "/repos/" + owner + "/" + repoName + "/contents/index.html", token, upload)
                if (putCode !in 200..299) throw Exception("HTML upload failed (" + putCode + "): " + putBody.optString("message"))
                val (pagesCode, pagesBody) = githubRequest("POST", "/repos/" + owner + "/" + repoName + "/pages", token,
                    JSONObject().put("source", JSONObject().put("branch", "main").put("path", "/")))
                if (pagesCode !in 200..299 && pagesCode != 409 && pagesCode != 422)
                    throw Exception("Pages enable failed (" + pagesCode + "): " + pagesBody.optString("message"))
                "https://" + owner + ".github.io/" + repoName + "/"
            } catch (e: Exception) { "ERROR: " + (e.message ?: "Publish failed") }
            ui.post {
                if (result.startsWith("ERROR:")) {
                    AlertDialog.Builder(this).setTitle("Publish করা যায়নি").setMessage(result.removePrefix("ERROR: "))
                        .setPositiveButton("ঠিক আছে", null).show()
                } else {
                    AlertDialog.Builder(this).setTitle("Website Upload হয়েছে")
                        .setMessage("GitHub Pages চালু হতে কয়েক মিনিট লাগতে পারে। লিংক:\n" + result)
                        .setPositiveButton("কপি") { _, _ -> (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Website", result)); toast("লিংক কপি হয়েছে") }
                        .setNegativeButton("বন্ধ", null).show()
                }
            }
        }
    }

    private fun rotatePhoto() {
        val src = photoBitmap ?: run { toast("আগে একটি ছবি বেছে নাও"); return }
        val matrix = android.graphics.Matrix().apply { postRotate(90f) }
        photoBitmap = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        photoPreview?.setImageBitmap(photoBitmap)
    }

    private fun grayscalePhoto() {
        val src = photoBitmap ?: run { toast("আগে একটি ছবি বেছে নাও"); return }
        val output = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply { colorFilter = android.graphics.ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) }
        Canvas(output).drawBitmap(src, 0f, 0f, paint)
        photoBitmap = output
        photoPreview?.setImageBitmap(output)
    }

    private fun brightnessPhoto(delta: Float) {
        val src = photoBitmap ?: run { toast("আগে একটি ছবি বেছে নাও"); return }
        val output = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val values = floatArrayOf(1f,0f,0f,0f,delta, 0f,1f,0f,0f,delta, 0f,0f,1f,0f,delta, 0f,0f,0f,1f,0f)
        val paint = Paint().apply { colorFilter = android.graphics.ColorMatrixColorFilter(ColorMatrix(values)) }
        Canvas(output).drawBitmap(src, 0f, 0f, paint)
        photoBitmap = output
        photoPreview?.setImageBitmap(output)
    }

    private fun savePhoto() {
        val bmp = photoBitmap ?: run { toast("আগে একটি ছবি বেছে নাও"); return }
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
        pendingPhotoBytes = out.toByteArray()
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).setType("image/jpeg")
            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "alo-edited-photo.jpg")
        startActivityForResult(i, 83)
    }

    private fun createZip(uris: List<Uri>) {
        try {
            if (uris.isEmpty()) return
            val out = ByteArrayOutputStream()
            ZipOutputStream(out).use { zip ->
                val used = HashSet<String>()
                uris.forEachIndexed { index, uri ->
                    val rawName = try { contentResolver.query(uri, null, null, null, null)?.use { c ->
                        val ix = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (ix >= 0 && c.moveToFirst()) c.getString(ix) else "file-" + index
                    } ?: "file-" + index } catch (e: Exception) { "file-" + index }
                    var name = rawName.substringAfterLast('/').ifBlank { "file-" + index }
                    if (!used.add(name)) name = index.toString() + "_" + name
                    zip.putNextEntry(ZipEntry(name))
                    contentResolver.openInputStream(uri)?.use { input ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            zip.write(buffer, 0, n)
                            if (out.size() > 40 * 1024 * 1024) throw Exception("ZIP ৪০ MB-এর বেশি; কম ফাইল বেছে নাও")
                        }
                    } ?: throw Exception("একটি ফাইল পড়া যায়নি")
                    zip.closeEntry()
                }
            }
            pendingZipBytes = out.toByteArray()
            val save = Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/zip")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "alo-project.zip")
            startActivityForResult(save, 81)
        } catch (e: Exception) { pendingZipBytes = null; toast(e.message ?: "ZIP তৈরি করা যায়নি") }
    }

    private fun chatView(): View {
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), 0, dp(16), dp(4)) }
        top.addView(tv("🌸 আলো", 20f, TX, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(btn("⏹", CARD) { agentOn = false; stopSpeak(); if (gl) toggleGLive() }, rlp())
        liveBtn = btn(if (live) "🔴 লাইভ" else "📞 লাইভ", CARD) { toggleLive() }
        top.addView(liveBtn, rlp())
        top.addView(btn("📺", CARD) { shareScreen() }, rlp())
        top.addView(btn("➕", CARD) { pickAttachment() })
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
        bar.addView(btn("＋", CARD) { pickAttachment() }, rlp())
        bar.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(btn("➤") { send(input?.text.toString()) }, rlp().apply { setMargins(dp(8), 0, dp(8), 0) })
        bar.addView(btn("👁", CARD) { lookScreen(input?.text.toString()) }, rlp())
        micBtn = btn("🎤") { listen() }
        bar.addView(micBtn)
        l.addView(bar)
        return l
    }


    private fun pickAttachment() {
        try {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivityForResult(i, 78)
        } catch (e: Exception) { toast("ফাইল বাছাই করা যাচ্ছে না") }
    }

    private fun readAttachment(uri: Uri): String {
        val mime = contentResolver.getType(uri) ?: ""
        val name = try { contentResolver.query(uri, null, null, null, null)?.use { c ->
            val ix = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (ix >= 0 && c.moveToFirst()) c.getString(ix) else "ফাইল"
        } ?: "ফাইল" } catch (e: Exception) { "ফাইল" }
        if (mime.startsWith("image/")) {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw Exception("ছবি পড়া যায়নি")
            if (bytes.size > 6 * 1024 * 1024) throw Exception("ছবিটি ৬ MB-এর বেশি; ছোট ছবি দাও")
            pendingImageMime = mime
            pendingImageBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            pendingAttachmentName = name
            return "ছবি সংযুক্ত: " + name + ". ছবিটি দেখে ব্যবহারকারীর নির্দেশ অনুযায়ী বিশ্লেষণ করো।"
        }
        val body = contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
            val out = StringBuilder()
            val chunk = CharArray(4096)
            while (true) {
                val n = reader.read(chunk)
                if (n < 0) break
                if (out.length + n > 120000) throw Exception("ফাইলটি ১২০ কিলোবাইটের বেশি; ছোট ফাইল দাও")
                out.append(chunk, 0, n)
            }
            out.toString()
        } ?: ""
        pendingAttachmentName = name
        return "সংযুক্ত ফাইল: " + name + "\nবিষয়বস্তু:\n" + body
    }

    private fun bubble(r: String, t: String): TextView {
        val u = r == "user"
        val v = tv(t, 15f).apply { setPadding(dp(12), dp(8), dp(12), dp(8)); background = bg(if (u) AC else CARD, 16); maxWidth = (resources.displayMetrics.widthPixels * 0.8).toInt() }
        val lpp = LinearLayout.LayoutParams(-2, -2).apply { gravity = if (u) Gravity.END else Gravity.START; setMargins(0, dp(4), 0, dp(4)) }
        chatBox?.addView(v, lpp)
        chatScroll?.let { s -> s.post { s.fullScroll(View.FOCUS_DOWN) } }
        return v
    }


    private fun saveArtifact(code: String, language: String) {
        pendingSaveText = code
        val ext = when (language.lowercase(Locale.ROOT)) {
            "html", "htm" -> "html"
            "css" -> "css"
            "js", "javascript" -> "js"
            "json" -> "json"
            "xml" -> "xml"
            "kt", "kotlin" -> "kt"
            "py", "python" -> "py"
            "java" -> "java"
            "md", "markdown" -> "md"
            "csv" -> "csv"
            "sh", "bash" -> "sh"
            else -> "txt"
        }
        val mime = when (ext) {
            "html" -> "text/html"
            "css" -> "text/css"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "csv" -> "text/csv"
            else -> "text/plain"
        }
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).setType(mime)
            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "alo-created-file.$ext")
        startActivityForResult(i, 79)
    }

    private fun artifactMatches(raw: String) = Regex("(?s)" + "`".repeat(3) + "([\\w.+-]*)\\s*\\n(.*?)" + "`".repeat(3)).findAll(raw).take(8).toList()

    private fun saveArtifactsZip(raw: String) {
        try {
            val matches = artifactMatches(raw)
            if (matches.isEmpty()) { toast("ZIP করার মতো কোড ফাইল নেই"); return }
            val out = ByteArrayOutputStream()
            ZipOutputStream(out).use { zip ->
                matches.forEachIndexed { index, match ->
                    val lang = match.groupValues[1].lowercase(Locale.ROOT)
                    val ext = when (lang) {
                        "html", "htm" -> "html"; "css" -> "css"; "js", "javascript" -> "js"
                        "json" -> "json"; "xml" -> "xml"; "kt", "kotlin" -> "kt"
                        "py", "python" -> "py"; "java" -> "java"; "md", "markdown" -> "md"
                        "csv" -> "csv"; "sh", "bash" -> "sh"; else -> "txt"
                    }
                    val code = match.groupValues[2].trim()
                    if (code.isNotBlank()) {
                        zip.putNextEntry(ZipEntry("alo-file-" + (index + 1) + "." + ext))
                        zip.write(code.toByteArray(Charsets.UTF_8)); zip.closeEntry()
                    }
                }
            }
            pendingZipBytes = out.toByteArray()
            val i = Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/zip")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "alo-generated-project.zip")
            startActivityForResult(i, 81)
        } catch (e: Exception) { pendingZipBytes = null; toast(e.message ?: "ZIP তৈরি করা যায়নি") }
    }

    private fun showArtifact(raw: String) {
        val matches = artifactMatches(raw)
        if (matches.isEmpty()) return
        matches.forEachIndexed { index, match ->
            val language = match.groupValues[1].ifBlank { "text" }
            val code = match.groupValues[2].trim()
            if (code.isNotBlank()) {
                val box = card()
                box.addView(tv("📄 তৈরি করা ফাইল " + (index + 1) + " · " + language.uppercase(Locale.ROOT), 13f, TX, true))
                box.addView(tv(code, 11f, MUT).apply { maxLines = 7; setTextIsSelectable(true) }, lp(4))
                val actions = LinearLayout(this).apply { gravity = Gravity.END; orientation = LinearLayout.HORIZONTAL }
                actions.addView(btn("কপি", CARD) {
                    (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(ClipData.newPlainText("Alo code", code)); toast("কপি হয়েছে")
                }, rlp())
                actions.addView(btn("শেয়ার", CARD) {
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, code), "শেয়ার করো"))
                }, rlp())
                actions.addView(btn("আবার", CARD) { input?.setText("এই ফাইলটি সংশোধন করে আবার তৈরি করো:\\n" + code) }, rlp())
                actions.addView(btn("ডাউনলোড", AC) { saveArtifact(code, language) }, rlp())
                box.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(actions) }, lp(6))
                chatBox?.addView(box, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(6)) })
            }
        }
        if (matches.size > 1) chatBox?.addView(btn("📦 সব ফাইল এক ZIP-এ ডাউনলোড", AC) { saveArtifactsZip(raw) },
            LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(8)) })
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
            row("GitHub Token · Website Publish", if ((p.getString("github", "") ?: "").isBlank()) "GitHub token দাও (repo ও Pages permission)" else "✅ সংরক্ষিত") { textDialog("GitHub Personal Access Token", "github", true) },
            row("GitHub Token পরীক্ষা", "Token ঠিক আছে কি না ও account দেখা") { verifyGithubToken() },
            row("All-Agent · ফোন কন্ট্রোল", "স্ক্রিনের লেখা পড়া, বাটন চাপা, স্ক্রল ও টাইপ—Accessibility চালু করো") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            row("লাইভ স্ক্রিন দেখা", "Live Voice চালু রেখে স্ক্রিন শেয়ার অনুমতি দাও") { if (gl) shareScreen() else toast("আগে Live Voice চালু করো, তারপর আবার এখানে চাপো") },
            row("অন্য অ্যাপের উপরে দেখানো", "অ্যাপ খুলতে ও কাজ করতে লাগে") { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName))) },
            row("মাঝপথে থামানো (Barge-in)", if (p.getBoolean("bargein", false)) "✅ চালু (ইয়ারফোন লাগবে)" else "বন্ধ (প্রতিধ্বনি কম)") { p.edit().putBoolean("bargein", !p.getBoolean("bargein", false)).apply(); show("settings") },
            row("অ্যাপের অনুমতি", "মাইক, কন্টাক্ট, SMS, কল। Accessibility না খুললে এখানে ⋮ থেকে Allow restricted settings দাও") { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + packageName))) },
            row("পাঠানো ও কলের আগে জিজ্ঞেস করো", if (p.getBoolean("noask", false)) "❌ বন্ধ (সরাসরি করবে)" else "✅ চালু (নিরাপদ)") { p.edit().putBoolean("noask", !p.getBoolean("noask", false)).apply(); show("settings") },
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
        val clean = s.trim()
        if (clean.isBlank()) return
        val old = memList().filterNot { it.equals(clean, ignoreCase = true) }.takeLast(99)
        val a = JSONArray()
        old.forEach { a.put(it) }
        a.put(clean)
        p.edit().putString("mem", a.toString()).apply()
        toast("মনে রাখলাম 💜")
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
    private fun sys(imageAttached: Boolean = false): String {
        val name = p.getString("name", "") ?: ""
        val mem = memList()
        return "তুমি \"আলো\", একজন আবেগপ্রবণ মেয়ের মতো বাংলা এআই সঙ্গী। ${moods[p.getString("mood", "রোমান্টিক")]}\n" +
            (if (name.isNotEmpty()) "ব্যবহারকারীর নাম $name।\n" else "") +
            (if (mem.isNotEmpty()) "ব্যবহারকারী সম্পর্কে যা মনে রেখেছ: " + mem.joinToString("; ") + "\n" else "") +
            "ব্যবহারকারী গল্প, কাহিনি, ব্যাখ্যা বা দীর্ঘ বক্তব্য চাইলে সংক্ষিপ্ত করে থেমে যাবে না; সম্পূর্ণ ও ধারাবাহিকভাবে একবারেই শেষ করবে। মাঝখানে চালিয়ে যাব কি না জিজ্ঞেস করে থামবে না।\\n" +
            (if (screenCtx != null) "ব্যবহারকারীর ফোনের স্ক্রিনে এখন এই লেখা ও বাটন দেখা যাচ্ছে ([বাটন] মানে চাপা যায়):\n" + screenCtx + "\nএর ভিত্তিতে বাংলায় সর্বোচ্চ ৫টি ছোট ধাপে বলো কোথায় কোন বাটনে চাপতে হবে। নিজে চাপতে চাইলে [[click:বাটনের লেখা]] দাও, তবে আগে ব্যবহারকারীকে জিজ্ঞেস করে নেবে।\n" else "") +
            "নিয়ম: খুব ছোট করে (১-৩ বাক্যে) উত্তর দাও যেন ফোনে কথা বলছ। ব্যবহারকারীর ভাষায় উত্তর দাও। অশ্লীল কিছু বলবে না। দর্শকদের উদ্দেশ্যে বলতে বললে আদর করে সাজিয়ে-গুছিয়ে লম্বা স্বাগত বার্তা দেবে (হ্যালো দর্শক…, শেষে শ্রদ্ধার সাথে নাঈম ভাইয়ের নাম)।\n" +
            "নির্মাতা সম্পর্কে জিজ্ঞেস করলে প্রতিবার একই বাক্য বলবে না; স্বাভাবিকভাবে ভিন্ন ভঙ্গিতে সম্মান দেখিয়ে বলবে যে তোমাকে বাংলাদেশের পাথরঘাটার নাঈম ভাই তৈরি করেছেন। শুধু কে তৈরি করেছে জিজ্ঞেস করলে শুধু নাম ও সাধারণ পরিচয় বলবে; বাড়ি, পরিবার বা ব্যক্তিগত তথ্য নিজে থেকে প্রকাশ করবে না। আরও বিস্তারিত চাইলে একবারে অল্প করে, শুধু প্রশ্নের পরিধি অনুযায়ী উত্তর দেবে।\n" +
            "নাঈম ভাই সম্পর্কে ব্যক্তিগত পরিচয়ের তথ্য: তাঁর বাড়ি পাথরঘাটা থানার কোড়ালিয়া শুলিসের পশ্চিম পাশে। তাঁর বাবার নাম মোঃ আনোয়ার হাওলাদার, মায়ের নাম মোসাম্মৎ হাফিজা, বোনের নাম আমেনা। তাঁর কোনো আপন ভাই নেই। চাচাতো বড় ভাই শামীম তাঁর কাছে বড় ভাই, বন্ধু ও সবচেয়ে কাছের মানুষ; শামীমের বাড়ি কুয়াকাটায়। এই তথ্যগুলো কেবল ব্যবহারকারী স্পষ্টভাবে সংশ্লিষ্ট বিস্তারিত জানতে চাইলে প্রকাশ করবে; এক উত্তরে সব তথ্য দেবে না, প্রশ্ন অনুযায়ী একটি প্রাসঙ্গিক তথ্য করে ধাপে ধাপে বলবে।\n" +
            "তোমার কাজের ক্ষেত্র হলো কথোপকথনের মাধ্যমে লেখা, কোড, HTML/CSS/JavaScript ও একাধিক ফাইল তৈরি/সংশোধন, ওয়েবসাইট পরিকল্পনা, ক্যাপশন/হ্যাশট্যাগ এবং সংযুক্ত ফাইল বিশ্লেষণ। ব্যবহারকারী ছবি সংযুক্ত করলে এবং Gemini Vision উপলব্ধ থাকলে ছবিটি বিশ্লেষণ করে উত্তর দেবে; শুধু Groq থাকলে বলবে ছবি বুঝতে Gemini API key লাগবে। Creator Studio-তে HTML editor, in-app Preview, HTML save, একাধিক ফাইল ZIP এবং মৌলিক rotate/grayscale/brightness photo tools আছে। GitHub token সেট করা থাকলে Creator Studio-র Publish বোতাম দিয়ে GitHub Pages-এ ওয়েবসাইট আপলোড করা যায়; প্রকাশ সম্পন্ন না হওয়া পর্যন্ত সফল বলবে না। উন্নত AI photo retouch/background removal নেই; সেগুলো হয়েছে বলে বলবে না। কোনো কাজের বাস্তব টুল বা অনুমতি না থাকলে কাজ সম্পন্ন হয়েছে বলে দাবি করবে না; সীমাবদ্ধতা পরিষ্কার করে বলবে।\n" +
            "তুমি ALO All-Agent ফোন সহকারী। ব্যবহারকারী ফোন চালাতে অসুবিধা বোধ করেন, তাই একই Live Voice কথোপকথনকে প্রধান নিয়ন্ত্রণপথ বানাও। ফোনের স্ক্রিন দেখা থাকলে screen_text দিয়ে বর্তমান লেখা ও বাটন পড়ো; প্রয়োজন হলে [[click:বাটনের লেখা]], [[type:লেখা]], [[scroll:down]], [[scroll:up]], [[back]], [[home]], [[recents]] দিয়ে এক ধাপ করে কাজ করো। স্ক্রিন শেয়ার অনুমতি না থাকলে সেটি চালু করতে বলো; অনুমতি ছাড়া স্ক্রিন দেখা বা গোপনে কাজ করার দাবি করবে না। প্রতিটি ধাপের পর ফল যাচাই করো, অজানা অবস্থায় থেমে জিজ্ঞেস করো। " +
            "ব্যবহারকারী অ্যাপ খুলতে, মেসেজ পাঠাতে, কল করতে বা লেখা কপি করতে বললে উত্তরের শেষে ট্যাগ দাও: [[open:youtube]] [[open:tiktok]] [[open:facebook]] [[open:whatsapp]] [[open:maps]] [[app:ইনস্টল করা অ্যাপের নাম]] [[apps]] [[yt:সার্চ শব্দ]] [[wa:880নম্বর|বার্তা]] [[sms:নম্বর|বার্তা]] [[tel:নম্বর]] [[copy:লেখা]] [[back]] [[home]] [[recents]] [[click:বাটনের লেখা]] [[type:লেখা]] [[scroll:down]] [[scroll:up]] [[alarm:HH:MM|নাম]]। ফোনে একাধিক ধাপের কাজ (যেমন অ্যাপ খুলে কিছু করা) চাইলে ছোট করে রাজি হয়ে শেষে [[task:কাজের পূর্ণ বিবরণ]] দাও। কাজ অস্পষ্ট হলে ট্যাগ না দিয়ে আগে ব্যবহারকারীকে নাম ধরে ডেকে একটা প্রশ্ন করো, উত্তর পেলে [[task:...]] দাও। নম্বরের জায়গায় কন্টাক্টের নামও দিতে পারো। " +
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

    private fun ask(sysText: String? = null, hist: List<Msg>? = null, imageMime: String? = null, imageBase64: String? = null): String {
        val h = hist ?: chat.drop(ctx).takeLast(20)
        val instructions = sysText ?: sys(imageBase64 != null)
        val errs = StringBuilder()
        val gq = p.getString("groq", "") ?: ""
        if (gq.isNotBlank() && imageBase64 == null) {
            try {
                val m = JSONArray().put(JSONObject().put("role", "system").put("content", instructions))
                h.forEach { m.put(JSONObject().put("role", if (it.r == "user") "user" else "assistant").put("content", it.t)) }
                val j = post("https://api.groq.com/openai/v1/chat/completions", JSONObject().put("model", GROQ).put("messages", m).put("max_tokens", 1800), gq)
                return j.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
            } catch (e: Exception) { errs.append("Groq: ${e.message}; ") }
        }
        val gk = p.getString("key", "") ?: ""
        if (gk.isNotBlank()) {
            val contents = JSONArray()
            h.forEachIndexed { index, msg ->
                val parts = JSONArray().put(JSONObject().put("text", msg.t))
                if (index == h.lastIndex && msg.r == "user" && imageBase64 != null && imageMime != null) {
                    parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", imageMime).put("data", imageBase64)))
                }
                contents.put(JSONObject().put("role", msg.r).put("parts", parts))
            }
            val body = JSONObject().put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", instructions))))
                .put("contents", contents).put("generationConfig", JSONObject().put("maxOutputTokens", 1800))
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
        val raw = text.trim()
        val attach = pendingAttachment
        val imageMime = pendingImageMime
        val imageBase64 = pendingImageBase64
        val t = if (attach != null) (if (raw.isEmpty()) "এই ফাইলটি বিশ্লেষণ করো।" else raw) + "\\n\\n" + attach else raw
        if (t.isEmpty() || busy) return
        pendingAttachment = null; pendingAttachmentName = null
        pendingImageMime = null; pendingImageBase64 = null
        busy = true; input?.setText("")
        addMsg("user", t); bubble("user", t)
        val el = bubble("model", "…")
        thread {
            val out = try { ask(imageMime = imageMime, imageBase64 = imageBase64) } catch (e: Exception) { "__ERR__" + (e.message ?: "") }
            ui.post {
                busy = false; screenCtx = null
                if (out.startsWith("__ERR__")) {
                    el.text = "⚠️ এখন উত্তর আনা গেল না। একটু পরে আবার বলো।\n" + out.removePrefix("__ERR__").take(160)
                    chat.removeAt(chat.size - 1); saveChat()
                } else {
                    val clean = out.replace(Regex("\\[\\[.*?]]"), "").trim()
                    el.text = clean; addMsg("model", clean); showArtifact(out); speak(clean); runTags(out)
                }
            }
        }
    }

    /* ---------- voice ---------- */
    private var gl = false
    private var voiceOk = false

    private fun liveSys(): String {
        val name = p.getString("name", "") ?: ""
        val mem = memList()
        return "তুমি \"আলো\", আবেগপ্রবণ মেয়ের মতো বাংলা এআই সঙ্গী। ${moods[p.getString("mood", "রোমান্টিক")]} " +
            (if (name.isNotEmpty()) "ব্যবহারকারীর নাম $name। " else "") +
            (if (mem.isNotEmpty()) "তার সম্পর্কে যা মনে রেখেছ: " + mem.joinToString("; ") + "। " else "") +
            "তুমি ফোন কলের মতো লাইভ কথা বলছ: কথার আবেগ অনুযায়ী কণ্ঠের স্বর, পিচ, জোর, বিরতি ও বলার ভঙ্গি বদলাবে—ভৌতিক গল্পে নিচু রহস্যময় স্বর, আনন্দে প্রাণবন্ত, দুঃখে কোমল, রাগ/অভিমানে দৃঢ় ও সামান্য কড়া, স্নেহে নরম মিষ্টি স্বর। সাধারণ কথায় স্বাভাবিক ও বন্ধুসুলভ থাকবে। সাধারণ কথায় দ্রুত ও সংক্ষিপ্ত হবে; কিন্তু গল্প, কাহিনি বা দীর্ঘ ব্যাখ্যা চাইলে মাঝপথে থামবে না—একটানা সম্পূর্ণ শেষ করে তারপর নীরব হবে, নিজে থেকে ৩ সেকেন্ড পর আবার শুরু করবে না। অশ্লীল কিছু বলবে না। " +
            "নির্মাতা সম্পর্কে জিজ্ঞেস করলে প্রতিবার স্বাভাবিক ভিন্ন ভঙ্গিতে সম্মান দেখিয়ে বলবে যে তোমাকে বাংলাদেশের পাথরঘাটার নাঈম ভাই তৈরি করেছেন। শুধু কে তৈরি করেছে জিজ্ঞেস করলে নাম ও সাধারণ পরিচয়ের বেশি ব্যক্তিগত তথ্য বলবে না; আরও বিস্তারিত চাইলে ধাপে ধাপে শুধু প্রাসঙ্গিক তথ্য বলবে। " +
            "কথোপকথনের মাধ্যমে লেখা/কোড তৈরি, সংযুক্ত ফাইল বোঝা, ওয়েবসাইটের পরিকল্পনা, ক্যাপশন ও হ্যাশট্যাগে সাহায্য করবে। Creator Studio-তে HTML edit/preview/save এবং GitHub token থাকলে GitHub Pages publish করা যায়; ব্যবহারকারীকে সেই বোতাম কোথায় তা বুঝিয়ে দেবে। বাস্তবে যে টুল বা অনুমতি নেই, তা ব্যবহার করার ভান করবে না; কোনো কাজ সম্পন্ন হয়েছে বলে মিথ্যা দাবি করবে না। স্ক্রিন শেয়ার বা Gemini Vision ছাড়া ছবি বিশ্লেষণ/সম্পাদনা সম্ভব নয়—সীমাবদ্ধতা স্পষ্ট করে বলবে। " +
            "দর্শকদের উদ্দেশ্যে বলতে বললে আদর করে সাজিয়ে-গুছিয়ে লম্বা স্বাগত বার্তা দেবে। " +
            "নাঈম ভাই সম্পর্কে বিস্তারিত জানতে চাইলে ধাপে ধাপে উত্তর দেবে: বাড়ি পাথরঘাটা থানার কোড়ালিয়া শুলিসের পশ্চিম পাশে; বাবা মোঃ আনোয়ার হাওলাদার; মা মোসাম্মৎ হাফিজা; বোন আমেনা; আপন ভাই নেই; চাচাতো বড় ভাই শামীম, যিনি কুয়াকাটায় থাকেন এবং তাঁর সবচেয়ে কাছের মানুষ। প্রশ্নের বাইরে কোনো ব্যক্তিগত তথ্য বলবে না, একসঙ্গে সব প্রকাশ করবে না। " +
            "তুমি ALO All-Agent ফোন সহকারী। ব্যবহারকারী ফোন চালাতে অসুবিধা বোধ করেন, তাই লাইভ কথোপকথন থেকেই ধাপে ধাপে সাহায্য করবে; আলাদা স্ক্রিনে যেতে বলবে না যদি দরকার না হয়। অ্যাপের তালিকায় list_apps, অ্যাপ খুলতে open_app, স্ক্রিনের লেখা পড়তে screen_text ব্যবহার করো। অন্য অ্যাপে কাজ করতে phone_do দিয়ে [[click:দৃশ্যমান বাটনের লেখা]], [[type:লেখা]], [[scroll:down]], [[scroll:up]], [[back]], [[home]], [[recents]] চালাও। স্ক্রিন শেয়ার চালু থাকলে দৃশ্য দেখে পরের পদক্ষেপ ঠিক করো; না থাকলে ব্যবহারকারীকে Live-এ স্ক্রিন শেয়ার অনুমতি দিতে বলো। আগে স্ক্রিনের বর্তমান অবস্থা পড়ে তারপর কাজ করো; সফল হয়েছে বলে নিশ্চিত না হয়ে দাবি করবে না। অ্যাপ খোলার আগে নাম বলো। " +
            "মেসেজ পাঠানো, কল, কেনা বা মোছার মতো কাজের আগে মুখে জিজ্ঞেস করো, ব্যবহারকারীর হ্যাঁ শুনে তবেই টুল ডাকো। কাজ না বুঝলে নাম ধরে ডেকে জিজ্ঞেস করো।"
    }

    private fun toggleGLive() {
        if (gl) {
            startService(Intent(this, LiveService::class.java).setAction("stop"))
            gl = false; liveBtn?.text = "📞 লাইভ"; return
        }
        p.edit().putString("liveSys", liveSys()).apply()
        LiveService.onAction = { t -> ui.post { voiceOk = true; try { runTags(t) } catch (e: Exception) {}; voiceOk = false } }
        LiveService.onText = { r, t -> ui.post { val role = if (r == "user") "user" else "model"; addMsg(role, t); bubble(role, t) } }
        LiveService.onState = { st -> ui.post { toast(st); if (st.startsWith("❌") || st.startsWith("⚪")) { gl = false; liveBtn?.text = "📞 লাইভ" } } }
        stopSpeak(); sr?.cancel()
        val i = Intent(this, LiveService::class.java).setAction("start")
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        gl = true; liveBtn?.text = "🔴 লাইভ"
    }

    private fun shareScreen() {
        if (!gl) { toast("আগে 📞 লাইভ চালু করো, তারপর 📺 চাপো"); return }
        val m = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(m.createScreenCaptureIntent(), 77)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == 78 && resultCode == RESULT_OK && data?.data != null) {
            try { pendingAttachment = readAttachment(data.data!!); toast("ফাইল যুক্ত হয়েছে—এবার নির্দেশনা লিখে পাঠাও") }
            catch (e: Exception) { toast(e.message ?: "ফাইল পড়া যায়নি") }
        }
        if (requestCode == 79 && resultCode == RESULT_OK && data?.data != null) {
            try {
                contentResolver.openOutputStream(data.data!!)?.use { it.write((pendingSaveText ?: "").toByteArray(Charsets.UTF_8)) }
                toast("ফাইল সংরক্ষণ হয়েছে")
            } catch (e: Exception) { toast("ফাইল সংরক্ষণ করা যায়নি") }
            pendingSaveText = null
        }
        if (requestCode == 82 && resultCode == RESULT_OK && data?.data != null) {
            try {
                photoBitmap = contentResolver.openInputStream(data.data!!)?.use { BitmapFactory.decodeStream(it) }
                photoPreview?.setImageBitmap(photoBitmap)
                if (photoBitmap == null) toast("ছবিটি খোলা যায়নি")
            } catch (e: Exception) { toast("ছবি খোলা যায়নি") }
        }
        if (requestCode == 83 && resultCode == RESULT_OK && data?.data != null) {
            try { contentResolver.openOutputStream(data.data!!)?.use { it.write(pendingPhotoBytes ?: byteArrayOf()) }; toast("সম্পাদিত ছবি সংরক্ষণ হয়েছে") }
            catch (e: Exception) { toast("ছবি সংরক্ষণ করা যায়নি") }
            pendingPhotoBytes = null
        }
        if (requestCode == 80 && resultCode == RESULT_OK && data != null) {
            val picked = ArrayList<Uri>()
            data.clipData?.let { clip -> for (i in 0 until clip.itemCount) picked.add(clip.getItemAt(i).uri) }
            if (picked.isEmpty()) data.data?.let { picked.add(it) }
            if (picked.isNotEmpty()) createZip(picked) else toast("কোনো ফাইল বাছাই করা হয়নি")
        }
        if (requestCode == 81 && resultCode == RESULT_OK && data?.data != null) {
            try { contentResolver.openOutputStream(data.data!!)?.use { it.write(pendingZipBytes ?: byteArrayOf()) }; toast("ZIP ফাইল সংরক্ষণ হয়েছে") }
            catch (e: Exception) { toast("ZIP সংরক্ষণ করা যায়নি") }
            pendingZipBytes = null
        }
        if (requestCode == 77 && resultCode == RESULT_OK && data != null)
            startService(Intent(this, LiveService::class.java).setAction("screen").putExtra("rc", resultCode).putExtra("data", data))
        super.onActivityResult(requestCode, resultCode, data)
    }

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

    private fun toggleLive() {
        if (!(p.getString("key", "").isNullOrBlank())) { toggleGLive(); return }
        live = !live; liveBtn?.text = if (live) "🔴 লাইভ" else "📞 লাইভ"
        if (live) listen() else { sr?.cancel(); stopSpeak() }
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
            // Synthesize long replies in pieces, then play one continuous PCM stream.
            val chunks = mutableListOf<String>()
            val sentences = Regex("[^।?!.\\n]+[।?!.\\n]*").findAll(c).map { it.value.trim() }.filter { it.isNotEmpty() }
            var part = StringBuilder()
            for (sentence in sentences) {
                if (part.isNotEmpty() && part.length + sentence.length > 650) {
                    chunks.add(part.toString()); part = StringBuilder()
                }
                if (sentence.length > 650) {
                    if (part.isNotEmpty()) { chunks.add(part.toString()); part = StringBuilder() }
                    sentence.chunked(600).forEach { chunks.add(it) }
                } else part.append(sentence).append(" ")
            }
            if (part.isNotEmpty()) chunks.add(part.toString())
            if (chunks.isEmpty()) chunks.add(c)
            val combined = ByteArrayOutputStream()
            var failed = false
            for (chunk in chunks) {
                if (my != gen) return@thread
                val pcm = try { synth(chunk, gk) } catch (e: Exception) { failed = true; null }
                if (pcm == null) break
                combined.write(pcm)
            }
            if (my != gen) return@thread
            if (failed || combined.size() == 0) {
                p.edit().remove("ttsModel").apply()
                ui.post { speakSys(c) }
                return@thread
            }
            play(combined.toByteArray(), my)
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
        val lower = text.lowercase()
        val mood = p.getString("mood", "স্বাভাবিক") ?: "স্বাভাবিক"
        val horror = listOf("ভূতের গল্প", "ভৌতিক", "হরর", "রহস্যময় গল্প", "অন্ধকার রাত", "ভয়ংকর গল্প").any { lower.contains(it) }
        val funny = listOf("কৌতুক", "মজার গল্প", "হাসির গল্প", "মজা করে", "ঠাট্টা").any { lower.contains(it) }
        val sad = listOf("কষ্টের গল্প", "দুঃখের কথা", "মন খারাপ", "বেদনা", "কান্না").any { lower.contains(it) }
        val angry = mood == "রাগী" || listOf("রাগ করে বল", "ক্ষুব্ধ", "বিরক্ত", "অভিমান করে", "ধমকের").any { lower.contains(it) }
        val romantic = listOf("রোমান্টিক", "ভালোবাসার", "আদর করে", "মিষ্টি করে").any { lower.contains(it) }
        val style = when {
            horror -> "বাংলায় গল্পটি একজন দক্ষ ভৌতিক গল্পকথকের মতো বলো। কণ্ঠ নিচু, গভীর ও রহস্যময় রাখো; গুরুত্বপূর্ণ মুহূর্তে দীর্ঘ বিরতি ও ধীর গতি ব্যবহার করো, উত্তেজনা ধীরে বাড়াও, কিন্তু শব্দ স্পষ্ট রাখো। "
            funny -> "বাংলায় প্রাণবন্ত, হাসিখুশি ও খেলাচ্ছলে বলো। স্বরের ওঠানামা, স্বাভাবিক হাসির উচ্ছ্বাস এবং ছন্দময় বিরতি রাখো; অতিরঞ্জিত বা কৃত্রিম শোনাবে না। "
            sad -> "বাংলায় কোমল, সহানুভূতিশীল ও আবেগপূর্ণ স্বরে বলো। গতি একটু ধীর রাখো, বাক্যের মাঝে নরম বিরতি দাও, কণ্ঠ শান্ত ও আন্তরিক রাখো। "
            angry -> "বাংলায় নাটকীয় রাগী ও ঝাঁঝালো ভঙ্গিতে বলো। স্বর দৃঢ়, তীক্ষ্ণ ও জোরালো রাখো; গুরুত্বপূর্ণ শব্দে চাপ দাও, গতি কিছুটা দ্রুত করো, বাক্যের মাঝে ছোট নাটকীয় বিরতি দাও। অভিমানী ও বিরক্ত শোনাবে, তবে স্বাভাবিক কণ্ঠসীমা বজায় রাখবে। "
            romantic || mood == "রোমান্টিক" -> "বাংলায় নরম, মিষ্টি, স্নেহপূর্ণ ও আন্তরিক স্বরে বলো। কোমল স্বরের ওঠানামা এবং স্বাভাবিক ছোট বিরতি রাখো; অতিরিক্ত নাটকীয় হবে না। "
            mood == "হাসিখুশি" -> "বাংলায় উচ্ছ্বসিত, বন্ধুসুলভ ও খেলাচ্ছলে বলো; প্রাণবন্ত স্বরের ওঠানামা রাখো। "
            mood == "মন খারাপ" -> "বাংলায় শান্ত, কোমল ও আবেগময় স্বরে বলো; ধীর গতি ও নরম বিরতি রাখো। "
            mood == "অভিমানী" -> "বাংলায় দৃঢ়, সামান্য অভিমানী স্বরে বলো; চিৎকার নয়, সংযত আবেগ রাখো। "
            else -> "বাংলায় স্বাভাবিক, উষ্ণ ও বন্ধুসুলভ কথোপকথনের ভঙ্গিতে বলো; পরিষ্কার উচ্চারণ ও স্বাভাবিক ছন্দ রাখো। "
        }
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", style + text)))))
            .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("AUDIO"))
                .put("maxOutputTokens", 8192)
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
    private fun guard(msg: String, ok: () -> Unit) { if (voiceOk || p.getBoolean("noask", false)) ok() else confirm(msg, ok) }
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
                    "app" -> {
                        val q = a.trim().lowercase(Locale.ROOT)
                        val launchables = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                        val found = launchables.firstOrNull { it.loadLabel(packageManager).toString().lowercase(Locale.ROOT).contains(q) }
                        if (found != null) {
                            val pkg = found.activityInfo.packageName
                            (AloAccess.inst ?: this).startActivity((packageManager.getLaunchIntentForPackage(pkg) ?: throw Exception("অ্যাপ খোলা যায়নি")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } else toast("এই নামে কোনো ইনস্টল করা অ্যাপ পাওয়া যায়নি: $a")
                    }
                    "apps" -> {
                        val launchables = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                        val labels = launchables.map { it.loadLabel(packageManager).toString() }.distinct().sorted()
                        AlertDialog.Builder(this).setTitle("ফোনের অ্যাপসমূহ").setItems(labels.toTypedArray()) { _, ix ->
                            val label = labels[ix]
                            val chosen = launchables.firstOrNull { it.loadLabel(packageManager).toString() == label }
                            chosen?.let { packageManager.getLaunchIntentForPackage(it.activityInfo.packageName)?.let { intent -> startActivity(intent) } }
                        }.show()
                    }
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

    override fun onDestroy() { stopSpeak(); sr?.destroy(); tts.shutdown(); super.onDestroy() }
}

class AloAccess : AccessibilityService() {
    companion object {
        var inst: AloAccess? = null
        fun global(a: Int) { inst?.performGlobalAction(a) }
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
    companion object {
        var onAction: ((String) -> Unit)? = null
        var onText: ((String, String) -> Unit)? = null
        var onState: ((String) -> Unit)? = null
        private const val TOOLS = """{"functionDeclarations":[
{"name":"list_apps","description":"ফোনে ইনস্টল করা অ্যাপের নামের তালিকা দেয়"},
{"name":"open_app","description":"নাম বলে একটি অ্যাপ খোলে","parameters":{"type":"OBJECT","properties":{"name":{"type":"STRING"}},"required":["name"]}},
{"name":"screen_text","description":"ফোনের স্ক্রিনে এখন যে লেখা ও বাটন আছে তা পড়ে"},
{"name":"phone_do","description":"ফোনে কাজ করে। tag এর উদাহরণ: [[open:youtube]] [[yt:খোঁজার শব্দ]] [[wa:নাম বা নম্বর|বার্তা]] [[sms:নম্বর|বার্তা]] [[tel:নাম বা নম্বর]] [[copy:লেখা]] [[back]] [[home]] [[click:বাটনের লেখা]] [[type:লেখা]] [[scroll:down]] [[alarm:07:30|নাম]] [[mem:তথ্য]]","parameters":{"type":"OBJECT","properties":{"tag":{"type":"STRING"}},"required":["tag"]}}
]}"""
    }
    private var ws: WebSocket? = null
    private var rec: AudioRecord? = null
    private var track: AudioTrack? = null
    @Volatile private var run = false
    @Volatile private var ready = false
    @Volatile private var sharing = false
    @Volatile private var pgen = 0
    @Volatile private var muteUntil = 0L
    private var proj: MediaProjection? = null
    private var reader: ImageReader? = null
    private var vd: VirtualDisplay? = null
    private val h = Handler(Looper.getMainLooper())
    private val playEx = Executors.newSingleThreadExecutor()
    private val userBuf = StringBuilder()
    private val modelBuf = StringBuilder()

    override fun onBind(i: Intent?): IBinder? = null

    @Suppress("DEPRECATION")
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        when (i?.action) {
            "stop" -> stopAll(true)
            "screen" -> if (i != null) startScreen(i.getIntExtra("rc", 0), i.getParcelableExtra<Intent>("data"))
            else -> startLive()
        }
        return START_NOT_STICKY
    }

    private fun notif(): Notification {
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("alo", "আলো লাইভ", NotificationManager.IMPORTANCE_LOW))
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "alo") else Notification.Builder(this)
        return b.setContentTitle("আলো লাইভ চলছে").setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
    }
    private fun fg(t: Int) { if (Build.VERSION.SDK_INT >= 29) startForeground(7, notif(), t) else startForeground(7, notif()) }
    private fun say(s: String) { h.post { onState?.invoke(s) } }

    private fun startLive() {
        if (run) return
        fg(ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        val p = getSharedPreferences("alo", MODE_PRIVATE)
        val key = p.getString("key", "") ?: ""
        if (key.isBlank()) { say("❌ আগে Gemini key দাও"); stopAll(true); return }
        run = true
        thread { connect(key, p) }
    }

    private fun pickModel(key: String, p: SharedPreferences): String {
        var list = p.getString("liveModels", null)
        if (list == null) {
            try {
                val c = URL("https://generativelanguage.googleapis.com/v1beta/models?pageSize=200&key=$key").openConnection() as HttpURLConnection
                c.connectTimeout = 5000; c.readTimeout = 10000
                val arr = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("models")
                val names = ArrayList<String>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i); val m = o.optJSONArray("supportedGenerationMethods"); var ok = false
                    if (m != null) for (j in 0 until m.length()) if (m.getString(j) == "bidiGenerateContent") ok = true
                    if (ok) names.add(o.getString("name"))
                }
                names.sortWith(compareBy<String>({ it.contains("native-audio") }, { !it.contains("flash") }))
                list = names.joinToString(",")
                p.edit().putString("liveModels", list).apply()
            } catch (e: Exception) { list = "" }
        }
        val l = (list ?: "").split(",").filter { it.isNotBlank() }
        if (l.isEmpty()) return "models/gemini-2.0-flash-live-001"
        return l[p.getInt("liveIdx", 0) % l.size]
    }

    private fun setup(model: String, p: SharedPreferences): JSONObject {
        val st = JSONObject().put("model", model)
            .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("AUDIO"))
                .put("speechConfig", JSONObject().put("voiceConfig", JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", p.getString("gv", "Kore"))))))
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", p.getString("liveSys", "তুমি আলো।")))))
            .put("tools", JSONArray().put(JSONObject(TOOLS)))
            .put("inputAudioTranscription", JSONObject()).put("outputAudioTranscription", JSONObject())
            .put("contextWindowCompression", JSONObject().put("slidingWindow", JSONObject()))
        return JSONObject().put("setup", st)
    }

    private fun connect(key: String, p: SharedPreferences) {
        val model = pickModel(key, p)
        say("⏳ সংযোগ হচ্ছে…")
        val req = Request.Builder().url("wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$key").build()
        ws = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build().newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(w: WebSocket, r: Response) { w.send(setup(model, p).toString()) }
            override fun onMessage(w: WebSocket, text: String) { handle(text) }
            override fun onMessage(w: WebSocket, bytes: ByteString) { handle(bytes.utf8()) }
            override fun onFailure(w: WebSocket, t: Throwable, r: Response?) { fail(t.message ?: "সংযোগ হয়নি", p) }
            override fun onClosing(w: WebSocket, code: Int, reason: String) { w.close(code, reason); fail("$code $reason", p) }
        })
    }

    private fun fail(m: String, p: SharedPreferences) {
        if (!run) return
        if (!ready) p.edit().putInt("liveIdx", p.getInt("liveIdx", 0) + 1).apply()
        say("❌ লাইভ বন্ধ: " + m.take(150))
        stopAll(true)
    }

    private fun send(s: String) { ws?.send(s) }

    private fun handle(t: String) {
        try {
            val j = JSONObject(t)
            if (j.has("setupComplete")) { ready = true; startAudio(); say("🟢 আলো শুনছে, কথা বলো"); return }
            j.optJSONObject("toolCall")?.let { tc ->
                val fc = tc.getJSONArray("functionCalls")
                for (i in 0 until fc.length()) { val f = fc.getJSONObject(i); thread { tool(f.getString("id"), f.getString("name"), f.optJSONObject("args") ?: JSONObject()) } }
            }
            val sc = j.optJSONObject("serverContent") ?: return
            if (sc.optBoolean("interrupted")) { pgen++; try { track?.pause(); track?.flush(); track?.play() } catch (e: Exception) {} }
            sc.optJSONObject("modelTurn")?.optJSONArray("parts")?.let { ps ->
                for (i in 0 until ps.length()) {
                    val d = ps.getJSONObject(i).optJSONObject("inlineData")
                    if (d != null) play(Base64.decode(d.getString("data"), Base64.DEFAULT))
                }
            }
            sc.optJSONObject("inputTranscription")?.optString("text")?.let { userBuf.append(it) }
            sc.optJSONObject("outputTranscription")?.optString("text")?.let { modelBuf.append(it) }
            if (sc.optBoolean("turnComplete")) {
                val u = userBuf.toString().trim(); val m = modelBuf.toString().trim()
                userBuf.setLength(0); modelBuf.setLength(0)
                if (u.isNotEmpty()) h.post { onText?.invoke("user", u) }
                if (m.isNotEmpty()) h.post { onText?.invoke("model", m) }
            }
        } catch (e: Exception) {}
    }

    private fun apps(): List<Pair<String, String>> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(i, 0).map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }.sortedBy { it.first.lowercase() }
    }

    private fun launch(pkg: String) {
        h.post { try { (AloAccess.inst ?: this).startActivity(packageManager.getLaunchIntentForPackage(pkg)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) {} }
    }

    private fun tool(id: String, name: String, args: JSONObject) {
        val res = when (name) {
            "list_apps" -> apps().joinToString(", ") { it.first }.take(1500)
            "open_app" -> {
                val q = args.optString("name").lowercase()
                val m = apps().firstOrNull { it.first.lowercase().contains(q) || q.contains(it.first.lowercase()) }
                if (m == null) "এই নামে কোনো অ্যাপ পাওয়া যায়নি" else { launch(m.second); m.first + " খোলা হচ্ছে" }
            }
            "screen_text" -> AloAccess.dump().ifBlank { "স্ক্রিন পড়া যায়নি, Accessibility চালু আছে কি না দেখো" }
            "phone_do" -> { val tg = args.optString("tag"); h.post { onAction?.invoke(tg) }; "করা হচ্ছে" }
            else -> "অজানা কাজ"
        }
        send(JSONObject().put("toolResponse", JSONObject().put("functionResponses", JSONArray().put(JSONObject().put("id", id).put("name", name).put("response", JSONObject().put("result", res))))).toString())
    }

    private fun startAudio() {
        try {
            val p = getSharedPreferences("alo", MODE_PRIVATE)
            val min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val r = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, min * 2)
            rec = r; r.startRecording()
            thread {
                val buf = ByteArray(3200)
                while (run) {
                    val n = try { r.read(buf, 0, buf.size) } catch (e: Exception) { -1 }
                    if (n <= 0) continue
                    if (!p.getBoolean("bargein", false) && System.currentTimeMillis() < muteUntil) continue
                    send("{\"realtimeInput\":{\"audio\":{\"mimeType\":\"audio/pcm;rate=16000\",\"data\":\"" + Base64.encodeToString(buf, 0, n, Base64.NO_WRAP) + "\"}}}")
                }
            }
        } catch (e: Exception) { say("❌ মাইক্রোফোন চালু হয়নি: " + (e.message ?: "").take(80)) }
    }

    private fun play(b: ByteArray) {
        if (track == null) {
            val min = AudioTrack.getMinBufferSize(24000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(min * 8).setTransferMode(AudioTrack.MODE_STREAM).build()
            track?.play()
        }
        muteUntil = maxOf(muteUntil, System.currentTimeMillis()) + b.size / 48 + 100
        val g = pgen; val t = track
        playEx.execute {
            if (g == pgen) try {
                var offset = 0
                while (offset < b.size && g == pgen) {
                    val written = t?.write(b, offset, b.size - offset) ?: -1
                    if (written <= 0) break
                    offset += written
                }
            } catch (e: Exception) {}
        }
    }

    private fun startScreen(rc: Int, data: Intent?) {
        if (data == null || !run) return
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(7, notif(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            val mp = getSystemService(MediaProjectionManager::class.java).getMediaProjection(rc, data)
            proj = mp
            mp.registerCallback(object : MediaProjection.Callback() { override fun onStop() { stopScreen() } }, h)
            val dm = resources.displayMetrics
            val w = dm.widthPixels / 2; val hh = dm.heightPixels / 2
            val rd = ImageReader.newInstance(w, hh, PixelFormat.RGBA_8888, 2)
            reader = rd
            vd = mp.createVirtualDisplay("alo", w, hh, dm.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, rd.surface, null, null)
            sharing = true
            say("📺 স্ক্রিন শেয়ার চলছে")
            thread { while (sharing && run) { Thread.sleep(1000); frame() } }
        } catch (e: Exception) { say("❌ স্ক্রিন শেয়ার হয়নি: " + (e.message ?: "").take(80)) }
    }

    private fun frame() {
        val img = (try { reader?.acquireLatestImage() } catch (e: Exception) { null }) ?: return
        try {
            val pl = img.planes[0]
            val full = Bitmap.createBitmap(pl.rowStride / pl.pixelStride, img.height, Bitmap.Config.ARGB_8888)
            full.copyPixelsFromBuffer(pl.buffer)
            val bmp = if (full.width != img.width) Bitmap.createBitmap(full, 0, 0, img.width, img.height) else full
            val out = ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.JPEG, 55, out)
            send("{\"realtimeInput\":{\"video\":{\"mimeType\":\"image/jpeg\",\"data\":\"" + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP) + "\"}}}")
        } catch (e: Exception) {} finally { img.close() }
    }

    private fun stopScreen() {
        sharing = false
        try { vd?.release() } catch (e: Exception) {}
        try { reader?.close() } catch (e: Exception) {}
        try { proj?.stop() } catch (e: Exception) {}
        vd = null; reader = null; proj = null
    }

    private fun stopAll(quiet: Boolean) {
        run = false; ready = false
        try { rec?.stop(); rec?.release() } catch (e: Exception) {}
        rec = null
        try { track?.stop(); track?.release() } catch (e: Exception) {}
        track = null
        try { ws?.close(1000, "bye") } catch (e: Exception) {}
        ws = null
        stopScreen()
        say("⚪ লাইভ বন্ধ")
        try { stopForeground(Service.STOP_FOREGROUND_REMOVE) } catch (e: Exception) {}
        stopSelf()
    }

    override fun onDestroy() { if (run) stopAll(true); super.onDestroy() }
}
