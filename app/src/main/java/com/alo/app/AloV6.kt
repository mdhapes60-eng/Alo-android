package com.alo.app

import android.Manifest
import java.io.File
import android.accessibilityservice.AccessibilityService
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
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.view.View
import android.util.Base64
import android.util.TypedValue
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
import java.util.concurrent.Executors
import java.io.ByteArrayOutputStream
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioRecord
import android.media.audiofx.AcousticEchoCanceler
import android.media.ImageReader
import android.media.MediaRecorder
import android.media.MediaMetadataRetriever
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import androidx.media3.common.MediaItem
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Composition
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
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
    private val moods = AloMoodEngine.prompts
    private lateinit var tts: TextToSpeech
    private lateinit var p: SharedPreferences
    private lateinit var v7: AloV7Core
    private lateinit var universalAgent: AloUniversalAgent
    private var pendingV7FileText = ""
    private var lastV7FileUri: Uri? = null
    private lateinit var content: FrameLayout
    private lateinit var navigation: View
    private var currentScreen = "home"
    private var currentWorkTitle = "নতুন কাজ"
    private var currentWorkStage = "অপেক্ষা করছে"
    private var currentWorkProgress = 0
    private var workIndeterminate = false
    private val workEvents = mutableListOf<String>()
    private var visibleAvatar: AloAvatar3DView? = null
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
    private var studioVideoUri: Uri? = null
    private var pendingVoiceVideoTrim = false
    private var pendingSubtitleSrt = ""
    private val studioMediaUris = mutableListOf<Uri>()
    private val studioTimelineUris = mutableListOf<Uri>()
    private val studioTimelineTrims = mutableMapOf<String, Pair<Long, Long>>()
    private var studioStatus: TextView? = null
    private var studioRenderProgress: ProgressBar? = null
    private var studioMediaList: TextView? = null
    private var activeVideoTransformer: Transformer? = null
    private var pendingVideoRenderUri: Uri? = null
    private var pendingVideoTrimStartMs = 0L
    private var pendingVideoTrimEndMs = 0L
    private var activeVideoRenderFile: File? = null
    private var activeVideoSaveDestination: Uri? = null
    private val videoExportCancelled = AtomicBoolean(false)
    private var pendingProjectZip: File? = null
    private var pendingProjectApk: File? = null
    private var workStageView: TextView? = null
    private var workProgressView: ProgressBar? = null
    private var workProgressLabel: TextView? = null
    private var workFeedView: LinearLayout? = null
    private var workCodeHost: LinearLayout? = null
    private var workPreviewHost: LinearLayout? = null
    private var workCodePathView: TextView? = null
    private var workCodeCurrentFile: File? = null
    private var workPreviewStatus: TextView? = null
    private var workCodeView: TextView? = null
    private var workPreviewWeb: android.webkit.WebView? = null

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
        try {
            val savedTimeline = JSONArray(p.getString("studio_timeline_order", "[]") ?: "[]")
            for (i in 0 until savedTimeline.length()) {
                val raw = savedTimeline.optString(i)
                try { val uri = Uri.parse(raw); contentResolver.openAssetFileDescriptor(uri, "r")?.close(); studioTimelineUris.add(uri) } catch (_: Exception) { }
            }
            val savedTrims = JSONObject(p.getString("studio_timeline_trims", "{}") ?: "{}")
            savedTrims.keys().forEach { key ->
                val value = savedTrims.optJSONArray(key)
                if (value != null && value.length() >= 2) studioTimelineTrims[key] = value.optLong(0) to value.optLong(1)
            }
        } catch (_: Exception) { }
        p.getStringSet("studio_media_uris", emptySet())?.forEach { raw ->
            try {
                val uri = Uri.parse(raw)
                contentResolver.openAssetFileDescriptor(uri, "r")?.close()
                studioMediaUris.add(uri)
            } catch (_: Exception) { }
        }
        p.getString("work_feed", "")?.lineSequence()?.filter { it.isNotBlank() }?.take(40)?.forEach { workEvents.add(it) }
        currentWorkTitle = p.getString("work_title", "নতুন কাজ") ?: "নতুন কাজ"
        currentWorkStage = p.getString("work_stage", "অপেক্ষা করছে") ?: "অপেক্ষা করছে"
        currentWorkProgress = p.getInt("work_progress", 0)
        v7 = AloV7Core(this)
        universalAgent = AloUniversalAgent(this)
        tts = TextToSpeech(this, this)
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS, "android.permission.POST_NOTIFICATIONS"), 1)
        loadChat()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(BG); setPadding(0, dp(28), 0, 0) }
        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        navigation = nav()
        navigation.visibility = View.GONE
        root.addView(navigation)
        setContentView(root)
        show("splash")
        ui.postDelayed({
            if (cloudAccount.currentUser() != null) {
                show("home")
                val user = cloudAccount.currentUser()
                val welcome = if (user?.isAdmin == true) "স্বাগতম, Admin! 💜 তোমার ALO Admin Experience প্রস্তুত।"
                    else "স্বাগতম! 💜 ALO তোমার জন্য প্রস্তুত।"
                addMsg("model", welcome)
                if (chat.isEmpty()) saveChat()
            } else show("auth")
        }, 2600)
        val routineTask = intent.getStringExtra("alo_routine_task")
        if (!routineTask.isNullOrBlank()) ui.postDelayed({ show("chat"); send("রুটিন অনুযায়ী কাজ করো: " + routineTask) }, 500)
    }

    override fun onResume() {
        super.onResume()
        if (::p.isInitialized && currentScreen == "work" && workPreviewWeb == null) {
            AloProjectEngine.latest(this)?.let { updateLiveProjectViews(it, it.files.lastOrNull(), it.files.size, it.files.size) }
        }
        if (::p.isInitialized && Build.VERSION.SDK_INT >= 26 && packageManager.canRequestPackageInstalls()) {
            val pending = p.getString("pending_install_apk", null)
            val pendingProject = p.getString("pending_project_install_apk", null)
            if (!pending.isNullOrBlank()) {
                p.edit().remove("pending_install_apk").apply()
                ui.postDelayed({ installDownloadedApk(File(pending)) }, 350)
            }
            if (!pendingProject.isNullOrBlank()) {
                p.edit().remove("pending_project_install_apk").apply()
                ui.postDelayed({ installDownloadedProjectApk(File(pendingProject)) }, 450)
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            visibleAvatar?.onPause()
            workPreviewWeb?.let { web -> try { web.onPause(); web.pauseTimers() } catch (_: Exception) {} }
        }
        if (level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE) {
            workPreviewWeb?.let { web ->
                try {
                    workPreviewHost?.removeView(web)
                    web.stopLoading()
                    web.loadUrl("about:blank")
                    web.removeAllViews()
                    web.destroy()
                } catch (_: Exception) {}
            }
            workPreviewWeb = null
            workPreviewStatus?.text = "ফোনের মেমোরি বাঁচাতে Preview সাময়িক বন্ধ করা হয়েছে; আবার Studio খুললে লোড হবে।"
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        visibleAvatar?.onPause()
        workPreviewWeb?.let { web -> try { web.onPause(); web.pauseTimers() } catch (_: Exception) {} }
    }

    private fun promptInstallApk(path: String) {
        val apk = File(path)
        if (!apk.exists() || apk.length() < 100_000L) {
            toast("ডাউনলোড করা APK পাওয়া যাচ্ছে না")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("ALO APK প্রস্তুত")
            .setMessage("APK ফোনে ডাউনলোড হয়েছে। এখন Android Installer খুলে ইনস্টল করতে পারো।")
            .setPositiveButton("ইনস্টল করো") { _, _ -> installDownloadedApk(apk) }
            .setNegativeButton("পরে", null)
            .show()
    }

    private fun installDownloadedApk(apk: File) {
        if (!apk.exists()) { toast("APK ফাইল পাওয়া যায়নি"); return }
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            p.edit().putString("pending_install_apk", apk.absolutePath).apply()
            toast("একবার আলোকে APK ইনস্টলের অনুমতি দাও")
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        try {
            val uri = Uri.parse("content://$packageName.fileprovider/apk")
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (e: Exception) {
            toast("APK Installer খোলা যায়নি: " + (e.message ?: "").take(100))
        }
    }

    private fun promptInstallProjectApk(path: String) {
        val apk = File(path)
        if (!apk.exists() || apk.length() < 100_000L) {
            toast("Project APK পাওয়া যাচ্ছে না")
            return
        }
        AlertDialog.Builder(this).setTitle("তোমার তৈরি APK প্রস্তুত")
            .setMessage("APK Build ও ডাউনলোড সফল হয়েছে। এখন চাইলে ফোনে সেভ, Share অথবা Install করতে পারো।")
            .setItems(arrayOf("⬇ APK ডাউনলোড / ফোনে সেভ", "📲 এখনই ইনস্টল", "↗ APK Share")) { _, which ->
                when (which) {
                    0 -> exportProjectApk(apk)
                    1 -> installDownloadedProjectApk(apk)
                    2 -> shareProjectApk(apk)
                }
            }.setNegativeButton("পরে", null).show()
    }

    private fun exportProjectApk(apk: File) {
        if (!apk.exists()) { toast("APK ফাইল পাওয়া যায়নি"); return }
        pendingProjectApk = apk
        val safeName = (AloProjectEngine.latest(this)?.title ?: "ALO-Project")
            .replace(Regex("[^A-Za-z0-9_-]"), "-").take(48).ifBlank { "ALO-Project" }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/vnd.android.package-archive")
            .addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_TITLE, "$safeName.apk")
        startActivityForResult(intent, 743)
    }

    private fun shareProjectApk(apk: File) {
        if (!apk.exists()) { toast("APK ফাইল পাওয়া যায়নি"); return }
        try {
            val uri = Uri.parse("content://$packageName.fileprovider/project-apk")
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = android.content.ClipData.newUri(contentResolver, apk.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(share, "তৈরি APK Share করো"))
        } catch (e: Exception) { toast("APK Share করা যায়নি: " + (e.message ?: "").take(100)) }
    }

    private fun installDownloadedProjectApk(apk: File) {
        if (!apk.exists()) { toast("Project APK ফাইল পাওয়া যায়নি"); return }
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            p.edit().putString("pending_project_install_apk", apk.absolutePath).apply()
            toast("একবার আলোকে APK ইনস্টলের অনুমতি দাও")
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        try {
            val uri = Uri.parse("content://$packageName.fileprovider/project-apk")
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            toast("Project APK Installer খোলা যায়নি: " + (e.message ?: "").take(100))
        }
    }

    private fun repairProjectQuality(project: AloProjectEngine.Project, report: AloQualityInspector.Report,
                                     callback: (Boolean, String) -> Unit) {
        thread(name = "alo-quality-auto-repair") {
            try {
                val prompt = """
তুমি ALO Quality Inspector-এর Auto Repair Agent।
Project: ${project.title}
Kind: ${project.kind}
নিচের নির্দিষ্ট quality failures ঠিক করো; বিদ্যমান feature বা design বাদ দেবে না।
Issues:
${report.issues.joinToString("\n")}
Source files:
${project.files.take(24).joinToString("\n\n") { file ->
    "===== " + file.relativeTo(project.root).invariantSeparatorsPath + " =====\n" +
        AloProjectEngine.readFile(project, file)
}}
শুধু JSON ফেরত দাও: {"files":[{"path":"relative/path","content":"সম্পূর্ণ সংশোধিত file"}]}
১–২৪টি সম্পূর্ণ file; কোনো TODO, placeholder, lorem ipsum নয়; file path ../ ছাড়া; existing source features preserve করবে।
""".trimIndent()
                val fixed = ask(prompt, emptyList(), 8000)
                val repaired = AloProjectEngine.update(this, project, fixed) { partial, changed, index, total ->
                    ui.post { if (currentScreen == "work") updateLiveProjectViews(partial, changed, index, total) }
                }
                ui.post { callback(true, "AI repair-এ ${repaired.files.size}টি source file আপডেট হয়েছে। আবার Quality Test চলছে।") }
            } catch (e: Exception) {
                ui.post { callback(false, "AI Auto Repair ব্যর্থ: " + (e.message ?: "unknown").take(220)) }
            }
        }
    }

    private fun buildProjectApk(repairAttempt: Int = 0) {
        var project = AloProjectEngine.latest(this)
        if (project == null) { toast("আগে একটি Android project তৈরি করো"); return }
        if (project.kind != "android" && project.kind != "game") { toast("Web project-এর জন্য Free Website Publish ব্যবহার করো"); return }
        if (project.kind == "game" &&
            (!File(project.root, "settings.gradle.kts").exists() || !File(project.root, "app/build.gradle.kts").exists())) {
            try {
                project = AloProjectEngine.ensureAndroidWrapper(project)
                recordWork("Game Android Wrapper", "HTML5 game-কে WebView Android app-এ প্যাক করা হয়েছে; এখন APK Build করা যাবে।", 35)
            } catch (e: Exception) {
                toast("Game APK প্রস্তুত হয়নি: " + (e.message ?: "").take(160))
                return
            }
        }
        val quality = AloQualityInspector.inspect(project)
        recordWork("AI Quality Inspector", quality.summary(), if (quality.passed) 78 else 42)
        if (!quality.passed) {
            if (repairAttempt >= 1) {
                toast("Quality Test এখনো পাস করেনি। Issues: " + quality.issues.take(2).joinToString("; ").take(150))
                return
            }
            repairProjectQuality(project, quality) { ok, detail ->
                recordWork("Quality Auto Repair", detail, if (ok) 70 else 45)
                if (ok) buildProjectApk(repairAttempt + 1) else toast(detail.take(150))
            }
            return
        }
        recordWork("Project APK Build", "GitHub Token দিয়ে আলাদা branch-এ source পাঠিয়ে Android Gradle Build শুরু হচ্ছে।", 80)
        AloProjectBuild.start(this, project, { stage -> ui.post { recordWork("Project Build", stage, 84) } }) { result ->
            ui.post {
                if (result.startsWith("PROJECT_APK_PATH=")) {
                    val apkPath = result.substringAfter("PROJECT_APK_PATH=").substringBefore("\n")
                    recordWork("Project APK প্রস্তুত", if (result.contains("PUBLIC_DOWNLOAD=true")) "APK ফোনের Downloads/ALO ফোল্ডারে সংরক্ষিত এবং Installer-এর জন্য যাচাই হয়েছে।" else "APK অ্যাপের নিরাপদ Download cache-এ সংরক্ষিত ও যাচাই হয়েছে; Android Installer-এর অনুমতি প্রয়োজন হতে পারে।", 96)
                    promptInstallProjectApk(apkPath)
                } else if (result.startsWith("BUILD_FAILED_LOGS=") && repairAttempt < 1) {
                    val logs = result.substringAfter("BUILD_FAILED_LOGS=").take(12000)
                    recordWork("AI স্বয়ংক্রিয় মেরামত", "Gradle error বিশ্লেষণ করে source সংশোধন ও একবার পুনরায় Build করা হবে।", 86)
                    thread(name = "alo-project-auto-repair") {
                        try {
                            val prompt = """
তুমি Android Gradle build repair agent। নিচের failed build logs দেখে সর্বনিম্ন প্রয়োজনীয় source fix করো। Existing feature নষ্ট করবে না।
Project kind: ${project.kind}
Project files:
${project.files.joinToString("\n\n") { file -> "===== " + file.relativeTo(project.root).invariantSeparatorsPath + " =====\n" + AloProjectEngine.readFile(project, file) }}
Build logs:
$logs
শুধু JSON ফেরত দাও: {"files":[{"path":"existing/or/new/relative/path","content":"সম্পূর্ণ corrected file content"}]}
১–২৪টি ফাইল; কোনো TODO/placeholder নয়; path relative, ../ নয়; সম্পূর্ণ compile-ready source।
""".trimIndent()
                            val fixed = ask(prompt, emptyList(), 8000)
                            val repaired = AloProjectEngine.update(this, project, fixed)
                            ui.post { recordWork("কোড মেরামত সম্পন্ন", "${repaired.files.size}টি source file সংশোধিত। দ্বিতীয় Build শুরু হচ্ছে।", 90); buildProjectApk(1) }
                        } catch (e: Exception) {
                            ui.post { recordWork("স্বয়ংক্রিয় মেরামত ব্যর্থ", (e.message ?: "AI repair failed").take(260), 84); toast("AI repair করা যায়নি") }
                        }
                    }
                } else {
                    recordWork("Project Build সমস্যা", result.take(1200), 82)
                    toast(result.take(180))
                }
            }
        }
    }

    override fun onInit(s: Int) {
        tts.language = Locale("bn", "BD")
        val v = p.getString("voice", null)
        tts.voices?.firstOrNull { it.name == v }?.let { tts.voice = it }
        tts.setPitch(p.getFloat("pitch", 1.25f)); tts.setSpeechRate(p.getFloat("rate", 1.0f))
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) { LiveService.externalMuteUntil = System.currentTimeMillis() + 30000L }
            override fun onError(id: String?) { LiveService.externalMuteUntil = System.currentTimeMillis() }
            override fun onDone(id: String?) {
                if (id == "last") {
                    LiveService.externalMuteUntil = System.currentTimeMillis()
                    ui.post {
                        setAvatarTalking(false)
                        if (live && !busy) listen()
                    }
                }
            }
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
        if (t !in setOf("splash", "auth") && cloudAccount.currentUser() == null) {
            currentScreen = "auth"
            if (::navigation.isInitialized) navigation.visibility = View.GONE
            return show("auth")
        }
        if (t == "admin" && !cloudAccount.isAdmin()) {
            toast("Admin Dashboard শুধু verified Admin account-এর জন্য")
            return show("settings")
        }
        currentScreen = t
        if (::navigation.isInitialized) navigation.visibility =
            if (t in setOf("splash", "auth") || cloudAccount.currentUser() == null || t == "work") View.GONE else View.VISIBLE
        // Release GPU/WebView resources before replacing a screen to avoid accumulating
        // continuous OpenGL renderers and WebView processes on low-memory phones.
        visibleAvatar?.onPause()
        workPreviewWeb?.let { web ->
            try { web.stopLoading(); web.loadUrl("about:blank"); web.onPause(); web.removeAllViews(); web.destroy() } catch (_: Exception) {}
        }
        visibleAvatar = null
        workPreviewWeb = null
        content.removeAllViews(); chatBox = null; input = null
        workStageView = null; workProgressView = null; workProgressLabel = null; workFeedView = null
        workCodeHost = null; workPreviewHost = null; workCodePathView = null; workCodeCurrentFile = null; workPreviewStatus = null; workCodeView = null
        content.addView(when (t) {
            "splash" -> splashView()
            "auth" -> authView()
            "chat" -> chatView()
            "history" -> historyView()
            "settings" -> settingsView()
            "admin" -> adminDashboardView()
            "studio" -> studioView()
            "v7" -> v7View()
            "work" -> workStudioView()
            else -> homeView()
        })
    }

    private fun openWorkStudio(title: String, stage: String, detail: String) {
        val alreadyInStudio = currentScreen == "work"
        currentWorkTitle = title.take(100)
        if (!alreadyInStudio) {
            currentWorkProgress = 0
            workIndeterminate = true
            workEvents.clear()
            show("work")
        }
        recordWork(stage, detail, if (alreadyInStudio) null else 0, if (alreadyInStudio) null else true)
        val project = AloProjectEngine.latest(this)
        if (project != null && currentScreen == "work") {
            updateLiveProjectViews(project, project.files.lastOrNull(), project.files.size, project.files.size)
        }
    }

    private fun recordWork(stage: String, detail: String, progress: Int? = null, indeterminate: Boolean? = null) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            ui.post { recordWork(stage, detail, progress, indeterminate) }
            return
        }
        currentWorkStage = stage.take(100)
        if (progress != null) currentWorkProgress = progress.coerceIn(0, 100)
        if (indeterminate != null) workIndeterminate = indeterminate
        val stamp = SimpleDateFormat("HH:mm:ss", Locale("bn", "BD")).format(Date())
        val cleanDetail = detail.replace("\n", " ").take(220)
        workEvents.add(0, "$stamp  •  $currentWorkStage — $cleanDetail")
        while (workEvents.size > 40) workEvents.removeAt(workEvents.lastIndex)
        p.edit().putString("work_title", currentWorkTitle).putString("work_stage", currentWorkStage)
            .putInt("work_progress", currentWorkProgress).putString("work_feed", workEvents.joinToString("\n")).apply()
        if (currentScreen == "work") {
            workStageView?.text = currentWorkStage
            workProgressView?.isIndeterminate = workIndeterminate
            workProgressView?.progress = currentWorkProgress
            workProgressLabel?.text = if (workIndeterminate) "কাজ চলছে • প্রকৃত অগ্রগতি নির্ধারিত হলে দেখানো হবে" else "সম্পন্ন ধাপের ভিত্তিতে অবস্থা"
            workFeedView?.let { feed ->
                val item = tv("◈  $stamp  •  $currentWorkStage — $cleanDetail", 12f, MUT).apply {
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                    background = bg(CARD, 12)
                }
                feed.addView(item, 0)
                while (feed.childCount > 24) feed.removeViewAt(feed.childCount - 1)
            }
        }
    }

    private fun workStudioView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(12))
            setBackgroundColor(BG)
        }
        val studioTop = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        studioTop.addView(tv("ALO AUTONOMOUS STUDIO • LIVE", 12f, 0xFFBDA8FF.toInt(), true),
            LinearLayout.LayoutParams(0, -2, 1f))
        studioTop.addView(btn("📁 Projects", CARD) { projectLibraryDialog() }, rlp())
        studioTop.addView(btn("🎤 Voice") { show("chat"); listen() }, rlp())
        studioTop.addView(btn("✕", CARD) { show("chat") }, rlp())
        root.addView(studioTop)
        root.addView(tv(currentWorkTitle, 21f, TX, true), lp(4))
        val avatar = AloAvatar3DView(this, p.getString("avatar_gender", "female") ?: "female")
        avatar.setMood(p.getString("mood", "রোমান্টিক") ?: "রোমান্টিক")
        visibleAvatar = avatar
        root.addView(avatar, LinearLayout.LayoutParams(-1, dp(190)))
        val state = card().apply {
            addView(tv("● ALO কী করছে", 12f, 0xFFB69AFF.toInt(), true))
            val stageView = tv(currentWorkStage, 16f, TX, true)
            workStageView = stageView
            addView(stageView, lp(4))
            val progressView = ProgressBar(this@MainActivity, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100; progress = currentWorkProgress; isIndeterminate = workIndeterminate
            }
            workProgressView = progressView
            addView(progressView, lp(6))
            val progressLabel = tv(if (workIndeterminate) "বাস্তব কাজের ইভেন্টের অপেক্ষায়" else "সম্পন্ন ধাপের ভিত্তিতে অবস্থা", 11f, MUT)
            workProgressLabel = progressLabel
            addView(progressLabel, lp(3))
        }
        root.addView(state, lp(7))

        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val project = AloProjectEngine.latest(this)
        if (project != null) {
            body.addView(card().apply {
                addView(tv("SOURCE PROJECT • ${project.title}", 13f, 0xFFBDA8FF.toInt(), true))
                addView(tv("${project.files.size}টি ফাইল • ফোনে সংরক্ষিত", 12f, MUT), lp(3))
                val actions = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                actions.addView(btn("📄 ফাইল") { showProjectFiles() }, LinearLayout.LayoutParams(0, -2, 1f))
                actions.addView(btn("ZIP") { exportProjectZip() }, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6) })
                actions.addView(btn("🕘 Versions") { projectVersionDialog() }, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6) })
                if (project.kind == "android" || project.kind == "game") {
                    addView(btn("⚙ APK Build") { buildProjectApk() }, lp(6))
                    val savedApk = File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir, "PROJECT-latest.apk")
                    if (savedApk.exists() && savedApk.length() > 100_000L) {
                        addView(btn("⬇ APK Download / Install", 0xFF256D50.toInt()) { promptInstallProjectApk(savedApk.absolutePath) }, lp(6))
                    }
                } else if (project.kind == "website") {
                    addView(btn("🌐 Free Website Publish", 0xFF256D50.toInt()) { publishWebsite() }, lp(6))
                    val published = p.getString("website_url_${project.id}", "") ?: ""
                    if (published.isNotBlank()) addView(btn("🔗 Live Website খুলুন") { openPublishedWebsite(published) }, lp(6))
                }
                addView(actions, lp(6))
            }, lp(7))
        }

        body.addView(card().apply {
            addView(tv("LIVE CODE • যে ফাইল তৈরি হচ্ছে", 13f, 0xFFBDA8FF.toInt(), true))
            addView(btn("✏ Current File Edit") { editCurrentProjectFile() }, lp(5))
            val path = tv("ফাইল আসার অপেক্ষায়…", 11f, MUT)
            workCodePathView = path
            addView(path, lp(3))
            val code = tv("AI-এর live response ও পরে তৈরি হওয়া প্রকৃত source file এখানে দেখাবে।", 11f, 0xFFE4DDF2.toInt()).apply {
                typeface = Typeface.MONOSPACE
                setPadding(dp(10), dp(10), dp(10), dp(10))
                background = bg(0xFF100B19.toInt(), 10)
                setTextIsSelectable(true)
            }
            workCodeView = code
            addView(ScrollView(this@MainActivity).apply { addView(code) }, lp(5))
        }, lp(7))

        body.addView(card().apply {
            addView(tv("তৈরি হওয়া অ্যাপ / গেম / ওয়েবসাইট • LIVE PREVIEW", 13f, 0xFFBDA8FF.toInt(), true))
            val status = tv("প্রজেক্টের Preview প্রস্তুত হচ্ছে…", 11f, MUT)
            workPreviewStatus = status
            addView(status, lp(3))
            addView(btn("↻ Preview আবার চালাও", CARD) {
                val latest = AloProjectEngine.latest(this@MainActivity)
                if (latest == null) status.text = "কোনো project পাওয়া যায়নি"
                else updateLiveProjectViews(latest, latest.files.lastOrNull(), latest.files.size, latest.files.size)
            }, lp(4))
            val host = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            workPreviewHost = host
            addView(host, lp(5))
            project?.let { updateLiveProjectViews(it, it.files.lastOrNull(), it.files.size, it.files.size) }
        }, lp(7))

        body.addView(card().apply {
            addView(tv("LIVE ACTIVITY FEED", 13f, 0xFFBDA8FF.toInt(), true))
            val feed = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            workFeedView = feed
            if (workEvents.isEmpty()) feed.addView(tv("বাস্তব কাজের ইভেন্ট আসার অপেক্ষায়…", 12f, MUT))
            workEvents.take(24).forEach { entry ->
                feed.addView(tv("◈  $entry", 11f, MUT).apply {
                    setPadding(dp(9), dp(7), dp(9), dp(7)); background = bg(CARD, 10)
                }, lp(4))
            }
            addView(ScrollView(this@MainActivity).apply { addView(feed) }, lp(4))
        }, lp(7))

        val scroll = ScrollView(this).apply { isFillViewport = false; addView(body) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(tv("উপরের অংশে ALO-এর কাজ, নিচে বাস্তব Project Preview ও Source দেখা যাবে।", 10f, MUT), lp(5))
        return root
    }

    private fun projectVersionDialog() {
        val project = AloProjectEngine.latest(this) ?: run { toast("Project পাওয়া যায়নি"); return }
        val versions = AloProjectEngine.versionHistory(project)
        if (versions.isEmpty()) { toast("এই Project-এর Version History নেই"); return }
        val labels = versions.mapIndexed { index, version ->
            val time = version.id.toLongOrNull()?.let {
                SimpleDateFormat("dd MMM yyyy • HH:mm:ss", Locale("bn", "BD")).format(Date(it))
            } ?: version.id
            (if (index == 0) "Latest backup • " else "") + time
        }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Version History • ${project.title}")
            .setItems(labels) { _, index ->
                val selected = versions.getOrNull(index) ?: return@setItems
                AlertDialog.Builder(this).setTitle("এই Version Restore করবে?")
                    .setMessage("বর্তমান source-এর backup রেখে নির্বাচিত version ফিরিয়ে আনা হবে।")
                    .setPositiveButton("Restore") { _, _ ->
                        try {
                            val restored = AloProjectEngine.restoreVersion(project, selected)
                            updateLiveProjectViews(restored, restored.files.lastOrNull(), restored.files.size, restored.files.size)
                            recordWork("Version Rollback", "Version ${selected.id} restore হয়েছে।", 100)
                            toast("Project version restore হয়েছে")
                        } catch (e: Exception) { toast("Version restore হয়নি: " + (e.message ?: "").take(150)) }
                    }.setNegativeButton("বাতিল", null).show()
            }.setNegativeButton("বন্ধ", null).show()
    }

    private fun projectLibraryDialog() {
        val projects = AloProjectEngine.listProjects(this)
        if (projects.isEmpty()) {
            toast("এখনো কোনো Project তৈরি হয়নি")
            return
        }
        val labels = projects.map { project ->
            val kind = when (project.kind) { "android" -> "Android App"; "game" -> "Game"; "website" -> "Website"; else -> "Software" }
            "$kind • ${project.title} • ${project.files.size} files"
        }.toTypedArray()
        AlertDialog.Builder(this).setTitle("ALO Project Library")
            .setItems(labels) { _, index ->
                val selected = projects.getOrNull(index) ?: return@setItems
                p.edit().putString("active_project_id", selected.id).apply()
                openWorkStudio(selected.title, "Project workspace খোলা হয়েছে", "${selected.files.size}টি source file পাওয়া গেছে।")
                updateLiveProjectViews(selected, selected.files.lastOrNull(), selected.files.size, selected.files.size)
            }.setNegativeButton("বন্ধ", null).show()
    }

    private fun editCurrentProjectFile() {
        val project = AloProjectEngine.latest(this) ?: run { toast("Project পাওয়া যায়নি"); return }
        val file = workCodeCurrentFile ?: project.files.lastOrNull() ?: run { toast("Edit করার file নেই"); return }
        try {
            if (!file.canonicalPath.startsWith(project.root.canonicalPath + File.separator)) {
                throw SecurityException("Project-এর বাইরের file edit করা যাবে না")
            }
            val editor = EditText(this).apply {
                setText(AloProjectEngine.readFile(project, file))
                setTextColor(TX)
                setHintTextColor(MUT)
                textSize = 12f
                typeface = Typeface.MONOSPACE
                minLines = 14
                gravity = Gravity.TOP
                inputType = android.text.InputType.TYPE_CLASS_TEXT or
                    android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = bg(0xFF100B19.toInt(), 10)
            }
            val scroll = ScrollView(this).apply { addView(editor) }
            AlertDialog.Builder(this).setTitle("Edit • " + file.name).setView(scroll)
                .setPositiveButton("Save Source") { _, _ ->
                    try {
                        val updated = editor.text.toString()
                        if (updated.isBlank() || updated.toByteArray(Charsets.UTF_8).size > 1_500_000) {
                            throw IllegalArgumentException("File খালি বা ১.৫ MB-এর বেশি হতে পারবে না")
                        }
                        AloProjectEngine.saveVersionSnapshot(project)
                        file.writeText(updated, Charsets.UTF_8)
                        val latest = AloProjectEngine.latest(this) ?: project
                        recordWork("Source file saved", file.relativeTo(project.root).invariantSeparatorsPath + " আপডেট হয়েছে।", 80)
                        updateLiveProjectViews(latest, file, latest.files.indexOf(file).coerceAtLeast(1), latest.files.size)
                        toast("Source file সেভ হয়েছে; Preview আপডেট করা হয়েছে")
                    } catch (e: Exception) { toast("File সেভ হয়নি: " + (e.message ?: "").take(160)) }
                }.setNegativeButton("বাতিল", null).show()
        } catch (e: Exception) { toast("Editor খোলা যায়নি: " + (e.message ?: "").take(120)) }
    }

    private fun updateLiveProjectViews(project: AloProjectEngine.Project, changedFile: File?, index: Int, total: Int) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            ui.post { updateLiveProjectViews(project, changedFile, index, total) }
            return
        }
        val file = changedFile ?: project.files.lastOrNull()
        if (file != null) {
            val relative = file.relativeTo(project.root).invariantSeparatorsPath
            workCodeCurrentFile = file
            workCodePathView?.text = "$relative • ফাইল $index/$total"
            workCodeView?.text = try { AloProjectEngine.readFile(project, file) } catch (e: Exception) { "ফাইল পড়া যায়নি: ${e.message}" }
        }
        val html = AloProjectEngine.previewHtml(project)
        workPreviewHost?.removeAllViews()
        if (!html.isNullOrBlank()) {
            workPreviewStatus?.text = when (project.kind) { "android" -> "ইন্টারঅ্যাক্টিভ Visual Mirror • একই project-এর preview/index.html; এটি native Android runtime নয়"; "game" -> "Playable Game Preview • প্রকৃত HTML5 Canvas game source"; else -> "ওয়েব Preview • প্রকৃত project source থেকে রেন্ডার" }
            val web = android.webkit.WebView(this).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                setBackgroundColor(BG)
                webChromeClient = object : android.webkit.WebChromeClient() {
                    override fun onConsoleMessage(message: android.webkit.ConsoleMessage): Boolean {
                        if (message.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR) {
                            workPreviewStatus?.text = "Preview JavaScript error: " + message.message().take(140)
                        }
                        return true
                    }
                }
                webViewClient = object : android.webkit.WebViewClient() {
                    override fun onPageFinished(view: android.webkit.WebView, url: String) {
                        super.onPageFinished(view, url)
                        view.evaluateJavascript("(function(){var b=document.body;return JSON.stringify({text:b?(b.innerText||'').trim().length:0,children:b?b.children.length:0,html:b?b.innerHTML.length:0})})()") { value ->
                            if (currentScreen == "work") {
                                if (value.contains("\\\"text\\\":0") && value.contains("\\\"children\\\":0")) {
                                    workPreviewStatus?.text = "Preview load হয়েছে, কিন্তু page content ফাঁকা। Source/JavaScript পরীক্ষা করে Reload করো।"
                                } else {
                                    workPreviewStatus?.text = "Preview চালু • source থেকে page render হয়েছে"
                                }
                            }
                        }
                    }
                    override fun onReceivedError(
                        view: android.webkit.WebView,
                        request: android.webkit.WebResourceRequest,
                        error: android.webkit.WebResourceError
                    ) {
                        super.onReceivedError(view, request, error)
                        if (request.isForMainFrame) workPreviewStatus?.text = "Preview load error: " + error.description.toString().take(120)
                    }
                }
                loadDataWithBaseURL("https://alo.local/", html, "text/html", "UTF-8", null)
            }
            workPreviewWeb = web
            workPreviewHost?.addView(web, LinearLayout.LayoutParams(-1, dp(300)))
        } else {
            workPreviewStatus?.text = if (project.kind == "android") "Android source তৈরি হচ্ছে • native runtime preview Build/Install-এর পরে যাচাই হবে" else "HTML Preview ফাইল এখনো তৈরি হয়নি"
            val info = tv(
                if (project.kind == "android") "এই Android project-এর আসল UI দেখতে APK Build করে Android runtime-এ চালাতে হবে। এখানে source ও Build অবস্থা লাইভ দেখানো হচ্ছে; স্থির mockup-কে আসল preview বলা হবে না।"
                else "Preview দেখাতে project-এ index.html, preview/index.html অথবা www/index.html তৈরি করতে হবে।",
                12f, MUT
            )
            info.setPadding(dp(10), dp(12), dp(10), dp(12))
            workPreviewHost?.addView(info)
        }
    }

    private fun setAvatarTalking(value: Boolean) {
        visibleAvatar?.setTalking(value)
    }

    private fun page(vararg v: View): ScrollView {
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), dp(16)) }
        v.forEach { l.addView(it, lp()) }
        return ScrollView(this).apply { addView(l) }
    }

    /* ---------- screens ---------- */
    private fun splashView(): View {
        val root = FrameLayout(this).apply {
            setBackground(bg(0xFF100824.toInt(), 0))
        }
        val glow = tv("✦", 46f, 0xFFBCA7FF.toInt(), true).apply { gravity = Gravity.CENTER }
        val logo = tv("ALO", 58f, 0xFFFFD76A.toInt(), true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.12f
            scaleX = 0.72f
            scaleY = 0.72f
            translationX = dp(150).toFloat()
            setShadowLayer(dp(22).toFloat(), 0f, 0f, 0xFF8B5CF6.toInt())
        }
        val tagline = tv("YOUR ULTIMATE AI ASSISTANT", 11f, 0xFFD8C9FF.toInt(), true).apply {
            gravity = Gravity.CENTER
            alpha = 0f
        }
        val stack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(glow, LinearLayout.LayoutParams(-1, dp(70)))
            addView(logo, LinearLayout.LayoutParams(-1, dp(100)))
            addView(tagline, LinearLayout.LayoutParams(-1, dp(36)))
        }
        root.addView(stack, FrameLayout.LayoutParams(-1, -1))
        logo.animate().translationX(0f).scaleX(1.08f).scaleY(1.08f).setDuration(1250).withEndAction {
            logo.animate().scaleX(1f).scaleY(1f).setDuration(450).start()
            tagline.animate().alpha(1f).setDuration(500).start()
        }.start()
        glow.animate().rotation(360f).setDuration(2400).start()
        return root
    }

    private fun authView(): View {
        val email = EditText(this).apply {
            hint = "Gmail address"
            setSingleLine()
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setTextColor(TX); setHintTextColor(MUT); background = bg(CARD, 18); setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val password = EditText(this).apply {
            hint = "Password"
            setSingleLine()
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(TX); setHintTextColor(MUT); background = bg(CARD, 18); setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val title = tv("ALO", 30f, TX, true)
        val subtitle = tv("Gmail ও Password দিয়ে প্রবেশ করো", 14f, MUT)
        val login = btn("লগইন", AC) { performAccountAuth(email.text.toString(), password.text.toString(), false) }
        val signup = btn("নতুন User Account তৈরি", CARD) { performAccountAuth(email.text.toString(), password.text.toString(), true) }
        return page(title, subtitle, email, password, login, signup,
            tv("Owner account আগে থেকেই তৈরি আছে। অন্য ব্যবহারকারীরা নিজেদের User account তৈরি করতে পারবে।", 12f, MUT))
    }

    private fun homeView(): View {
        val name = p.getString("name", "") ?: ""
        val user = cloudAccount.currentUser()
        val hello = tv(if (user?.isAdmin == true) "স্বাগতম, Admin! 👑" else "স্বাগতম, ${if (name.isEmpty()) "বন্ধু" else name}! 🌸", 26f, TX, true)
        val sub = tv(if (user?.isAdmin == true) "তোমার Admin Control Center প্রস্তুত।" else "আমি আলো, তোমার কণ্ঠসঙ্গী। বলো, কী করব?", 14f, MUT)
        val avatar = AloAvatar3DView(this, p.getString("avatar_gender", "female") ?: "female")
        avatar.setMood(p.getString("mood", "রোমান্টিক") ?: "রোমান্টিক")
        visibleAvatar = avatar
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
        return page(hello, sub, avatar, talk, btn("🛠️ আলো Creator Studio — অ্যাপ, ওয়েবসাইট, ভিডিও ও সোশ্যাল পোস্ট", CARD) { show("studio") },
            btn("🤖 ALO V7 — AI Agent Control Center", CARD) { show("v7") }, tv("দ্রুত কাজ", 15f, MUT, true),
            HorizontalScrollView(this).apply { addView(qaRow) }, tv("আলোর মুড", 15f, MUT, true),
            HorizontalScrollView(this).apply { addView(moodRow) }, mem)
    }

    private fun chatView(): View {
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val avatar = AloAvatar3DView(this, p.getString("avatar_gender", "female") ?: "female")
        avatar.setMood(p.getString("mood", "রোমান্টিক") ?: "রোমান্টিক")
        visibleAvatar = avatar
        val avatarStage = FrameLayout(this).apply {
            setBackgroundColor(BG)
            addView(avatar, FrameLayout.LayoutParams(dp(300), dp(285), Gravity.CENTER))
        }
        l.addView(avatarStage, LinearLayout.LayoutParams(-1, dp(285)))
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), 0, dp(12), dp(4)) }
        top.addView(tv("🌸 আলো • ${p.getString("mood", "রোমান্টিক")}", 16f, TX, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(btn("⏹", CARD) { agentOn = false; stopSpeak(); stopService(Intent(this, AloTaskService::class.java)); if (gl) toggleGLive() }, rlp())
        liveBtn = btn(if (live) "🔴 লাইভ" else "📞 লাইভ", CARD) { toggleLive() }
        top.addView(liveBtn, rlp())
        top.addView(btn("📺", CARD) { shareScreen() }, rlp())
        top.addView(btn("➕", CARD) { ctx = chat.size; show("chat") })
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

    private fun confirmClearChat() {
        AlertDialog.Builder(this).setTitle("সব কথোপকথন মুছবে?")
            .setMessage("এতে এই ফোনে সংরক্ষিত কথোপকথন মুছে যাবে। নিশ্চিত না হলে Cancel করো।")
            .setPositiveButton("হ্যাঁ, মুছে ফেলো") { _, _ ->
                chat.clear()
                ctx = 0
                saveChat()
                show("history")
                toast("Conversation history clear হয়েছে")
            }.setNegativeButton("Cancel", null).show()
    }

    private fun historyView(): View {
        val fmt = SimpleDateFormat("d MMM, hh:mm a", Locale("bn"))
        val views = mutableListOf<View>(tv("🕘 হিস্ট্রি", 24f, TX, true),
            btn("🗑 সব মুছুন", CARD) { confirmClearChat() })
        val users = chat.filter { it.r == "user" }.reversed()
        if (users.isEmpty()) views.add(tv("এখনো কোনো কথা হয়নি।", 14f, MUT))
        users.forEach { views.add(card().apply { addView(tv(it.t, 15f)); addView(tv(fmt.format(Date(it.at)), 12f, MUT)) }) }
        return page(*views.toTypedArray())
    }

    private fun settingsView(): View {
        fun row(t: String, s: String, f: () -> Unit): View = card().apply { addView(tv(t, 16f, TX, true)); addView(tv(s, 12f, MUT)); setOnClickListener { f() } }
        val gk = AloSecrets.get(this, "key")
        val qk = AloSecrets.get(this, "groq")
        val views = mutableListOf<View>(tv("⚙️ সেটিংস", 24f, TX, true),
            row("ALO Account",
                cloudAccount.currentUser()?.let { "${it.email} • " + if (it.isAdmin) "Owner / Admin" else "Normal User" }
                    ?: "Login / নতুন User account তৈরি করো") { accountDialog() },
            row("Owner Account", if (cloudAccount.isAdmin()) "✅ Owner / Admin হিসেবে লগইন করা" else "Owner login অথবা account পরিবর্তন") { accountDialog() },
            row("তোমার নাম", p.getString("name", "") ?: "দাও") { textDialog("তোমার নাম", "name", false) },
            row("Groq Key (ফ্রি ও খুব দ্রুত)", if (qk.isEmpty()) "console.groq.com থেকে নাও" else "✅ দেওয়া আছে") { textDialog("Groq API Key", "groq", true) },
            row("Gemini Key (ফ্রি)", if (gk.isEmpty()) "aistudio.google.com থেকে নাও" else "✅ দেওয়া আছে") { textDialog("Gemini API Key", "key", true) },
            row("Magic Hour Text-to-Video API (ফ্রি ক্রেডিট)", if (AloSecrets.get(this, "magichour_video").isBlank()) "ফ্রি অ্যাকাউন্টের API Key যোগ করো; ক্রেডিট সীমিত" else "🔐 API Key নিরাপদে সংরক্ষিত") { textDialog("Magic Hour Text-to-Video API Key", "magichour_video", true) },
            row("OpenAI Key", if ((AloSecrets.get(this, "openai")).isEmpty()) "ঐচ্ছিক API key" else "✅ দেওয়া আছে") { textDialog("OpenAI API Key", "openai", true) },
            row("Claude Key", if ((AloSecrets.get(this, "claude")).isEmpty()) "ঐচ্ছিক API key" else "✅ দেওয়া আছে") { textDialog("Anthropic Claude API Key", "claude", true) },
            row("Grok Key", if ((AloSecrets.get(this, "xai")).isEmpty()) "ঐচ্ছিক API key" else "✅ দেওয়া আছে") { textDialog("xAI Grok API Key", "xai", true) },
            row("OpenRouter Key", if ((AloSecrets.get(this, "openrouter")).isEmpty()) "ঐচ্ছিক API key" else "✅ দেওয়া আছে") { textDialog("OpenRouter API Key", "openrouter", true) },
            row("GitHub Token — APK Build", if (AloSecrets.get(this, "github_token").isBlank()) "Token নিরাপদে যোগ করো; GitHub Actions Build সংযোগের জন্য" else "🔐 এনক্রিপ্টেড Token সংরক্ষিত — পরিবর্তন করতে ট্যাপ করো") { textDialog("GitHub Personal Access Token", "github_token", true) },
            row("ফোন কন্ট্রোল (Accessibility)", if (AloAccess.inst != null) "✅ চালু আছে" else "❌ বন্ধ। চালু করতে ট্যাপ করো") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            row("অন্য অ্যাপের উপরে দেখানো", "অ্যাপ খুলতে ও কাজ করতে লাগে") { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName))) },
            row("মাঝপথে থামানো (Barge-in)", if (p.getBoolean("bargein", false)) "✅ চালু (ইয়ারফোন লাগবে)" else "বন্ধ (প্রতিধ্বনি কম)") { p.edit().putBoolean("bargein", !p.getBoolean("bargein", false)).apply(); show("settings") },
            row("অ্যাপের অনুমতি", "মাইক, কন্টাক্ট, SMS, কল। Accessibility না খুললে এখানে ⋮ থেকে Allow restricted settings দাও") { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + packageName))) },
            row("সাধারণ কাজের অনুমতি", if (p.getBoolean("noask", false)) "সাধারণ বাটন-ক্লিকে বারবার জিজ্ঞেস করবে না; কল/মেসেজ/মোছায় সবসময় অনুমতি লাগবে" else "সাধারণ কাজেও জিজ্ঞেস করবে; কল/মেসেজ/মোছায় সবসময় অনুমতি লাগবে") { p.edit().putBoolean("noask", !p.getBoolean("noask", false)).apply(); show("settings") },
            row("চরিত্র নির্বাচন", if ((p.getString("avatar_gender", "female") ?: "female") == "male") "Male 3D-style avatar" else "Female 3D-style avatar") {
                AlertDialog.Builder(this).setTitle("আলোর চরিত্র")
                    .setItems(arrayOf("Female চরিত্র", "Male চরিত্র")) { _, which ->
                        p.edit().putString("avatar_gender", if (which == 0) "female" else "male").apply()
                        show("settings")
                    }.show()
            },
            row("স্বাভাবিক ভয়েস (Gemini)", "এখন: " + (p.getString("gv", "Kore") ?: "Kore") + ". মেয়েলি গলা বেছে নাও") { gvDialog() },
            row("ফোনের রোবট ভয়েস", if (p.getBoolean("sysvoice", false)) "✅ ব্যবহার হচ্ছে" else "বন্ধ। চালু করতে ট্যাপ, বাছাই করতে ধরে রাখো") { p.edit().putBoolean("sysvoice", !p.getBoolean("sysvoice", false)).apply(); show("settings") },
            row("পিচ ও গতি", "পিচ বাড়ালে গলা সরু ও মেয়েলি হয়") { tuneDialog() },
            row("আলোর মুড", p.getString("mood", "রোমান্টিক") ?: "") { moodDialog() },
            row("স্মৃতি", "${(memList() + v7.memories()).distinct().size}টি তথ্য। দেখো বা মুছো") { memDialog() },
            row("সব চ্যাট মুছুন", "এই ফোনের স্থানীয় কথোপকথন") { confirmClearChat() },
            row("আলো সম্পর্কে", if (cloudAccount.isAdmin() || cloudAccount.isOwnerRecognized()) "বাংলাদেশের পাথরঘাটা থানার নাঈম ভাই কর্তৃক নির্মিত" else "নির্মাতার পরিচয় জানতে মালিকের পরিচয় যাচাই করো") {})
        if (cloudAccount.isAdmin()) views.add(row("👑 Admin Dashboard", "শুধু Owner account-এর জন্য") { show("admin") })
        return page(*views.toTypedArray())
    }


    private fun isAiVideoCreationRequest(request: String): Boolean {
        return Regex("(ভিডিও বানাও|ভিডিও তৈরি|ভিডিও জেনারেট|নতুন ভিডিও|text.?to.?video|generate.*video|create.*video|make.*video|video.*generate)", RegexOption.IGNORE_CASE).containsMatchIn(request)
    }

    private fun startCreatorVideoFromVoice(request: String) {
        val seconds = when {
            Regex("(১০|10)\\s*(সেকেন্ড|second)", RegexOption.IGNORE_CASE).containsMatchIn(request) -> 10
            Regex("(২৫|25)\\s*(সেকেন্ড|second)", RegexOption.IGNORE_CASE).containsMatchIn(request) -> 25
            else -> 15
        }
        show("studio")
        ui.post {
            val status = studioStatus ?: tv("🎬 ভয়েস নির্দেশনা থেকে AI ভিডিও তৈরি প্রস্তুত…", 12f, MUT).also { studioStatus = it }
            startMagicHourVideo(request, seconds, status, tv("Live Voice AI Video", 12f, TX))
            if (currentScreen == "studio") recordWork("Live Voice ভিডিও", seconds.toString() + " সেকেন্ডের Text-to-Video তৈরি শুরু: " + request.take(180))
        }
    }

    private fun openCreatorVideoFromVoice(request: String) {
        show("studio")
        pendingVoiceVideoTrim = true
        ui.post {
            studioStatus?.text = "🎬 ভয়েস নির্দেশনা: " + request.take(140) + " — ভিডিও নির্বাচন করলেই Trim ধাপ খুলবে।"
            val existing = studioVideoUri
            if (existing != null) {
                pendingVoiceVideoTrim = false
                showVideoTrimDialog(existing)
            } else {
                try {
                    startActivityForResult(
                        Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*")
                            .addCategory(Intent.CATEGORY_OPENABLE)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),
                        730
                    )
                } catch (e: Exception) {
                    pendingVoiceVideoTrim = false
                    studioStatus?.text = "ভিডিও পিকার খোলা যায়নি: " + (e.message ?: "ত্রুটি").take(120)
                }
            }
        }
    }

    private fun readVideoDurationMs(uri: Uri): Long? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(this, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?.takeIf { it > 0L }
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    private fun showVideoTrimDialog(uri: Uri) {
        val durationMs = readVideoDurationMs(uri)
        val suggestedEnd = if (durationMs != null) minOf(30_000L, durationMs) / 1000.0 else 30.0
        val startInput = EditText(this).apply {
            hint = "শুরু (সেকেন্ড), যেমন 0 বা 1.5"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText("0")
        }
        val endInput = EditText(this).apply {
            hint = "শেষ (সেকেন্ড), যেমন 30"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(String.format(Locale.US, "%.3f", suggestedEnd).trimEnd('0').trimEnd('.'))
        }
        val durationLabel = if (durationMs != null) {
            "ভিডিওর দৈর্ঘ্য: " + String.format(Locale.US, "%.2f সেকেন্ড", durationMs / 1000.0)
        } else {
            "ভিডিওর দৈর্ঘ্য পড়া যায়নি; Render-এর সময় Android যাচাই করবে।"
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
            addView(tv(durationLabel, 12f, MUT))
            addView(tv("শুরু হওয়ার সময় (সেকেন্ড)", 12f, MUT), lp(8))
            addView(startInput, lp(4))
            addView(tv("শেষ হওয়ার সময় (সেকেন্ড)", 12f, MUT), lp(8))
            addView(endInput, lp(4))
            addView(tv("নির্বাচিত অংশ MP4 হিসেবে Render হবে। দশমিক সময়ও দেওয়া যাবে।", 11f, MUT), lp(8))
        }
        AlertDialog.Builder(this).setTitle("✂️ Video Trim")
            .setView(panel)
            .setNegativeButton("বাতিল", null)
            .setPositiveButton("পরের ধাপ", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val range = AloVideoTrimRange.parse(
                            startInput.text.toString(),
                            endInput.text.toString(),
                            durationMs
                        )
                        if (range == null) {
                            val message = if (durationMs != null)
                                "সময় ঠিক করো: শুরু ০ বা তার বেশি, শেষ শুরুর পরে এবং ভিডিওর দৈর্ঘ্যের মধ্যে হতে হবে।"
                            else "সময় ঠিক করো: শেষের সময় শুরুর চেয়ে বেশি হতে হবে।"
                            toast(message)
                            return@setOnClickListener
                        }
                        pendingVideoTrimStartMs = range.first
                        pendingVideoTrimEndMs = range.second
                        pendingVideoRenderUri = uri
                        val save = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "video/mp4"
                            putExtra(Intent.EXTRA_TITLE, "ALO-Edited-" + System.currentTimeMillis() + ".mp4")
                        }
                        try {
                            startActivityForResult(save, 733)
                            dialog.dismiss()
                        } catch (e: Exception) {
                            toast("ভিডিও সেভ করার জায়গা খোলা যায়নি: " + (e.message ?: "").take(100))
                        }
                    }
                }
                dialog.show()
            }
    }

    private fun timelineSummary(): String {
        if (studioTimelineUris.isEmpty()) return "এখনো Timeline-এ ভিডিও ক্লিপ যোগ করা হয়নি।"
        val trimmed = studioTimelineUris.count { studioTimelineTrims.containsKey(it.toString()) }
        return "Timeline: ${studioTimelineUris.size}/20টি ক্লিপ • ${trimmed}টি trimmed • ক্রম ও Trim অনুসারে MP4 Export"
    }

    private fun showTimelineManager(label: TextView) {
        if (studioTimelineUris.isEmpty()) { toast("আগে ভিডিও ক্লিপ যোগ করো"); return }
        val names = studioTimelineUris.mapIndexed { i, uri ->
            val name = try {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                } ?: "ভিডিও ${i + 1}"
            } catch (_: Exception) { "ভিডিও ${i + 1}" }
            "${i + 1}. $name"
        }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Timeline ক্লিপ নির্বাচন করো")
            .setItems(names) { _, index ->
                val actions = arrayOf("✂️ এই ক্লিপ Trim করো", "⬆️ এক ধাপ আগে", "⬇️ এক ধাপ পরে", "🗑️ Timeline থেকে বাদ")
                AlertDialog.Builder(this).setTitle(names[index]).setItems(actions) { _, action ->
                    when (action) {
                        0 -> { showTimelineClipTrim(index, label); return@setItems }
                        1 -> if (index > 0) java.util.Collections.swap(studioTimelineUris, index, index - 1)
                        2 -> if (index < studioTimelineUris.lastIndex) java.util.Collections.swap(studioTimelineUris, index, index + 1)
                        3 -> { studioTimelineTrims.remove(studioTimelineUris[index].toString()); studioTimelineUris.removeAt(index) }
                    }
                    persistTimeline()
                    label.text = timelineSummary()
                    if (studioTimelineUris.isNotEmpty()) showTimelineManager(label)
                }.show()
            }.setNegativeButton("বন্ধ", null).show()
    }

    private fun persistTimeline() {
        val order = JSONArray()
        studioTimelineUris.forEach { order.put(it.toString()) }
        val trims = JSONObject()
        studioTimelineTrims.forEach { (uri, range) -> trims.put(uri, JSONArray().put(range.first).put(range.second)) }
        p.edit().putString("studio_timeline_order", order.toString())
            .putString("studio_timeline_trims", trims.toString())
            .remove("studio_timeline_uris").apply()
    }

    private fun showTimelineClipTrim(index: Int, label: TextView) {
        if (index !in studioTimelineUris.indices) return
        val uri = studioTimelineUris[index]
        val duration = try {
            val retriever = MediaMetadataRetriever()
            try { retriever.setDataSource(this, uri); retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L }
            finally { retriever.release() }
        } catch (_: Exception) { 0L }
        if (duration <= 0L) { toast("এই ক্লিপের duration পড়া যায়নি; trim করা গেল না"); return }
        val previous = studioTimelineTrims[uri.toString()]
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(4)) }
        val startInput = EditText(this).apply { hint = "শুরুর সময় (সেকেন্ড)"; setText(((previous?.first ?: 0L) / 1000.0).toString()); inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL }
        val endInput = EditText(this).apply { hint = "শেষের সময় (সেকেন্ড)"; setText(((previous?.second ?: duration) / 1000.0).toString()); inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL }
        panel.addView(tv("ভিডিও দৈর্ঘ্য: ${"%.2f".format(duration / 1000.0)} সেকেন্ড", 12f, MUT))
        panel.addView(tv("শুরু", 12f, TX)); panel.addView(startInput)
        panel.addView(tv("শেষ", 12f, TX)); panel.addView(endInput)
        AlertDialog.Builder(this).setTitle("Timeline Clip Trim").setView(panel)
            .setNegativeButton("বাতিল", null).setNeutralButton("Trim Reset", null)
            .setPositiveButton("Trim সংরক্ষণ") { _, _ ->
                val start = startInput.text.toString().toDoubleOrNull()
                val end = endInput.text.toString().toDoubleOrNull()
                if (start == null || end == null || start < 0 || end <= start || end * 1000 > duration + 50) {
                    toast("সময় ভুল। ০ থেকে ${"%.2f".format(duration / 1000.0)} সেকেন্ডের মধ্যে দাও")
                } else {
                    studioTimelineTrims[uri.toString()] = (start * 1000).toLong() to (end * 1000).toLong()
                    persistTimeline(); label.text = timelineSummary(); toast("Clip trim সংরক্ষণ হয়েছে")
                }
            }.show().also { dialog ->
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setOnClickListener {
                    studioTimelineTrims.remove(uri.toString()); persistTimeline(); label.text = timelineSummary(); dialog.dismiss()
                }
            }
    }

    private fun showSubtitleExportDialog() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(4))
        }
        val captions = EditText(this).apply {
            hint = "প্রতি লাইনে একটি করে Subtitle লিখো"
            minLines = 4
            maxLines = 8
            gravity = Gravity.TOP
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        }
        val start = EditText(this).apply {
            hint = "প্রথম Subtitle শুরুর সময় (সেকেন্ড)"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText("0")
        }
        val duration = EditText(this).apply {
            hint = "প্রতি লাইনের সময় (সেকেন্ড)"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText("3")
        }
        panel.addView(tv("প্রতি লাইনে একটি caption লিখো। প্রতিটি লাইন ধারাবাহিক Subtitle cue হবে।", 13f, MUT))
        panel.addView(captions, lp(8))
        panel.addView(tv("প্রথম Subtitle শুরুর সময়", 12f, MUT), lp(4))
        panel.addView(start, lp(4))
        panel.addView(tv("প্রতি লাইনের প্রদর্শনের সময়", 12f, MUT), lp(4))
        panel.addView(duration, lp(4))
        AlertDialog.Builder(this)
            .setTitle("📝 Subtitle / SRT তৈরি")
            .setView(panel)
            .setNegativeButton("বাতিল", null)
            .setPositiveButton("SRT সেভ", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val startMs = ((start.text.toString().toDoubleOrNull() ?: -1.0) * 1000.0).toLong()
                        val durationMs = ((duration.text.toString().toDoubleOrNull() ?: -1.0) * 1000.0).toLong()
                        val srt = AloSubtitleSrt.build(captions.text.toString(), startMs, durationMs)
                        if (srt == null) {
                            toast("Caption লিখো; সময় ০ বা তার বেশি এবং প্রতি লাইনের সময় ০.৫–১২০ সেকেন্ড দাও।")
                            return@setOnClickListener
                        }
                        pendingSubtitleSrt = srt
                        val save = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "application/x-subrip"
                            putExtra(Intent.EXTRA_TITLE, "ALO-Subtitles-" + System.currentTimeMillis() + ".srt")
                        }
                        try { startActivityForResult(save, 747); dialog.dismiss() }
                        catch (e: Exception) { toast("SRT সেভের জায়গা খোলা যায়নি: " + (e.message ?: "").take(100)) }
                    }
                }
                dialog.show()
            }
    }

    @OptIn(UnstableApi::class)
    private fun renderVideoMontage(clips: List<Uri>, destination: Uri) {
        if (clips.size < 2) { toast("কমপক্ষে ২টি ভিডিও প্রয়োজন"); deletePartialVideoDocument(destination); return }
        if (activeVideoTransformer != null || activeVideoSaveDestination != null) {
            studioStatus?.text = "আগের ভিডিও Export এখনো চলছে।"; deletePartialVideoDocument(destination); return
        }
        videoExportCancelled.set(false)
        val output = File(cacheDir, "alo-montage-" + System.currentTimeMillis() + ".mp4")
        activeVideoRenderFile = output
        val edited = clips.map { uri ->
            val trim = studioTimelineTrims[uri.toString()]
            val source = if (trim != null && trim.second > trim.first) {
                MediaItem.Builder().setUri(uri).setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(trim.first).setEndPositionMs(trim.second).build()
                ).build()
            } else MediaItem.fromUri(uri)
            EditedMediaItem.Builder(source).build()
        }
        val sequence = EditedMediaItemSequence(edited)
        val composition = Composition.Builder(sequence).build()
        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                activeVideoTransformer = null
                if (videoExportCancelled.get()) { output.delete(); activeVideoRenderFile = null; deletePartialVideoDocument(destination); return }
                val total = output.length()
                if (!output.exists() || total <= 0L) {
                    output.delete(); activeVideoRenderFile = null; deletePartialVideoDocument(destination)
                    ui.post { studioRenderProgress?.visibility = View.GONE; studioStatus?.text = "Montage Render হয়েছে কিন্তু MP4 ফাইল পাওয়া যায়নি।" }
                    return
                }
                thread(name = "alo-montage-save") {
                    var copied = 0L
                    try {
                        contentResolver.openOutputStream(destination, "w")?.use { sink ->
                            output.inputStream().use { input ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    if (videoExportCancelled.get()) throw InterruptedException("cancelled")
                                    val count = input.read(buffer); if (count < 0) break
                                    sink.write(buffer, 0, count); copied += count
                                    val percent = AloVideoExportProgress.percent(copied, total)
                                    ui.post { studioRenderProgress?.apply { visibility = View.VISIBLE; isIndeterminate = false; progress = percent }; studioStatus?.text = "Montage MP4 সেভ হচ্ছে… $percent%" }
                                }
                                sink.flush()
                            }
                        } ?: throw IllegalStateException("ফাইলে লেখা যাচ্ছে না")
                        if (!AloVideoExportProgress.isComplete(videoExportCancelled.get(), copied, total)) throw IllegalStateException("অসম্পূর্ণ MP4")
                        output.delete(); activeVideoRenderFile = null
                        ui.post { studioRenderProgress?.visibility = View.GONE; studioStatus?.text = "✅ ${clips.size}টি ক্লিপ জুড়ে Montage MP4 Export সফল হয়েছে।"; toast("ALO Montage সেভ হয়েছে") }
                    } catch (e: Exception) {
                        output.delete(); activeVideoRenderFile = null; deletePartialVideoDocument(destination)
                        ui.post { studioRenderProgress?.visibility = View.GONE; studioStatus?.text = "Montage Export সম্পূর্ণ হয়নি: " + (e.message ?: "ত্রুটি").take(140) }
                    }
                }
            }
            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                activeVideoTransformer = null; output.delete(); activeVideoRenderFile = null; deletePartialVideoDocument(destination)
                ui.post { studioRenderProgress?.visibility = View.GONE; studioStatus?.text = "Montage Render ব্যর্থ: " + (exportException.message ?: "Media3 error").take(180) }
            }
        }
        try {
            val transformer = Transformer.Builder(this).addListener(listener).build()
            activeVideoTransformer = transformer
            studioRenderProgress?.apply { visibility = View.VISIBLE; isIndeterminate = true; progress = 0 }
            studioStatus?.text = "⏳ ${clips.size}টি ভিডিও ক্লিপ Timeline অনুযায়ী জোড়া লাগানো হচ্ছে…"
            transformer.start(composition, output.absolutePath)
            val holder = ProgressHolder()
            val poll = object : Runnable {
                override fun run() {
                    if (activeVideoTransformer !== transformer || videoExportCancelled.get()) return
                    val state = transformer.getProgress(holder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        val value = holder.progress.coerceIn(0, 100)
                        studioRenderProgress?.apply { visibility = View.VISIBLE; isIndeterminate = false; progress = value }
                        studioStatus?.text = "⏳ Montage Render হচ্ছে… $value%"
                    }
                    if (state != Transformer.PROGRESS_STATE_NOT_STARTED) ui.postDelayed(this, 500L)
                }
            }
            ui.postDelayed(poll, 500L)
        } catch (e: Exception) {
            activeVideoTransformer = null; output.delete(); activeVideoRenderFile = null; deletePartialVideoDocument(destination)
            studioRenderProgress?.visibility = View.GONE
            studioStatus?.text = "Montage শুরু করা যায়নি: " + (e.message ?: "ত্রুটি").take(160)
        }
    }

    private fun deletePartialVideoDocument(uri: Uri?): Boolean {
        if (uri == null) return true
        return try { DocumentsContract.deleteDocument(contentResolver, uri) }
        catch (_: Exception) { false }
    }

    private fun renderTrimmedVideo(source: Uri, destination: Uri) {
        if (activeVideoTransformer != null || activeVideoSaveDestination != null) {
            studioStatus?.text = "আগের ভিডিও Export এখনো চলছে। আগে সেটি শেষ বা বাতিল করো।"
            return
        }
        videoExportCancelled.set(false)
        val output = File(cacheDir, "alo-render-" + System.currentTimeMillis() + ".mp4")
        activeVideoRenderFile = output
        activeVideoSaveDestination = null
        val item = MediaItem.Builder().setUri(source)
            .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(pendingVideoTrimStartMs)
                .setEndPositionMs(pendingVideoTrimEndMs)
                .build())
            .build()
        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: ExportResult) {
                activeVideoTransformer = null
                if (videoExportCancelled.get()) {
                    output.delete()
                    activeVideoRenderFile = null
                    val removed = deletePartialVideoDocument(destination)
                    activeVideoSaveDestination = null
                    ui.post {
                        studioRenderProgress?.visibility = View.GONE
                        studioStatus?.text = if (removed) "ভিডিও Export বাতিল হয়েছে।" else "ভিডিও Export বাতিল হয়েছে; নির্বাচিত জায়গায় খালি/অসম্পূর্ণ ফাইল থাকলে সেটি মুছে দাও।"
                    }
                    return
                }
                activeVideoSaveDestination = destination
                val totalBytes = output.length()
                if (!output.exists() || totalBytes <= 0L) {
                    output.delete()
                    activeVideoRenderFile = null
                    activeVideoSaveDestination = null
                    ui.post {
                        studioRenderProgress?.visibility = View.GONE
                        studioStatus?.text = "Render শেষ হয়েছে, কিন্তু MP4 ফাইল খালি বা পাওয়া যায়নি।"
                    }
                    return
                }
                ui.post {
                    studioRenderProgress?.apply { visibility = View.VISIBLE; isIndeterminate = false; progress = 0 }
                    studioStatus?.text = "ভিডিও Render হয়েছে। এখন MP4 ফাইল সেভ হচ্ছে… 0%"
                }
                thread(name = "alo-video-save") {
                    var copied = 0L
                    try {
                        contentResolver.openOutputStream(destination, "w")?.use { sink ->
                            output.inputStream().use { input ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    if (videoExportCancelled.get()) throw InterruptedException("Export cancelled")
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    sink.write(buffer, 0, count)
                                    copied += count
                                    val percent = AloVideoExportProgress.percent(copied, totalBytes)
                                    ui.post {
                                        if (!videoExportCancelled.get()) {
                                            studioRenderProgress?.apply { visibility = View.VISIBLE; isIndeterminate = false; progress = percent }
                                            studioStatus?.text = "MP4 ফাইল সেভ হচ্ছে… $percent%"
                                        }
                                    }
                                }
                                sink.flush()
                            }
                        } ?: throw IllegalStateException("নির্বাচিত ফাইলে লেখা যাচ্ছে না")
                        if (!AloVideoExportProgress.isComplete(videoExportCancelled.get(), copied, totalBytes)) {
                            throw IllegalStateException("MP4 ফাইল সম্পূর্ণ কপি হয়নি")
                        }
                        output.delete()
                        activeVideoRenderFile = null
                        activeVideoSaveDestination = null
                        ui.post {
                            studioRenderProgress?.visibility = View.GONE
                            studioStatus?.text = "✅ ভিডিও Render ও Export সফল হয়েছে। MP4 ফাইলটি নির্বাচিত জায়গায় সেভ হয়েছে।"
                            toast("ALO Edited MP4 সেভ হয়েছে")
                        }
                    } catch (e: Exception) {
                        output.delete()
                        activeVideoRenderFile = null
                        val cancelled = videoExportCancelled.get()
                        val removed = if (cancelled || copied > 0L) deletePartialVideoDocument(destination) else true
                        activeVideoSaveDestination = null
                        ui.post {
                            studioRenderProgress?.visibility = View.GONE
                            studioStatus?.text = when {
                                cancelled && removed -> "ভিডিও Export বাতিল হয়েছে; অসম্পূর্ণ ফাইল পরিষ্কার করা হয়েছে।"
                                cancelled -> "ভিডিও Export বাতিল হয়েছে; নির্বাচিত জায়গায় অসম্পূর্ণ ফাইল থাকলে সেটি মুছে দাও।"
                                else -> "Render হয়েছে, কিন্তু MP4 সম্পূর্ণ সেভ হয়নি: " + (e.message ?: "ত্রুটি").take(160)
                            }
                        }
                    }
                }
            }
            override fun onError(
                composition: androidx.media3.transformer.Composition,
                exportResult: ExportResult,
                exportException: ExportException
            ) {
                activeVideoTransformer = null
                output.delete()
                activeVideoRenderFile = null
                val cancelled = videoExportCancelled.get()
                val removed = if (cancelled) deletePartialVideoDocument(destination) else true
                activeVideoSaveDestination = null
                ui.post {
                    studioRenderProgress?.visibility = View.GONE
                    studioStatus?.text = when {
                        cancelled && removed -> "ভিডিও Render বাতিল করা হয়েছে।"
                        cancelled -> "ভিডিও Render বাতিল হয়েছে; নির্বাচিত জায়গায় খালি ফাইল থাকলে সেটি মুছে দাও।"
                        else -> "❌ ভিডিও Render ব্যর্থ: " + (exportException.message ?: "Media3 error").take(220)
                    }
                }
            }
        }
        try {
            val transformer = Transformer.Builder(this).addListener(listener).build()
            activeVideoTransformer = transformer
            studioRenderProgress?.apply { visibility = View.VISIBLE; isIndeterminate = true; progress = 0 }
            studioStatus?.text = "⏳ Media3 দিয়ে ভিডিও Trim ও MP4 Render চলছে…"
            transformer.start(EditedMediaItem.Builder(item).build(), output.absolutePath)
            val progressHolder = ProgressHolder()
            val progressPoll = object : Runnable {
                override fun run() {
                    if (activeVideoTransformer !== transformer || videoExportCancelled.get()) return
                    val state = transformer.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        val progress = progressHolder.progress.coerceIn(0, 100)
                        studioRenderProgress?.apply {
                            visibility = View.VISIBLE
                            isIndeterminate = false
                            this.progress = progress
                        }
                        studioStatus?.text = "⏳ ভিডিও Render হচ্ছে… $progress%"
                    }
                    if (state != Transformer.PROGRESS_STATE_NOT_STARTED) ui.postDelayed(this, 500L)
                }
            }
            ui.postDelayed(progressPoll, 500L)
        } catch (e: Exception) {
            activeVideoTransformer = null
            output.delete()
            activeVideoRenderFile = null
            activeVideoSaveDestination = null
            studioRenderProgress?.visibility = View.GONE
            studioStatus?.text = "ভিডিও Render শুরু করা যায়নি: " + (e.message ?: "ত্রুটি").take(180)
        }
    }

    /* ---------- creator studio ---------- */
    private fun studioMediaSummary(): String {
        if (studioMediaUris.isEmpty()) return "এখনো কোনো ছবি বা ভিডিও নির্বাচন করা হয়নি।"
        return studioMediaUris.take(30).mapIndexed { index, uri ->
            val metadata = try {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val nameIndex = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = c.getColumnIndex(OpenableColumns.SIZE)
                        val name = if (nameIndex >= 0) c.getString(nameIndex) ?: "Media ${index + 1}" else "Media ${index + 1}"
                        val size = if (sizeIndex >= 0 && !c.isNull(sizeIndex)) c.getLong(sizeIndex) else -1L
                        name to size
                    } else "Media ${index + 1}" to -1L
                } ?: ("Media ${index + 1}" to -1L)
            } catch (_: Exception) { "Media ${index + 1}" to -1L }
            val mime = try { contentResolver.getType(uri) ?: "unknown" } catch (_: Exception) { "unknown" }
            val sizeText = if (metadata.second >= 0L) " • " + if (metadata.second >= 1024L * 1024L) "%.1f MB".format(java.util.Locale.US, metadata.second / 1048576.0) else "${metadata.second} B" else ""
            "${index + 1}. ${metadata.first} ($mime)$sizeText"
        }.joinToString("\n")
    }


    private fun startMagicHourVideo(idea: String, seconds: Int, status: TextView, generate: TextView) {
        val apiKey = AloSecrets.get(this, "magichour_video")
        if (apiKey.isBlank()) {
            status.text = "Magic Hour-এর ফ্রি API Key যোগ করতে Settings খুলছি।"
            generate.isEnabled = true
            show("settings")
            toast("Settings-এ Magic Hour API Key যোগ করো")
            return
        }
        generate.isEnabled = false
        status.text = "🎬 Magic Hour AI ভিডিও তৈরি শুরু হচ্ছে… 480p, 9:16, " + seconds + " সেকেন্ড।"
        thread(name = "alo-magic-hour-video") {
            try {
                val requestBody = JSONObject()
                    .put("model", "ltx-2.5")
                    .put("resolution", "480p")
                    .put("aspect_ratio", "9:16")
                    .put("end_seconds", seconds)
                    .put("audio", true)
                    .put("name", "ChatGPT Gallery Story")
                    .put("style", JSONObject().put("prompt",
                        "Create a complete vertical 9:16 cinematic short video for YouTube Shorts, exactly " + seconds + " seconds. " +
                        "Use coherent realistic scenes, clear subject, natural camera motion, polished lighting and a satisfying ending. " +
                        "Generate suitable synchronized natural ambient sound and music where supported. Story idea: " + idea))
                val create = (URL("https://api.magichour.ai/v1/text-to-video").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 60000
                    setRequestProperty("Authorization", "Bearer " + apiKey)
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Idempotency-Key", java.util.UUID.randomUUID().toString())
                    doOutput = true
                }
                create.outputStream.use { it.write(requestBody.toString().toByteArray(Charsets.UTF_8)) }
                val createCode = create.responseCode
                val createText = (if (createCode in 200..299) create.inputStream else create.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                create.disconnect()
                if (createCode !in 200..299) {
                    val detail = try { JSONObject(createText).optString("message", createText) } catch (_: Exception) { createText }
                    throw IllegalStateException("Magic Hour HTTP " + createCode + ": " + detail.take(220))
                }
                val projectId = JSONObject(createText).optString("id")
                if (projectId.isBlank()) throw IllegalStateException("ভিডিও Project ID পাওয়া যায়নি")
                var downloadUrl = ""
                for (attempt in 0 until 60) {
                    Thread.sleep(10000)
                    val check = (URL("https://api.magichour.ai/v1/video-projects/" + Uri.encode(projectId)).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 15000
                        readTimeout = 30000
                        setRequestProperty("Authorization", "Bearer " + apiKey)
                        setRequestProperty("Accept", "application/json")
                    }
                    val checkCode = check.responseCode
                    val checkText = (if (checkCode in 200..299) check.inputStream else check.errorStream)
                        ?.bufferedReader()?.use { it.readText() }.orEmpty()
                    check.disconnect()
                    if (checkCode !in 200..299) throw IllegalStateException("ভিডিও status HTTP " + checkCode)
                    val data = JSONObject(checkText)
                    val finalStatus = data.optString("status", "unknown")
                    ui.post { status.text = "🎬 AI ভিডিও Render হচ্ছে… (" + finalStatus + ") • " + (attempt + 1) + "/60" }
                    if (finalStatus == "complete") {
                        val downloads = data.optJSONArray("downloads") ?: JSONArray()
                        downloadUrl = downloads.optJSONObject(0)?.optString("url").orEmpty()
                        break
                    }
                    if (finalStatus == "error" || finalStatus == "canceled") {
                        throw IllegalStateException("AI ভিডিও তৈরি হয়নি: " + (data.optJSONObject("error")?.optString("message") ?: finalStatus))
                    }
                }
                if (downloadUrl.isBlank()) throw IllegalStateException("১০ মিনিটের মধ্যে ভিডিও Render শেষ হয়নি। Project ID: " + projectId)
                val dm = getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
                val fileName = "ChatGPT-Gallery-Story-" + System.currentTimeMillis() + ".mp4"
                val req = android.app.DownloadManager.Request(Uri.parse(downloadUrl))
                    .setTitle("ChatGPT Gallery Story")
                    .setDescription("ALO তৈরি করা " + seconds + " সেকেন্ডের AI ভিডিও")
                    .setMimeType("video/mp4")
                    .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                dm.enqueue(req)
                ui.post {
                    status.text = "✅ AI ভিডিও তৈরি হয়েছে। Downloads ফোল্ডারে ডাউনলোড হচ্ছে: " + fileName
                    generate.isEnabled = true
                    toast("AI ভিডিও Render সম্পন্ন! Downloads-এ সেভ হচ্ছে")
                }
            } catch (e: Exception) {
                ui.post {
                    status.text = "❌ AI ভিডিও তৈরি হয়নি: " + (e.message ?: "অজানা সমস্যা").take(260)
                    generate.isEnabled = true
                }
            }
        }
    }

    private fun studioView(): View {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), dp(12)) }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(tv("🛠️ আলো Creator Studio", 22f, TX, true), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(btn("←", CARD) { show("home") })
        root.addView(header, lp(4))
        root.addView(tv("অ্যাপ • ওয়েবসাইট • ভিডিও এডিট • সোশ্যাল পোস্ট", 12f, MUT), lp(2))
        val mode = Spinner(this)
        val modes = arrayOf("Android App / APK প্রজেক্ট", "Website প্রজেক্ট", "YouTube Gallery Story • AI ভিডিও পরিকল্পনা", "Social Media Caption")
        mode.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, modes)
        root.addView(tv("কী তৈরি করতে চাও?", 14f, TX, true), lp(12))
        root.addView(mode, lp(2))
        val storyDuration = Spinner(this)
        storyDuration.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, arrayOf("১০ সেকেন্ড", "১৫ সেকেন্ড", "২৫ সেকেন্ড"))
        root.addView(tv("YouTube Story ভিডিওর দৈর্ঘ্য", 12f, MUT), lp(6))
        root.addView(storyDuration, lp(2))
        root.addView(tv("চ্যানেল: ChatGPT Gallery Story • ভিডিওর আইডিয়া / Prompt", 11f, MUT), lp(4))
        val prompt = EditText(this).apply {
            hint = "তোমার আইডিয়া বিস্তারিত লিখো…"; setHintTextColor(MUT); setTextColor(TX); textSize = 14f
            minLines = 3; gravity = Gravity.TOP; background = bg(CARD, 14); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        root.addView(prompt, lp(8))
        val result = EditText(this).apply {
            hint = "AI তৈরি করা পরিকল্পনা / কোড এখানে আসবে…"; setHintTextColor(MUT); setTextColor(TX); textSize = 12f
            minLines = 7; gravity = Gravity.TOP; background = bg(CARD, 14); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        root.addView(result, LinearLayout.LayoutParams(-1, 0, 1f).apply { setMargins(0, dp(8), 0, dp(8)) })
        val status = tv("তোমার আইডিয়া লিখে AI দিয়ে তৈরি শুরু করো।", 12f, MUT)
        studioStatus = status
        root.addView(status, lp(2))
        val renderProgress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }
        studioRenderProgress = renderProgress
        root.addView(renderProgress, lp(4))
        lateinit var generate: TextView
        generate = btn("✨ AI দিয়ে তৈরি করো") {
            val idea = prompt.text.toString().trim()
            if (idea.isBlank()) { toast("আগে তোমার আইডিয়া লিখো"); return@btn }
            val selected = modes[mode.selectedItemPosition]
            if (mode.selectedItemPosition in 0..1) {
                val kind = if (mode.selectedItemPosition == 0) "android" else "website"
                status.text = "⏳ $selected-এর প্রকৃত source file তৈরি হচ্ছে…"
                generate.isEnabled = false
                executeProjectRequest(idea, kind)
                return@btn
            }
            if (mode.selectedItemPosition == 2) {
                val seconds = when (storyDuration.selectedItemPosition) { 0 -> 10; 1 -> 15; else -> 25 }
                val instruction = AloYouTubeStoryPlan.instruction(idea, seconds)
                val userPrompt = "চ্যানেল: ChatGPT Gallery Story\\nসময়: $seconds সেকেন্ড\\nআইডিয়া: $idea\\nসম্পূর্ণ ভিডিও production package বাংলায় তৈরি করো।"
                status.text = "⏳ ChatGPT Gallery Story-এর জন্য AI গল্প, দৃশ্য ও ভয়েসওভার পরিকল্পনা তৈরি হচ্ছে…"
                generate.isEnabled = false
                thread(name = "alo-youtube-story-plan") {
                    val answer = try { ask(instruction, listOf(Msg("user", userPrompt, System.currentTimeMillis())), 7000) }
                        catch (e: Exception) { "ত্রুটি: " + (e.message ?: "AI উত্তর পাওয়া যায়নি") }
                    ui.post {
                        result.setText(answer)
                        status.text = if (answer.startsWith("ত্রুটি:")) "❌ ভিডিও পরিকল্পনা তৈরি হয়নি"
                            else "✅ স্ক্রিপ্ট ও production plan তৈরি হয়েছে। এটি এখনো MP4 ভিডিও নয়; দৃশ্যের AI generation ও final render আলাদা ধাপ।"
                        generate.isEnabled = true
                    }
                }
                return@btn
            }
            val instruction = "তুমি একজন social media strategist। platform অনুযায়ী title, caption, topic ও প্রাসঙ্গিক hashtag তৈরি করো। মিথ্যা দাবি বা অপ্রাসঙ্গিক hashtag দেবে না।"
            val userPrompt = "প্রজেক্টের ধরন: $selected\\nব্যবহারকারীর আইডিয়া: $idea\\nবাংলায় পরিষ্কারভাবে উত্তর দাও। প্রয়োজনীয় কোড code block-এ দাও।"
            status.text = "⏳ সংযুক্ত Groq / Gemini AI দিয়ে তৈরি হচ্ছে…"
            generate.isEnabled = false
            thread {
                val answer = try { ask(instruction, listOf(Msg("user", userPrompt, System.currentTimeMillis()))) }
                    catch (e: Exception) { "ত্রুটি: " + (e.message ?: "AI উত্তর পাওয়া যায়নি") }
                ui.post {
                    result.setText(answer)
                    status.text = if (answer.startsWith("ত্রুটি:")) "❌ তৈরি করা যায়নি" else "✅ খসড়া তৈরি হয়েছে। কপি বা Export করতে পারো।"
                    generate.isEnabled = true
                }
            }
        }.apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }
        root.addView(generate, lp(8))
        root.addView(btn("🎬 সত্যিকারের AI MP4 ভিডিও তৈরি ও ডাউনলোড", 0xFF256D50.toInt()) {
            if (mode.selectedItemPosition != 2) {
                toast("আগে YouTube Gallery Story মোড নির্বাচন করো")
                return@btn
            }
            val idea = prompt.text.toString().trim()
            if (idea.isBlank()) { toast("আগে ভিডিওর Prompt লিখো"); return@btn }
            val seconds = when (storyDuration.selectedItemPosition) { 0 -> 10; 1 -> 15; else -> 25 }
            startMagicHourVideo(idea, seconds, status, generate)
        }, lp(6))
        val actions = LinearLayout(this).apply { gravity = Gravity.CENTER }
        actions.addView(btn("📋 কপি", CARD) {
            val clip = ClipData.newPlainText("Alo Creator Studio", result.text.toString())
            (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(clip)
            toast("কোড / লেখা কপি হয়েছে")
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(0, 0, dp(5), 0) })
        actions.addView(btn("📤 Export / Share", CARD) {
            val text = result.text.toString()
            if (text.isBlank()) toast("আগে কিছু তৈরি করো") else
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "প্রজেক্ট Export করো"))
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(5), 0, 0, 0) })
        root.addView(actions, lp(8))
        root.addView(tv("ভিডিও পোস্ট", 16f, TX, true), lp(14))
        val platform = Spinner(this)
        platform.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, arrayOf("Facebook", "TikTok", "YouTube"))
        root.addView(platform, lp(4))
        root.addView(btn("🎞️ ফোন থেকে ভিডিও নির্বাচন করো", CARD) {
            try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*").addCategory(Intent.CATEGORY_OPENABLE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION), 730) }
            catch (e: Exception) { toast("ভিডিও বাছাই করা যাচ্ছে না") }
        }, lp(4))
        root.addView(btn("✂️ ভিডিও Trim করে MP4 Render / Export", 0xFF256D50.toInt()) {
            val uri = studioVideoUri
            if (uri == null) {
                toast("আগে ভিডিও নির্বাচন করো")
                try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*").addCategory(Intent.CATEGORY_OPENABLE)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION), 730) }
                catch (e: Exception) { toast("ভিডিও পিকার খোলা যায়নি") }
            } else showVideoTrimDialog(uri)
        }, lp(4))
        root.addView(btn("⏹️ চলমান Video Render / Save বাতিল", CARD) {
            try {
                videoExportCancelled.set(true)
                activeVideoTransformer?.cancel()
                activeVideoTransformer = null
                val output = activeVideoRenderFile
                output?.delete()
                activeVideoRenderFile = null
                renderProgress.visibility = View.GONE
                status.text = "ভিডিও Export বাতিলের অনুরোধ নেওয়া হয়েছে। অসম্পূর্ণ ফাইল থাকলে পরিষ্কার করা হচ্ছে।"
            } catch (_: Exception) {
                renderProgress.visibility = View.GONE
                status.text = "Export বাতিলের অনুরোধ সম্পন্ন হয়নি।"
            }
        }, lp(4))
        val mediaList = tv(studioMediaSummary(), 11f, MUT)
        studioMediaList = mediaList
        root.addView(tv("🖼️ Gallery থেকে একাধিক ছবি ও ভিডিও", 15f, TX, true), lp(12))
        root.addView(btn("＋ ছবি / ভিডিও একসঙ্গে নির্বাচন করো", CARD) {
            try {
                val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                }
                startActivityForResult(pick, 744)
            } catch (e: Exception) { toast("Gallery picker খোলা যায়নি: " + (e.message ?: "").take(100)) }
        }, lp(4))
        root.addView(mediaList, lp(4))
        root.addView(tv("🎬 Multi-clip Timeline / Montage", 16f, TX, true), lp(12))
        val timelineLabel = tv(timelineSummary(), 11f, MUT)
        root.addView(timelineLabel, lp(4))
        root.addView(btn("＋ একাধিক ভিডিও ক্লিপ যোগ করো", CARD) {
            try {
                val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "video/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                }
                startActivityForResult(pick, 745)
            } catch (e: Exception) { toast("ভিডিও ক্লিপ বাছাই করা যায়নি: " + (e.message ?: "").take(90)) }
        }, lp(4))
        root.addView(btn("↕️ Timeline সাজাও / ক্লিপ বাদ দাও", CARD) {
            showTimelineManager(timelineLabel)
        }, lp(4))
        root.addView(btn("📝 Subtitle / Caption থেকে SRT তৈরি করো", CARD) { showSubtitleExportDialog() }, lp(4))
        root.addView(btn("🎞️ সব ক্লিপ জুড়ে একটি MP4 তৈরি করো", 0xFF256D50.toInt()) {
            if (studioTimelineUris.size < 2) { toast("Montage-এর জন্য অন্তত ২টি ভিডিও ক্লিপ যোগ করো"); return@btn }
            AlertDialog.Builder(this).setTitle("Multi-clip Montage")
                .setMessage("${studioTimelineUris.size}টি ক্লিপ বর্তমান Timeline ক্রমে জোড়া দিয়ে একটি MP4 তৈরি হবে। Crossfade transition এই Media3 সংস্করণে সমর্থিত নয়।")
                .setNegativeButton("বাতিল", null)
                .setPositiveButton("Export") { _, _ ->
                    val save = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE); type = "video/mp4"
                        putExtra(Intent.EXTRA_TITLE, "ALO-Montage-" + System.currentTimeMillis() + ".mp4")
                    }
                    try { startActivityForResult(save, 746) } catch (e: Exception) { toast("Export location খোলা যায়নি") }
                }.show()
        }, lp(4))
        root.addView(btn("🧹 নির্বাচিত মিডিয়া মুছে ফেলো", CARD) {
            studioMediaUris.clear()
            p.edit().remove("studio_media_uris").apply()
            mediaList.text = studioMediaSummary()
            status.text = "নির্বাচিত মিডিয়া তালিকা পরিষ্কার করা হয়েছে।"
        }, lp(4))
        root.addView(btn("✨ নির্বাচিত মিডিয়ার Video Storyboard তৈরি করো") {
            if (studioMediaUris.isEmpty()) { toast("আগে Gallery থেকে ছবি বা ভিডিও নির্বাচন করো"); return@btn }
            val details = studioMediaUris.take(30).mapIndexed { index, uri ->
                val name = try {
                    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    } ?: "Media ${index + 1}"
                } catch (_: Exception) { "Media ${index + 1}" }
                val mime = contentResolver.getType(uri) ?: "unknown"
                "${index + 1}. $name ($mime)"
            }.joinToString("\\n")
            val instruction = """তুমি ALO Creator Studio-এর Video Story Producer।
ব্যবহারকারীর নির্বাচিত মিডিয়ার তালিকা:
$details
শুধু metadata দেখে কোনো ছবির দৃশ্য, মানুষ, স্থান বা ভিডিওর ঘটনা কল্পনা করবে না। যা জানা নেই তা স্পষ্টভাবে 'মিডিয়া দেখে যাচাই করতে হবে' বলবে।
বাংলায় একটি ব্যবহারযোগ্য ভিডিও পরিকল্পনা তৈরি করো:
১) সম্ভাব্য গল্পের ধারণা ও ক্রম (শুধু filename/type থেকে অনুমানযোগ্য সীমার মধ্যে)
২) প্রতিটি clip/ছবির প্রস্তাবিত অবস্থান ও আনুমানিক duration
৩) narration/voiceover draft
৪) on-screen caption
৫) title, description, relevant hashtags
৬) YouTube long video এবং Shorts/Reels কাটার প্রস্তাব
এটি storyboard/পরিকল্পনা—এখনো rendered video নয়।"""
            status.text = "⏳ নির্বাচিত মিডিয়ার তালিকা দিয়ে storyboard তৈরি হচ্ছে…"
            thread(name = "alo-gallery-storyboard") {
                val answer = try { ask(instruction, emptyList(), 5000) }
                    catch (e: Exception) { "ত্রুটি: " + (e.message ?: "AI উত্তর পাওয়া যায়নি") }
                ui.post {
                    result.setText(answer)
                    status.text = if (answer.startsWith("ত্রুটি:")) "❌ Storyboard তৈরি হয়নি" else "✅ Storyboard খসড়া তৈরি হয়েছে। এটি এখনো ভিডিও render করেনি।"
                }
            }
        }, lp(6))
        root.addView(tv("গোপনীয়তা: নির্বাচিত ফাইলের URI ফোনে ব্যবহৃত হয়। Storyboard তৈরিতে শুধু ফাইলের নাম ও ধরন AI-কে পাঠানো হয়; ছবির দৃশ্য বিশ্লেষণ বা ভিডিও render এই ধাপে হয় না।", 10f, MUT), lp(4))
        root.addView(btn("🚀 নির্বাচিত প্ল্যাটফর্মে Share করো") {
            val uri = studioVideoUri
            if (uri == null) { toast("আগে ভিডিও নির্বাচন করো"); return@btn }
            val caption = result.text.toString().take(3500)
            val pkg = when (platform.selectedItemPosition) {
                0 -> "com.facebook.katana"
                1 -> "com.zhiliaoapp.musically"
                else -> "com.google.android.youtube"
            }
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "video/*"; putExtra(Intent.EXTRA_STREAM, uri)
                if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
                clipData = ClipData.newUri(contentResolver, "Alo video", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                val targeted = Intent(share).setPackage(pkg)
                if (targeted.resolveActivity(packageManager) != null) startActivity(targeted)
                else startActivity(Intent.createChooser(share, "ভিডিও Share করো"))
                status.text = "Share স্ক্রিন খোলা হয়েছে। ভিডিও ও লেখা যাচাই করে নিজে Publish চাপো।"
            } catch (e: Exception) { toast("Share করা যায়নি") }
        }, lp(4))
        root.addView(tv("নোট: এই সংস্করণে AI খসড়া, কোড Export এবং ভিডিও Share করা যায়। APK build/install ও সরাসরি social publishing-এর জন্য পরের ধাপে GitHub build connection এবং platform OAuth/API অনুমোদন যুক্ত করতে হবে।", 10f, MUT), lp(8))
        return root
    }


    /* ---------- ALO V7 agent control center ---------- */
    private fun repairV7Setup() {
        if (listOf("groq", "key", "openai", "claude", "xai", "openrouter").all { p.getString(it, "").isNullOrBlank() }) {
            toast("প্রথমে Groq বা Gemini API key সেট করো")
            show("settings")
            return
        }
        if (AloAccess.inst == null) {
            toast("ফোন নিয়ন্ত্রণের Accessibility চালু করতে হবে")
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            toast("অন্য অ্যাপের উপর দেখানোর অনুমতি চালু করতে হবে")
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName)))
            return
        }
        val required = mutableListOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.SEND_SMS,
            Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS)
        if (Build.VERSION.SDK_INT >= 33) required.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = required.filter { checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), 781)
            return
        }
        v7.recordTask("ALO সেটআপ পরীক্ষা", "done", "স্থানীয় সেটআপে দৃশ্যমান সমস্যা পাওয়া যায়নি")
        showV7Message("ALO Setup Repair", "প্রাথমিক সেটআপ ঠিক আছে। যদি কোনো নির্দিষ্ট কাজ ব্যর্থ হয়, কাজের ইতিহাস থেকে তার বিবরণ দেখো।")
    }

    private fun showV7Message(title: String, message: String) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("ঠিক আছে", null).show()
    }

    private fun testAiProvider() {
        toast("AI সংযোগ পরীক্ষা হচ্ছে…")
        thread {
            val result = try {
                val answer = ask("তুমি আলো। বাংলায় সংক্ষিপ্তভাবে শুধু বলো: AI সংযোগ পরীক্ষা সফল।",
                    listOf(Msg("user", "সংযোগ পরীক্ষা", System.currentTimeMillis())))
                "সফল। নির্বাচিত/Auto Provider থেকে উত্তর এসেছে:\n" + answer.take(300)
            } catch (e: Exception) {
                "ব্যর্থ।\n" + (e.message ?: "অজানা সংযোগ সমস্যা").take(500)
            }
            ui.post {
                v7.recordTask("AI Provider সংযোগ পরীক্ষা", if (result.startsWith("সফল")) "done" else "failed", result)
                showV7Message("AI সংযোগ পরীক্ষা", result)
            }
        }
    }

    private fun shareV7Report() {
        val report = v7.report() + "\n\nসাম্প্রতিক কাজ:\n" +
            v7.taskHistory().take(20).joinToString("\n") {
                "• ${it.optString("status")}: ${it.optString("title")} — ${it.optString("detail")}"
            }
        val share = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "ALO V7 কাজের রিপোর্ট")
            .putExtra(Intent.EXTRA_TEXT, report)
        startActivity(Intent.createChooser(share, "ALO রিপোর্ট Share করো"))
        v7.recordTask("রিপোর্ট Export", "handed_off")
    }

    private fun v7View(): View {
        val routines = v7.routines().joinToString("\n") { "• " + it.optString("title") + if (it.optBoolean("daily")) " (প্রতিদিন)" else "" }
        val routineText = if (routines.isBlank()) "এখনো কোনো রুটিন নেই।" else routines
        val history = v7.taskHistory().take(8).joinToString("\n") {
            "• " + it.optString("status") + ": " + it.optString("title") +
                if (it.optString("detail").isBlank()) "" else "\n  " + it.optString("detail").take(180)
        }
        val provider = when (v7.provider()) { "groq" -> "Groq"; "gemini" -> "Gemini"; "openai" -> "OpenAI"; "claude" -> "Claude"; "xai" -> "Grok"; "openrouter" -> "OpenRouter"; else -> "Auto fallback" }
        return page(
            tv("🤖 ALO V7 Agent", 24f, TX, true),
            tv("ফোন, স্মৃতি, রুটিন, কাজের ইতিহাস ও AI টুল এক জায়গা থেকে পরিচালনা করো।", 13f, MUT),
            card().apply {
                addView(tv("AI Provider: $provider", 16f, TX, true))
                addView(tv("Auto মানে Groq আগে, Gemini fallback।", 12f, MUT))
                addView(btn("AI Provider পরিবর্তন", CARD) {
                    val labels = arrayOf("Auto fallback (সব সংযুক্ত)", "Groq", "Gemini", "OpenAI", "Claude", "Grok", "OpenRouter")
                    val values = arrayOf("auto", "groq", "gemini", "openai", "claude", "xai", "openrouter")
                    AlertDialog.Builder(this@MainActivity).setTitle("AI Provider").setItems(labels) { _, i ->
                        v7.setProvider(values[i]); show("v7")
                    }.show()
                }, lp(8))
            },
            card().apply {
                addView(tv("📱 ফোন ও অ্যাপ নিয়ন্ত্রণ", 16f, TX, true))
                addView(tv("Accessibility চালু থাকলে অ্যাপ খোলা, স্ক্রিনের লেখা পড়া, বাটন ও টেক্সট ফিল্ড নিয়ন্ত্রণ করা যায়।", 12f, MUT))
                addView(btn("ইনস্টল করা অ্যাপ দেখো", CARD) { showApps() }, lp(8))
                addView(btn("Accessibility সেটিংস", CARD) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, lp(6))
                addView(btn("ডিভাইসের অবস্থা", CARD) { showV7Message("ডিভাইস মনিটর", v7.deviceStatus()) }, lp(6))
            },
            card().apply {
                addView(tv("📂 ফাইল পরিচালনা", 16f, TX, true))
                addView(tv("Android-এর নিরাপদ ফাইল পিকার দিয়ে ফাইল খোলা ও নতুন TXT ফাইল তৈরি করা যাবে।", 12f, MUT))
                addView(btn("ফাইল ব্রাউজ / নির্বাচন", CARD) { openV7Files() }, lp(8))
                addView(btn("নতুন TXT ফাইল তৈরি", CARD) { createV7TextFile() }, lp(6))
                addView(btn("নির্বাচিত ফাইল পড়ো", CARD) { readV7File() }, lp(6))
                addView(btn("নির্বাচিত ফাইল Share", CARD) { shareV7File() }, lp(6))
                addView(btn("নির্বাচিত ফাইল মুছো", CARD) { deleteV7File() }, lp(6))
            },
            card().apply {
                addView(tv("⏰ রুটিন ও ব্যাকগ্রাউন্ড রিমাইন্ডার", 16f, TX, true))
                addView(tv(routineText, 12f, MUT))
                addView(btn("নতুন রুটিন যোগ", CARD) { addRoutineDialog() }, lp(8))
                addView(btn("শেষ রুটিন Undo", CARD) { toast(v7.undoLast()); show("v7") }, lp(6))
            },
            card().apply {
                addView(tv("🧠 স্মৃতি ও নতুন দক্ষতা", 16f, TX, true))
                addView(tv("সংরক্ষিত স্মৃতি: " + (memList().size + v7.memories().size) + " • কাস্টম দক্ষতা: " + v7.skills().size, 12f, MUT))
                addView(btn("নতুন স্মৃতি যোগ", CARD) {
                    val e = EditText(this@MainActivity)
                    AlertDialog.Builder(this@MainActivity).setTitle("আলো কী মনে রাখবে?").setView(e)
                        .setPositiveButton("সেভ") { _, _ -> val s = e.text.toString().trim(); if (s.isNotBlank()) { memAdd(s); v7.addMemory(s) }; show("v7") }
                        .setNegativeButton("বাতিল", null).show()
                }, lp(8))
                addView(btn("নতুন দক্ষতা / Skill তৈরি", CARD) { addSkillDialog() }, lp(6))
            },
            card().apply {
                addView(tv("🔐 অনুমতি ব্যবস্থাপনা", 16f, TX, true))
                addView(tv("সাধারণ নিরাপদ কাজের অনুমতি সাময়িকভাবে মনে রাখা যায়; কল, মেসেজ, কেনাকাটা ও মোছার মতো কাজের জন্য প্রতিবার নতুন সম্মতি লাগবে।", 12f, MUT))
                addView(btn("সাধারণ কাজের অনুমতি ২৪ ঘণ্টা", CARD) { v7.grantScope("ordinary_actions", 24); toast("সাময়িক অনুমতি সংরক্ষিত") }, lp(8))
            },
            card().apply {
                addView(tv("🛡️ ডায়াগনস্টিক ও কাজের রিপোর্ট", 16f, TX, true))
                addView(btn("নিজে পরীক্ষা / সমস্যা শনাক্ত", CARD) { showV7Message("ALO Diagnostics", v7.diagnostics()) }, lp(8))
                addView(btn("AI Provider সংযোগ পরীক্ষা", CARD) { testAiProvider() }, lp(6))
                addView(btn("সমস্যা ঠিক করার চেষ্টা", CARD) { repairV7Setup() }, lp(6))
                addView(btn("কাজের ইতিহাস", CARD) { showV7Message("সাম্প্রতিক কাজ", if (history.isBlank()) "এখনো কাজের রেকর্ড নেই।" else history) }, lp(6))
                addView(btn("সম্পূর্ণ রিপোর্ট", CARD) { showV7Message("ALO V7 Report", v7.report()) }, lp(6))
                addView(btn("রিপোর্ট Share / Export", CARD) { shareV7Report() }, lp(6))
            },
            tv("নোট: রুটিন এখন নোটিফিকেশন-ভিত্তিক রিমাইন্ডার; AI নিজে থেকে ব্যাকগ্রাউন্ডে কাজ চালানোর জন্য আলাদা সার্ভিস প্রয়োজন।", 11f, MUT)
        )
    }

    private fun showApps() {
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launch, 0).sortedBy { it.loadLabel(packageManager).toString().lowercase() }
        if (apps.isEmpty()) { toast("কোনো অ্যাপ পাওয়া যায়নি"); return }
        val labels = apps.map { it.loadLabel(packageManager).toString() }.toTypedArray()
        val dialog = AlertDialog.Builder(this).setTitle("ফোনের অ্যাপ").setItems(labels) { _, i ->
            val info = apps[i].activityInfo
            try {
                val target = packageManager.getLaunchIntentForPackage(info.packageName) ?: return@setItems
                startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                v7.recordTask("অ্যাপ খোলা: " + labels[i], "done")
            } catch (e: Exception) { v7.recordTask("অ্যাপ খোলা: " + labels[i], "failed", e.message ?: "") }
        }.setNegativeButton("বন্ধ", null).create()
        dialog.setOnShowListener {
            dialog.listView.setOnItemLongClickListener { _, _, position, _ ->
                val pkg = apps[position].activityInfo.packageName
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
                true
            }
        }
        dialog.show()
    }

    private fun openV7Files() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)
        startActivityForResult(i, 740)
    }

    private fun readV7File() {
        val uri = lastV7FileUri ?: run { toast("আগে ফাইল নির্বাচন করো"); return }
        try {
            val text = contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArray(12000); val count = stream.read(buffer)
                if (count > 0) String(buffer, 0, count, Charsets.UTF_8) else ""
            } ?: "ফাইলটি পড়া যায়নি।"
            showV7Message("ফাইলের বিষয়বস্তু", text)
            v7.recordTask("ফাইল পড়া", "done", uri.toString())
        } catch (e: Exception) {
            v7.recordTask("ফাইল পড়া", "failed", e.message ?: "")
            toast("ফাইলটি পড়া যায়নি")
        }
    }

    private fun shareV7File() {
        val uri = lastV7FileUri ?: run { toast("আগে ফাইল নির্বাচন করো"); return }
        try {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = contentResolver.getType(uri) ?: "*/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = android.content.ClipData.newUri(contentResolver, "ALO file", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(share, "ফাইল Share করো"))
            v7.recordTask("ফাইল Share", "handed_off", uri.toString())
        } catch (e: Exception) { toast("ফাইল Share করা যায়নি") }
    }

    private fun deleteV7File() {
        val uri = lastV7FileUri ?: run { toast("আগে ফাইল নির্বাচন করো"); return }
        confirm("নির্বাচিত ফাইলটি স্থায়ীভাবে মুছতে চাও?") {
            try {
                val deleted = android.provider.DocumentsContract.deleteDocument(contentResolver, uri)
                if (deleted) { lastV7FileUri = null; v7.recordTask("ফাইল মুছে ফেলা", "done", uri.toString()); toast("ফাইল মুছে ফেলা হয়েছে") }
                else toast("এই ফাইল প্রদানকারী মুছে ফেলার অনুমতি দেয়নি")
            } catch (e: Exception) { v7.recordTask("ফাইল মুছে ফেলা", "failed", e.message ?: ""); toast("ফাইল মুছে ফেলা যায়নি") }
        }
    }

    private fun createV7TextFile() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), 0) }
        val name = EditText(this).apply { hint = "ফাইলের নাম"; setText("alo-note.txt") }
        val body = EditText(this).apply { hint = "ফাইলের লেখা"; minLines = 4; gravity = Gravity.TOP }
        box.addView(name); box.addView(body)
        AlertDialog.Builder(this).setTitle("নতুন TXT ফাইল").setView(box)
            .setPositiveButton("ফাইল তৈরি") { _, _ ->
                pendingV7FileText = body.text.toString()
                val i = Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/plain")
                    .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, name.text.toString().ifBlank { "alo-note.txt" })
                startActivityForResult(i, 741)
            }.setNegativeButton("বাতিল", null).show()
    }

    private fun addRoutineDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), 0) }
        val title = EditText(this).apply { hint = "রুটিনের নাম" }
        val instruction = EditText(this).apply { hint = "কী মনে করিয়ে দেবে?"; minLines = 2 }
        val daily = CheckBox(this).apply { text = "প্রতিদিন পুনরাবৃত্তি" }
        box.addView(title); box.addView(instruction); box.addView(daily)
        AlertDialog.Builder(this).setTitle("নতুন রুটিন").setView(box)
            .setPositiveButton("সময় বেছে নাও") { _, _ ->
                val t = title.text.toString().ifBlank { "আলোর রুটিন" }
                val d = instruction.text.toString().ifBlank { "তোমার নির্ধারিত কাজের সময় হয়েছে।" }
                val now = java.util.Calendar.getInstance()
                android.app.TimePickerDialog(this, { _, hour, minute ->
                    val at = java.util.Calendar.getInstance().apply {
                        set(java.util.Calendar.HOUR_OF_DAY, hour); set(java.util.Calendar.MINUTE, minute); set(java.util.Calendar.SECOND, 0)
                        if (timeInMillis <= System.currentTimeMillis()) add(java.util.Calendar.DAY_OF_YEAR, 1)
                    }.timeInMillis
                    v7.saveRoutine(t, d, at, daily.isChecked)
                    toast("রুটিন সংরক্ষিত হয়েছে"); show("v7")
                }, now.get(java.util.Calendar.HOUR_OF_DAY), now.get(java.util.Calendar.MINUTE), true).show()
            }.setNegativeButton("বাতিল", null).show()
    }

    private fun addSkillDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), 0) }
        val name = EditText(this).apply { hint = "দক্ষতার নাম" }
        val instruction = EditText(this).apply { hint = "এই দক্ষতা কীভাবে কাজ করবে?"; minLines = 3; gravity = Gravity.TOP }
        box.addView(name); box.addView(instruction)
        AlertDialog.Builder(this).setTitle("কাস্টম দক্ষতা তৈরি").setView(box)
            .setPositiveButton("সেভ") { _, _ ->
                v7.saveSkill(name.text.toString(), instruction.text.toString())
                toast("দক্ষতা সংরক্ষণ করা হয়েছে"); show("v7")
            }.setNegativeButton("বাতিল", null).show()
    }

    /* ---------- dialogs ---------- */
    private fun textDialog(title: String, key: String, secret: Boolean) {
        val e = EditText(this)
        e.hint = if (secret) if (key == "github_token") "GitHub Token পেস্ট করো" else "এখানে API Key পেস্ট করো" else ""
        if (secret) {
            e.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            e.setText(AloSecrets.get(this, key))
        } else e.setText(p.getString(key, ""))
        AlertDialog.Builder(this).setTitle(title).setView(e)
            .setPositiveButton("সেভ") { _, _ ->
                val value = e.text.toString().trim()
                if (secret) {
                    AloSecrets.put(this, key, value)
                    toast(if (value.isBlank()) "API Key মুছে ফেলা হয়েছে" else "API Key Android Keystore দিয়ে এনক্রিপ্ট করে সংরক্ষণ করা হয়েছে")
                } else p.edit().putString(key, value).apply()
                show("settings")
            }
            .setNegativeButton("বাতিল", null).show()
    }

    private fun accountDialog() {
        val user = cloudAccount.currentUser()
        if (user == null) { accountCredentialsDialog(); return }
        AlertDialog.Builder(this).setTitle("ALO Account")
            .setMessage("Account: ${user.email}\nRole: ${if (user.isAdmin) "OWNER / ADMIN" else "NORMAL USER"}\nAccount type: এই ফোনে সংরক্ষিত")
            .setPositiveButton("Local Chat Storage") { _, _ ->
                showV7Message("Local Chat Storage", "তোমার কথোপকথন এই ফোনের অভ্যন্তরীণ স্টোরেজে রাখা হয়। অ্যাপের ডেটা মুছলে বা আনইনস্টল করলে ব্যাকআপ ছাড়া তা হারাতে পারে।")
            }
            .setNeutralButton("Logout") { _, _ ->
                cloudAccount.signOut(); chat.clear(); loadChat(); toast("Logout হয়েছে"); show("auth")
            }
            .setNegativeButton("বন্ধ", null).show()
    }

    private fun accountCredentialsDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), 0) }
        val email = EditText(this).apply { hint = "Gmail"; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS }
        val password = EditText(this).apply { hint = "Password"; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD }
        box.addView(email); box.addView(password, lp(8))
        AlertDialog.Builder(this).setTitle("ALO Account")
            .setMessage("Owner Login অথবা Normal User account ব্যবহার করো।")
            .setView(box)
            .setPositiveButton("Login") { _, _ -> performAccountAuth(email.text.toString(), password.text.toString(), false) }
            .setNeutralButton("নতুন User Account") { _, _ -> performAccountAuth(email.text.toString(), password.text.toString(), true) }
            .setNegativeButton("বাতিল", null).show()
    }

    private fun performAccountAuth(email: String, password: String, create: Boolean) {
        if (email.isBlank() || password.isBlank()) { toast("Gmail ও Password দুটোই লিখো"); return }
        thread(name = "alo-local-auth") {
            try {
                val user = if (create) cloudAccount.signUp(email, password) else cloudAccount.signIn(email, password)
                ui.post {
                    val welcome = if (user.isAdmin)
                        "স্বাগতম, Owner! 💜 ALO Admin Control Center প্রস্তুত।"
                    else
                        "স্বাগতম, ${user.email}! তোমার ALO User account চালু হয়েছে।"
                    val previousHistory = chat.toList()
                    chat.clear(); loadChat()
                    val migratedKey = "account_migrated_${user.uid}"
                    if (!p.getBoolean(migratedKey, false)) {
                        if (chat.isEmpty() && previousHistory.isNotEmpty()) chat.addAll(previousHistory)
                        p.edit().putBoolean(migratedKey, true).apply()
                        ctx = chat.size
                        if (chat.isNotEmpty()) saveChat()
                    }
                    p.edit().putString("name", user.email.substringBefore("@")).apply()
                    addMsg("model", welcome)
                    show("home")
                    speak(welcome)
                    toast(if (user.isAdmin) "Owner Login সফল" else "User Login সফল")
                }
            } catch (e: Exception) {
                ui.post { toast("Account কাজ করেনি: " + (e.message ?: "অজানা ত্রুটি").take(180)) }
            }
        }
    }

    private fun adminDashboardView(): View {
        val user = cloudAccount.currentUser() ?: return page(tv("Admin account পাওয়া যায়নি", 16f, TX))
        return page(
            tv("👑 ALO ADMIN CONTROL", 23f, TX, true),
            tv("স্বাগতম, Admin! 💜", 20f, 0xFFBDA8FF.toInt(), true),
            tv("Verified owner: ${user.email}", 13f, MUT),
            card().apply {
                addView(tv("Admin Security", 16f, TX, true))
                addView(tv("Owner access এই private-test build-এ app-এর local Owner credential দিয়ে যাচাই করা হয়। এটি server-side security নয়; public release-এর আগে server-based role protection যোগ করতে হবে।", 12f, MUT))
            },
            card().apply {
                addView(tv("📱 Local Data Manager", 16f, TX, true))
                addView(tv("এই ডিভাইসে সংরক্ষিত কথোপকথন: ${chat.size}টি। Cloud chat sync বন্ধ; ডেটা এই ফোনেই থাকে।", 12f, MUT))
                addView(btn("Local Storage তথ্য", CARD) {
                    showV7Message("Local Data Manager", "সংরক্ষিত কথোপকথন: ${chat.size}টি\nচ্যাট স্টোরেজ: app-private storage\nঅ্যাপ আনইনস্টল বা ডেটা মুছলে স্থানীয় চ্যাট হারাতে পারে।")
                }, lp(8))
            },
            card().apply {
                addView(tv("🛠 Build & Creator Manager", 16f, TX, true))
                addView(tv("Creator Studio, All-Agent Control Center এবং APK build এক জায়গায়।", 12f, MUT))
                addView(btn("Creator Studio", CARD) { show("studio") }, lp(8))
                addView(btn("All-Agent Control Center", CARD) { show("v7") }, lp(6))
                addView(btn("APK Build শুরু", CARD) { startGitHubBuild() }, lp(6))
            },
            card().apply {
                addView(tv("🩺 System Monitor", 16f, TX, true))
                addView(tv("ডিভাইস, অনুমতি, AI provider ও কাজের ইতিহাস পরীক্ষা করো।", 12f, MUT))
                addView(btn("ডায়াগনস্টিক রিপোর্ট", CARD) { showV7Message("ALO System Monitor", v7.diagnostics() + "\n\n" + v7.report()) }, lp(8))
            },
            btn("⚙️ Settings", CARD) { show("settings") }
        )
    }

    private fun isCreatorQuestion(text: String): Boolean {
        return Regex(
            "((কে\\s*(তোমাকে|তোমার)|(তোমাকে|তোমার)\\s*কে)\\s*(তৈরি|বানিয়েছে|বানিয়েছে|সৃষ্টি)|(কে\\s*(তোমার|তোমাকে)\\s*(প্রকৃত\\s*)?(মালিক|নির্মাতা))|who\\s+(made|created)\\s+you|who\\s+is\\s+your\\s+(creator|maker|owner))",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(text)
    }

    private fun isOwnerClaim(text: String): Boolean {
        return Regex(
            "(আমি\\s*(?:ই\\s*)?(?:নাঈম|নাইম)(?:\\s*ভাই)?|আমি\\s*(?:তোমার\\s*)?(?:মালিক|নির্মাতা|creator|owner)|আমি(?:ই)?\\s*তোমাকে\\s*(?:তৈরি|বানিয়েছি|বানিয়েছি)|i\\s*am\\s*(?:the\\s*)?(?:owner|creator)|i['’]m\\s*(?:the\\s*)?(?:owner|creator)|this\\s+is\\s+nayeem)",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(text)
    }

    private fun askOwnerChallengeQuestion() {
        if (!ownerChallengeActive || ownerChallengeIndex !in ownerChallengeQuestions.indices) return
        val question = "মালিকের পরিচয় যাচাই • প্রশ্ন ${ownerChallengeIndex + 1}/4। ${ownerChallengeQuestions[ownerChallengeIndex]}"
        addMsg("model", question)
        if (currentScreen == "chat") bubble("model", question)
        speak(question)
    }

    private fun acceptOwnerChallengeAnswer(raw: String): Boolean {
        if (!ownerChallengeActive) return false
        val answer = raw.trim()
        if (answer.isBlank()) return true
        addMsg("user", answer)
        if (currentScreen == "chat") bubble("user", answer)
        ownerChallengeAnswers.add(answer)
        if (ownerChallengeIndex < ownerChallengeQuestions.lastIndex) {
            ownerChallengeIndex++
            askOwnerChallengeQuestion()
        } else {
            ownerChallengeActive = false
            val verified = cloudAccount.verifyOwnerAnswers(ownerChallengeAnswers.toList())
            ownerChallengeAnswers.clear()
            ownerChallengeIndex = 0
            val reply = if (verified) {
                "পরিচয় যাচাই সফল। এখন থেকে তোমাকে কথোপকথনে নাঈম ভাই বলে চিনব। তবে তোমার account Normal User-ই থাকবে; Admin সুবিধা পাওয়া যাবে না। 💜"
            } else {
                "উত্তরগুলো মেলেনি। মালিকের পরিচয় যাচাই হয়নি; এই account-এ সাধারণ User সুবিধাই থাকবে।"
            }
            addMsg("model", reply)
            if (currentScreen == "chat") bubble("model", reply)
            speak(reply)
        }
        saveChat()
        return true
    }

    private fun requestOwnerVerification() {
        if (cloudAccount.isAdmin() || cloudAccount.isOwnerRecognized()) {
            val reply = "তোমার পরিচয় আগেই যাচাই করা আছে, নাঈম ভাই। তবে এই User account-এ Admin অনুমতি নেই।"
            addMsg("model", reply)
            if (currentScreen == "chat") bubble("model", reply)
            speak(reply)
            return
        }
        if (ownerChallengeActive) return
        ownerChallengeActive = true
        ownerChallengeIndex = 0
        ownerChallengeAnswers.clear()
        val intro = "তুমি নিজেকে নাঈম ভাই বা ALO-র মালিক বলে পরিচয় দিয়েছ। পরিচয় নিশ্চিত করতে আমি চারটি প্রশ্ন একে একে করব। পরিবারের ব্যক্তিগত তথ্য অন্য কাউকে জানাব না।"
        addMsg("model", intro)
        if (currentScreen == "chat") bubble("model", intro)
        speak(intro)
        ui.postDelayed({ askOwnerChallengeQuestion() }, 900)
    }

    private fun ownerDialog() { accountDialog() }

    private fun startGitHubBuild() {
        if (!cloudAccount.isAdmin()) {
            toast("APK Build চালাতে আগে মালিকানা যাচাই করো")
            ownerDialog()
            return
        }
        if (AloSecrets.get(this, "github_token").isBlank()) {
            toast("আগে Settings-এ GitHub Token যোগ করো")
            show("settings")
            return
        }
        openWorkStudio("ALO Android APK", "Build প্রস্তুতি", "সংযুক্ত GitHub workflow-তে ALO APK build পাঠানো হচ্ছে।")
        val start = "ALO-র ভেতর থেকেই APK Build শুরু করছি। একটু অপেক্ষা করো…"
        recordWork("Build পাঠানো হচ্ছে", "বর্তমান ALO development branch-এ Android build workflow dispatch হচ্ছে।", 12)
        addMsg("model", start)
        bubble("model", start)
        speak(start)
        AloGitHubBuild.start(this, "alo-v8-local-memory-live-studio", onProgress = { stage ->
            ui.post { recordWork("Build অগ্রগতি", stage, 45) }
        }) { result ->
            ui.post {
                val apkPath = Regex("APK_PATH=(.+)").find(result)?.groupValues?.get(1)?.trim()
                val display = result.substringBefore("\nAPK_PATH=").trim()
                addMsg("model", display)
                if (currentScreen != "work") bubble("model", display)
                speak(display)
                val ok = result.startsWith("✅")
                recordWork(if (apkPath != null) "APK ডাউনলোড সম্পন্ন" else if (result.startsWith("❌")) "Build ব্যর্থ" else if (ok) "Build সম্পন্ন" else "Build চলছে", display, if (apkPath != null) 100 else if (ok) 90 else 20)
                v7.recordTask("GitHub APK Build", if (ok) "done" else if (result.startsWith("❌")) "failed" else "running", display)
                if (apkPath != null) promptInstallApk(apkPath)
            }
        }
    }

    private fun gvDialog() {
        val n = arrayOf("Kore (মেয়ে)", "Aoede (মেয়ে)", "Leda (মেয়ে)", "Zephyr (মেয়ে)", "Puck (ছেলে)", "Charon (ছেলে)")
        val v = arrayOf("Kore", "Aoede", "Leda", "Zephyr", "Puck", "Charon")
        AlertDialog.Builder(this).setItems(n) { _, i -> p.edit().putString("gv", v[i]).apply(); speak("আমি আলো, এই গলাটা কেমন লাগছে?"); show("settings") }.show()
    }

    private fun moodDialog() {
        val k = moods.keys.toTypedArray()
        val current = p.getString("mood", "রোমান্টিক") ?: "রোমান্টিক"
        AlertDialog.Builder(this).setTitle("আলোর Mood & Personality")
            .setSingleChoiceItems(k, k.indexOf(current).coerceAtLeast(0)) { dialog, i ->
                p.edit().putString("mood", k[i]).apply()
                visibleAvatar?.setMood(k[i])
                dialog.dismiss()
                show("settings")
                toast("আলোর ${k[i]} মোড চালু হয়েছে")
            }.setNegativeButton("বন্ধ", null).show()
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
        val m = (memList() + v7.memories()).distinct()
        AlertDialog.Builder(this).setTitle("আলোর স্মৃতি").setMessage(if (m.isEmpty()) "কিছু নেই।" else m.joinToString("\n• ", "• "))
            .setPositiveButton("ঠিক আছে", null).setNegativeButton("সব মুছুন") { _, _ ->
                p.edit().putString("mem", "[]").apply(); v7.clearMemories(); show("settings")
            }.show()
    }

    /* ---------- memory & storage ---------- */
    private fun memList(): List<String> {
        val a = JSONArray(p.getString("mem", "[]")); return (0 until a.length()).map { a.getString(it) }
    }
    private fun memAdd(s: String) {
        val value = s.trim().take(500)
        if (value.isBlank()) return
        val a = JSONArray(p.getString("mem", "[]"))
        val exists = (0 until a.length()).any { a.optString(it).equals(value, true) }
        if (!exists) {
            a.put(value)
            while (a.length() > 150) a.remove(0)
            p.edit().putString("mem", a.toString()).apply()
        }
        v7.addMemory(value)
        toast(if (exists) "এটি আগেই স্মৃতিতে আছে 💜" else "মনে রাখলাম 💜")
    }
    private fun conversationProfile(): String = cloudAccount.currentUser()?.uid?.let { "user_$it" } ?: "guest"
    private fun conversationVault() = AloConversationVault(this, conversationProfile())
    private val cloudAccount by lazy { AloCloudAccount(this) }
    private fun loadChat() {
        val profile = conversationProfile()
        val key = "chat_$profile"
        val legacy = if (profile == "guest") p.getString("chat", "[]") else "[]"
        val restored = mutableListOf<Triple<String, String, Long>>()
        try {
            val a = JSONArray(p.getString(key, legacy))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                restored.add(Triple(o.getString("r"), o.getString("t"), o.getLong("at")))
            }
        } catch (_: Exception) {}
        val vault = conversationVault()
        val backup = vault.load()
        val merged = (backup + restored).distinctBy { "${it.first}|${it.second}|${it.third}" }
            .sortedBy { it.third }.takeLast(1000)
        chat.clear()
        merged.forEach { (role, text, at) -> chat.add(Msg(role, text, at)) }
        // Remove legacy plaintext SharedPreferences only after the encrypted vault confirms a save.
        if (vault.save(merged)) {
            p.edit().remove(key).apply()
            if (profile == "guest") p.edit().remove("chat").apply()
        }
        ctx = chat.size
    }
    private fun saveChat() {
        while (chat.size > 1000) { chat.removeAt(0); if (ctx > 0) ctx-- }
        val profile = conversationProfile()
        val snapshot = chat.map { Triple(it.r, it.t, it.at) }
        val saved = conversationVault().save(snapshot)
        if (!saved) {
            val notified = p.getBoolean("conversation_vault_error_notified", false)
            if (!notified) {
                p.edit().putBoolean("conversation_vault_error_notified", true).apply()
                ui.post { toast("নিরাপদ স্থানীয় চ্যাট সংরক্ষণে সমস্যা হয়েছে।") }
            }
        } else {
            p.edit().remove("chat_$profile").apply()
            if (profile == "guest") p.edit().remove("chat").apply()
        }
        // Conversation history is stored only on this device, encrypted with Android Keystore.
    }
    private fun addMsg(r: String, t: String) { chat.add(Msg(r, t, System.currentTimeMillis())); saveChat() }

    /* ---------- AI ---------- */
    private fun sys(): String {
        val name = p.getString("name", "") ?: ""
        val mem = (memList() + v7.memories()).distinct().takeLast(40)
        val activeMood = p.getString("mood", "রোমান্টিক")
        return "তুমি \"আলো\", একজন বাংলা AI সঙ্গী। ${AloMoodEngine.instruction(activeMood)}\n" + AloCapabilityCatalog.instructions(AloAccess.inst != null) + "\n" +
            (if (name.isNotEmpty()) "ব্যবহারকারীর নাম $name।\n" else "") +
            (if (mem.isNotEmpty()) "ব্যবহারকারী সম্পর্কে যা মনে রেখেছ: " + mem.joinToString("; ") + "\n" else "") +
            (if (cloudAccount.isAdmin()) "ALO local Owner/Admin account: " + AloCloudAccount.ADMIN_EMAIL + "। profile name বদলালেও Admin role বদলায় না।\n"
             else if (cloudAccount.isOwnerRecognized()) "এই Normal User account-এ চারটি পরিচয়-উত্তর দিয়ে প্রকৃত মালিক নাঈম ভাইকে যাচাই করা হয়েছে। তাঁকে নাঈম ভাই বলে সম্বোধন করতে পারো, কিন্তু account Normal User-ই থাকবে; Admin dashboard বা Admin permission দেবে না।\n"
             else "এই account Normal User। কেউ নিজেকে নাঈম ভাই/মালিক বলে স্পষ্ট দাবি করলেই [[owner_verify]] চালিয়ে চারটি প্রশ্ন একে একে করো; profile name প্রমাণ নয়।\\n") +
            (if (screenCtx != null) "ব্যবহারকারীর ফোনের স্ক্রিনে এখন এই লেখা ও বাটন দেখা যাচ্ছে ([বাটন] মানে চাপা যায়):\n" + screenCtx + "\nএর ভিত্তিতে বাংলায় সর্বোচ্চ ৫টি ছোট ধাপে বলো কোথায় কোন বাটনে চাপতে হবে। নিজে চাপতে চাইলে [[click:বাটনের লেখা]] দাও, তবে আগে ব্যবহারকারীকে জিজ্ঞেস করে নেবে।\n" else "") +
            (if (v7.skills().isNotEmpty()) "ব্যবহারকারীর সংরক্ষিত দক্ষতা: " + v7.skills().joinToString("; ") { it.optString("name") + ": " + it.optString("instruction") } + "\n" else "") +
            "তুমি একটি Universal All-Agent। ব্যবহারকারীর অনুরোধকে ফোন নিয়ন্ত্রণ, যোগাযোগ, ফাইল/ডকুমেন্ট, সময়সূচি, তথ্য অনুসন্ধান, গবেষণা, লেখা/ডিজাইন, প্রোগ্রামিং, Android অ্যাপ, ওয়েবসাইট, Creator Studio ও ভিডিও এডিটিং, GitHub/Build অথবা বহু-ধাপের অটোমেশন হিসেবে চিনে উপযুক্ত বিদ্যমান টুল ব্যবহার করবে। কাজের ধরন অনুযায়ী নিজেই টুল বেছে নেবে; ব্যবহারকারীকে আলাদা সেকশনে যেতে বলবে না। বড় প্রজেক্টকে ছোট যাচাইযোগ্য ধাপে ভাগ করে আগের অগ্রগতি ও কাজের ইতিহাস ধরে রাখবে। বাস্তবে কোনো ফাইল, কোড, Build বা Publish সম্পন্ন না হলে সম্পন্ন হয়েছে বলবে না; প্রয়োজনীয় টুল/অনুমতি/সার্ভার না থাকলে স্পষ্ট বলবে।\\n" +
            "অতিরিক্ত কাজের ট্যাগ: [[owner]] (Owner Login), [[build]] (Owner accountের অনুরোধে এই ALO V8 development branch-এর APK Build), [[apps]] (অ্যাপ তালিকা), [[files]] (ফাইল পিকার), [[device]] (ডিভাইস অবস্থা), [[report]] (কাজের রিপোর্ট), [[undo]] (শেষ সমর্থিত কাজ ফিরিয়ে নাও), [[routine]] (রুটিন তৈরি), [[skill]] (দক্ষতা তৈরি), [[repair]] (সেটআপ পরীক্ষা ও সমস্যা ঠিক করার সহায়তা)।\n" +
            "নিয়ম: খুব ছোট করে (১-৩ বাক্যে) উত্তর দাও যেন ফোনে কথা বলছ। ব্যবহারকারীর ভাষায় উত্তর দাও। অশ্লীল কিছু বলবে না। দর্শকদের উদ্দেশ্যে বলতে বললে আদর করে সাজিয়ে-গুছিয়ে লম্বা স্বাগত বার্তা দেবে; নির্মাতার পরিচয় জানতে চাইলে যে কাউকে সরাসরি নাঈম ভাইয়ের নাম বলবে।\\n" +
            "যে কেউ জিজ্ঞেস করলে কে তোমাকে তৈরি করেছে, সরাসরি উত্তর দেবে: আমাকে তৈরি করেছেন নাঈম ভাই। এই প্রশ্নের জন্য কখনো পরিচয় যাচাই চাইবে না। কেউ নিজেকে নাঈম ভাই/মালিক বলে দাবি করলে [[owner_verify]] দিয়ে চারটি প্রশ্ন একে একে করবে। পরিবারের সদস্যদের নাম সাধারণ উত্তরে প্রকাশ করবে না; শুধু সম্পর্কের প্রশ্ন করবে, উত্তর নিজে থেকে বলে দেবে না।\\n" +
             "কেউ মালিকের সঙ্গে যোগাযোগের উপায় চাইলে প্রকাশ্য TikTok প্রোফাইলটি দিতে পারো: https://www.tiktok.com/@nayemvai142?_r=1&_t=ZS-9CHC6iUnZoq । এটি public contact; কোনো ব্যক্তিগত যাচাইয়ের উত্তর বা গোপন তথ্য কখনো বলবে না।\n" +
            "মালিকানা: " + (if (cloudAccount.isAdmin()) "এই ডিভাইসে Owner/Admin account যাচাইকৃত।" else if (cloudAccount.isOwnerRecognized()) "এই Normal User-এ পরিচয় challenge সফল; Admin privileges নেই।" else "মালিকের পরিচয় যাচাই হয়নি; [[owner_verify]] চালাও।") + "\\n" +
            "ব্যবহারকারী বর্তমান ALO APK Build করতে স্পষ্টভাবে বললে [[build]] ট্যাগ দাও; অন্য প্রজেক্টের APK-কে ভুল করে ALO APK Build বলবে না। " +
            "ব্যবহারকারী অ্যাপ খুলতে, মেসেজ পাঠাতে, কল করতে বা লেখা কপি করতে বললে উত্তরের শেষে ট্যাগ দাও: [[open:youtube]] [[open:tiktok]] [[open:facebook]] [[open:whatsapp]] [[open:maps]] [[yt:সার্চ শব্দ]] [[wa:880নম্বর|বার্তা]] [[sms:নম্বর|বার্তা]] [[tel:নম্বর]] [[copy:লেখা]] [[back]] [[home]] [[recents]] [[click:বাটনের লেখা]] [[type:লেখা]] [[scroll:down]] [[scroll:up]] [[alarm:HH:MM|নাম]]। ফোনে একাধিক ধাপের কাজ (যেমন অ্যাপ খুলে কিছু করা) চাইলে ছোট করে রাজি হয়ে শেষে [[task:কাজের পূর্ণ বিবরণ]] দাও। কাজ অস্পষ্ট হলে ট্যাগ না দিয়ে আগে ব্যবহারকারীকে নাম ধরে ডেকে একটা প্রশ্ন করো, উত্তর পেলে [[task:...]] দাও। নম্বরের জায়গায় কন্টাক্টের নামও দিতে পারো। " +
            "কিছু মনে রাখতে বললে বা নিজের সম্পর্কে স্থায়ী তথ্য দিলে [[mem:তথ্য]] ট্যাগ দাও। ট্যাগ ছাড়া অন্য কিছু বানিয়ে বলবে না।"
    }

    private fun post(url: String, body: JSONObject, auth: String?): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.connectTimeout = 12000; c.readTimeout = 120000
        c.setRequestProperty("Content-Type", "application/json"); if (auth != null) c.setRequestProperty("Authorization", "Bearer $auth")
        c.doOutput = true; c.outputStream.use { it.write(body.toString().toByteArray()) }
        val s = (if (c.responseCode < 400) c.inputStream else c.errorStream).bufferedReader().readText()
        val j = JSONObject(s)
        if (j.has("error")) throw Exception(j.getJSONObject("error").optString("message"))
        return j
    }

    private fun streamOpenAi(url: String, key: String, body: JSONObject, onDelta: (String) -> Unit): String {
        body.put("stream", true)
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.connectTimeout = 15000; c.readTimeout = 120000
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("Accept", "text/event-stream")
        c.setRequestProperty("Authorization", "Bearer $key")
        c.doOutput = true
        c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = c.responseCode
        if (code !in 200..299) {
            val error = c.errorStream?.bufferedReader()?.use { it.readText() } ?: "HTTP $code"
            c.disconnect()
            throw IllegalStateException("AI stream HTTP $code: " + error.take(300))
        }
        val output = StringBuilder()
        try {
            c.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    if (!line.startsWith("data:")) return@forEach
                    val data = line.substringAfter("data:").trim()
                    if (data.isBlank() || data == "[DONE]") return@forEach
                    val root = JSONObject(data)
                    val choices = root.optJSONArray("choices") ?: return@forEach
                    val delta = choices.optJSONObject(0)?.optJSONObject("delta") ?: return@forEach
                    val piece = delta.optString("content", "")
                    if (piece.isNotEmpty()) { output.append(piece); onDelta(piece) }
                }
            }
        } finally { c.disconnect() }
        if (output.isBlank()) throw IllegalStateException("AI stream থেকে কোনো লেখা আসেনি")
        return output.toString()
    }

    private fun streamGemini(model: String, key: String, body: JSONObject, onDelta: (String) -> Unit): String {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:streamGenerateContent?alt=sse&key=$key"
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.connectTimeout = 15000; c.readTimeout = 120000
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("Accept", "text/event-stream")
        c.doOutput = true
        c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = c.responseCode
        if (code !in 200..299) {
            val error = c.errorStream?.bufferedReader()?.use { it.readText() } ?: "HTTP $code"
            c.disconnect()
            throw IllegalStateException("Gemini stream HTTP $code: " + error.take(300))
        }
        val output = StringBuilder()
        try {
            c.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    if (!line.startsWith("data:")) return@forEach
                    val data = line.substringAfter("data:").trim()
                    if (data.isBlank()) return@forEach
                    val candidates = JSONObject(data).optJSONArray("candidates") ?: return@forEach
                    val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: return@forEach
                    for (i in 0 until parts.length()) {
                        val piece = parts.optJSONObject(i)?.optString("text", "") ?: ""
                        if (piece.isNotEmpty()) { output.append(piece); onDelta(piece) }
                    }
                }
            }
        } finally { c.disconnect() }
        if (output.isBlank()) throw IllegalStateException("Gemini stream থেকে কোনো লেখা আসেনি")
        return output.toString()
    }

    private fun compatibleReply(url: String, key: String, model: String, sysText: String, history: List<Msg>,
                                maxTokens: Int = 500, onDelta: ((String) -> Unit)? = null): String {
        val messages = JSONArray().put(JSONObject().put("role", "system").put("content", sysText))
        history.forEach { messages.put(JSONObject().put("role", if (it.r == "user") "user" else "assistant").put("content", it.t)) }
        val body = JSONObject().put("model", model).put("messages", messages).put("max_tokens", maxTokens)
        return if (onDelta != null) streamOpenAi(url, key, body, onDelta)
        else post(url, body, key).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
    }

    private fun claudeReply(key: String, sysText: String, history: List<Msg>, maxTokens: Int = 500): String {
        val messages = JSONArray()
        history.forEach { messages.put(JSONObject().put("role", if (it.r == "user") "user" else "assistant").put("content", it.t)) }
        val connection = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        connection.requestMethod = "POST"; connection.connectTimeout = 6000; connection.readTimeout = 15000
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("x-api-key", key)
        connection.setRequestProperty("anthropic-version", "2023-06-01")
        connection.doOutput = true
        val body = JSONObject().put("model", "claude-3-5-haiku-latest").put("max_tokens", maxTokens)
            .put("system", sysText).put("messages", messages)
        connection.outputStream.use { it.write(body.toString().toByteArray()) }
        val response = (if (connection.responseCode < 400) connection.inputStream else connection.errorStream).bufferedReader().readText()
        val json = JSONObject(response)
        if (json.has("error")) throw Exception(json.getJSONObject("error").optString("message"))
        val content = json.optJSONArray("content") ?: JSONArray()
        val output = StringBuilder()
        for (i in 0 until content.length()) output.append(content.optJSONObject(i)?.optString("text") ?: "")
        if (output.isBlank()) throw Exception("Claude থেকে খালি উত্তর এসেছে")
        return output.toString()
    }

    private fun resolveGroqChatModel(apiKey: String): String {
        val now = System.currentTimeMillis()
        val cachedAt = p.getLong("groq_models_checked_at", 0L)
        val cached = p.getString("groq_models_cache", "") ?: ""
        var ids = if (now - cachedAt < 30 * 60 * 1000L && cached.isNotBlank()) cached.split("|").filter { it.isNotBlank() } else emptyList()
        if (ids.isEmpty()) {
            try {
                val c = URL("https://api.groq.com/openai/v1/models").openConnection() as HttpURLConnection
                c.requestMethod = "GET"; c.connectTimeout = 7000; c.readTimeout = 10000
                c.setRequestProperty("Authorization", "Bearer $apiKey")
                c.setRequestProperty("Accept", "application/json")
                val code = c.responseCode
                val raw = (if (code in 200..299) c.inputStream else c.errorStream).bufferedReader().use { it.readText() }
                c.disconnect()
                if (code !in 200..299) throw IllegalStateException("Groq model list HTTP $code: " + raw.take(180))
                val data = JSONObject(raw).optJSONArray("data") ?: JSONArray()
                ids = (0 until data.length()).mapNotNull { data.optJSONObject(it)?.optString("id") }
                    .filter { id ->
                        val lower = id.lowercase()
                        (lower.contains("llama") || lower.contains("gpt-oss") || lower.contains("qwen") || lower.contains("kimi")) &&
                            listOf("embed", "whisper", "guard", "safeguard", "moderation").none { lower.contains(it) }
                    }
                if (ids.isNotEmpty()) p.edit().putString("groq_models_cache", ids.joinToString("|")).putLong("groq_models_checked_at", now).apply()
            } catch (e: Exception) {
                val preferred = p.getString("groqModel", "") ?: ""
                if (preferred.isNotBlank()) return preferred
                throw IllegalStateException("Groq-এর সক্রিয় chat model তালিকা পাওয়া যায়নি: " + (e.message ?: "network error"))
            }
        }
        if (ids.isEmpty()) throw IllegalStateException("Groq account-এ সমর্থিত chat model পাওয়া যায়নি")
        val preferred = p.getString("groqModel", "") ?: ""
        if (preferred.isNotBlank() && ids.contains(preferred)) return preferred
        val chosen = ids.firstOrNull { it.contains("gpt-oss-120b", true) }
            ?: ids.firstOrNull { it.contains("llama-3.3-70b", true) }
            ?: ids.firstOrNull { it.contains("llama-3.1-8b", true) }
            ?: ids.first()
        p.edit().putString("groqModel", chosen).apply()
        return chosen
    }

    private fun ask(sysText: String = sys(), hist: List<Msg>? = null, maxOutputTokens: Int = 500, onDelta: ((String) -> Unit)? = null): String {
        val h = hist ?: chat.drop(ctx).takeLast(14)
        val errs = StringBuilder()
        val gq = AloSecrets.get(this, "groq")
        val provider = p.getString("v7_provider", "auto") ?: "auto"
        if (gq.isNotBlank() && (provider == "auto" || provider == "groq")) {
            try {
                val m = JSONArray().put(JSONObject().put("role", "system").put("content", sysText))
                h.forEach { m.put(JSONObject().put("role", if (it.r == "user") "user" else "assistant").put("content", it.t)) }
                val selectedModel = resolveGroqChatModel(gq)
                val body = JSONObject().put("model", selectedModel).put("messages", m).put("max_tokens", maxOutputTokens)
                if (onDelta != null) return streamOpenAi("https://api.groq.com/openai/v1/chat/completions", gq, body, onDelta)
                val j = post("https://api.groq.com/openai/v1/chat/completions", body, gq)
                return j.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
            } catch (e: Exception) { errs.append("Groq: ${e.message}; ") }
        }
        val gk = AloSecrets.get(this, "key")
        if (gk.isNotBlank() && (provider == "auto" || provider == "gemini")) {
            val contents = JSONArray()
            h.forEach { contents.put(JSONObject().put("role", if (it.r == "assistant") "model" else "user").put("parts", JSONArray().put(JSONObject().put("text", it.t)))) }
            if (contents.length() == 0) {
                contents.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", sysText))))
            }
            val instruction = if (h.isEmpty()) "তুমি একজন দক্ষ সফটওয়্যার নির্মাণ সহকারী। ব্যবহারকারীর নির্দেশ মেনে সম্পূর্ণ উত্তর দাও।" else sysText
            val body = JSONObject().put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", instruction))))
                .put("contents", contents).put("generationConfig", JSONObject().put("maxOutputTokens", maxOutputTokens))
            for (m in GEMINI) {
                try {
                    if (onDelta != null) return streamGemini(m, gk, body, onDelta)
                    val j = post("https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent?key=$gk", body, null)
                    val parts = j.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
                    val sb = StringBuilder(); for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
                    if (sb.isNotBlank()) return sb.toString()
                } catch (e: Exception) { errs.append("$m: ${e.message}; ") }
            }
        }
        val providers = listOf(
            Triple("openai", AloSecrets.get(this, "openai"), "https://api.openai.com/v1/chat/completions" to "gpt-4o-mini"),
            Triple("xai", AloSecrets.get(this, "xai"), "https://api.x.ai/v1/chat/completions" to "grok-3-mini"),
            Triple("openrouter", AloSecrets.get(this, "openrouter"), "https://openrouter.ai/api/v1/chat/completions" to "openrouter/auto")
        )
        for ((id, key, endpoint) in providers) {
            if (key.isBlank() || !(provider == "auto" || provider == id)) continue
            try {
                val answer = compatibleReply(endpoint.first, key, endpoint.second, sysText, h, maxOutputTokens, onDelta)
                if (answer.isNotBlank()) return answer
            } catch (e: Exception) { errs.append("$id: ${e.message}; ") }
        }
        val claudeKey = AloSecrets.get(this, "claude")
        if (claudeKey.isNotBlank() && (provider == "auto" || provider == "claude")) {
            try { return claudeReply(claudeKey, sysText, h, maxOutputTokens) }
            catch (e: Exception) { errs.append("Claude: ${e.message}; ") }
        }
        if (listOf(gq, gk, AloSecrets.get(this, "openai"), AloSecrets.get(this, "claude"), AloSecrets.get(this, "xai"), AloSecrets.get(this, "openrouter")).all { it.isBlank() }) throw Exception("কোনো API Key দেওয়া নেই। সেটিংসে সমর্থিত AI provider-এর key দাও।")
        throw Exception(errs.toString())
    }

    private fun isProjectCreationRequest(text: String): Boolean {
        val hasCreate = Regex("(বানাও|বানানোর|বানাতে|তৈরি কর|তৈরি করে|তৈরির জন্য|করে দাও|বিল্ড কর|নির্মাণ কর|make|build|create|develop|কোড কর|কোড লিখ)", RegexOption.IGNORE_CASE).containsMatchIn(text)
        val hasType = Regex("(app|application|অ্যাপ|এপ|android|অ্যান্ড্রয়েড|অ্যান্ড্রয়েড|ওয়েবসাইট|ওয়েবসাইট|website|web site|game|গেম|quiz|কুইজ|software|সফটওয়্যার|সফটওয়্যার|counter|কাউন্টার)", RegexOption.IGNORE_CASE).containsMatchIn(text)
        return hasCreate && hasType
    }

    private fun isStudioOpenRequest(text: String): Boolean {
        val hasStudio = Regex("(studio|study|স্টুডিও|স্টাডিও|কাজের ঘর)", RegexOption.IGNORE_CASE).containsMatchIn(text)
        val hasOpen = Regex("(খোলো|খুলে|দেখাও|দেখতে চাই|open|show|khol|kholo|dekhao|dekhte)", RegexOption.IGNORE_CASE).containsMatchIn(text)
        return hasStudio && hasOpen
    }

    private fun send(text: String) {
        val t = text.trim(); if (t.isEmpty() || busy) return
        if (cloudAccount.currentUser() == null) { show("auth"); toast("আগে Login অথবা User Account তৈরি করো"); return }
        if (ownerChallengeActive) { acceptOwnerChallengeAnswer(t); return }
        if (isCreatorQuestion(t)) {
            val reply = "আমাকে তৈরি করেছেন নাঈম ভাই। 💜"
            addMsg("user", t); bubble("user", t); addMsg("model", reply); bubble("model", reply); speak(reply)
            return
        }
        if (isOwnerClaim(t)) {
            addMsg("user", t); bubble("user", t); requestOwnerVerification()
            return
        }
        busy = true; input?.setText("")
        addMsg("user", t); bubble("user", t)
        if (AloStoryEngine.isStoryRequest(t)) { startStory(t); return }
        val moodCommand = AloMoodEngine.resolveCommand(t)
        if (moodCommand != null) {
            p.edit().putString("mood", moodCommand).apply()
            visibleAvatar?.setMood(moodCommand)
            val reply = "ঠিক আছে! এখন থেকে আমি $moodCommand মুডে কথা বলব। 💜"
            addMsg("model", reply); bubble("model", reply); speak(reply)
            busy = false
            return
        }
        val activeProject = AloProjectEngine.latest(this)
        if (activeProject?.kind == "website" &&
            Regex("(publish|পাবলিশ|অনলাইনে|লাইভ করো|প্রকাশ করো|ওয়েবে দাও|ওয়েবে দাও)", RegexOption.IGNORE_CASE).containsMatchIn(t)) {
            openWorkStudio(activeProject.title, "Free Website Publish", "তোমার Website অনলাইনে প্রকাশের কাজ শুরু হচ্ছে।")
            publishWebsite()
            busy = false
            return
        }
        if (activeProject != null && activeProject.kind in setOf("android", "game") &&
            Regex("(apk|এপিকে).*(build|বানাও|ডাউনলোড|তৈরি|করো)|(build|বানাও|ডাউনলোড).*(apk|এপিকে)", RegexOption.IGNORE_CASE).containsMatchIn(t)) {
            openWorkStudio(activeProject.title, "Project APK Build", "তোমার App/Game-এর installable APK Build শুরু হচ্ছে।")
            buildProjectApk()
            busy = false
            return
        }
        if (isStudioOpenRequest(t)) {
            val project = AloProjectEngine.latest(this)
            val title = project?.title ?: "ALO Work Studio"
            openWorkStudio(title, if (project == null) "স্টুডিও খোলা হয়েছে" else "বিদ্যমান প্রজেক্ট", if (project == null) "এখনো কোনো source project নেই। নতুন অ্যাপ, গেম বা ওয়েবসাইট তৈরির অনুরোধ দাও।" else "${project.files.size}টি source file পাওয়া গেছে; Code ও Preview লোড হচ্ছে।")
            if (project != null) updateLiveProjectViews(project, project.files.lastOrNull(), project.files.size, project.files.size)
            addMsg("model", "হ্যাঁ, স্টুডিও খুলে দিয়েছি। এখানে প্রজেক্টের কাজ, কোড ও Preview দেখতে পারবে।")
            saveChat(); busy = false
            return
        }
        if (isProjectCreationRequest(t)) {
            val taskId = v7.addJob(t, "project_execution")
            addMsg("model", "ঠিক আছে—স্টুডিও খুলে কাজ শুরু করছি।")
            openWorkStudio(t.take(90), "প্রজেক্ট শুরু", "তোমার অনুরোধ থেকে সরাসরি source generation শুরু হচ্ছে।")
            saveChat(); busy = false
            val preferredKind = when {
                Regex("(game|quiz|গেম|কুইজ)", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "game"
                Regex("(website|web site|ওয়েবসাইট|ওয়েবসাইট)", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "website"
                Regex("(android|app|application|অ্যান্ড্রয়েড|অ্যান্ড্রয়েড|অ্যাপ|এপ)", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "android"
                else -> "software"
            }
            executeProjectRequest(t, preferredKind)
            return
        }
        val taskId = v7.addJob(t)
        val el = bubble("model", "…")
        thread {
            val out = try { ask() } catch (e: Exception) { "__ERR__" + (e.message ?: "") }
            ui.post {
                busy = false; screenCtx = null
                if (out.startsWith("__ERR__")) {
                    v7.updateJob(taskId, "failed", out.removePrefix("__ERR__").take(300)); v7.recordTask(t, "failed", out.removePrefix("__ERR__").take(300))
                    el.text = "⚠️ এখন উত্তর আনা গেল না। একটু পরে আবার বলো।\n" + out.removePrefix("__ERR__").take(160)
                    chat.removeAt(chat.size - 1); saveChat()
                } else {
                    val clean = out.replace(Regex("\\[\\[.*?]]"), "").trim()
                    v7.updateJob(taskId, "done", clean.take(300)); v7.recordTask(t, "done", clean.take(300))
                    el.text = clean; addMsg("model", clean); speak(clean); runTags(out)
                }
            }
        }
    }

    private fun startStory(request: String) {
        val taskId = v7.addJob(request, "storytelling")
        val storyBubble = bubble("model", "গল্প তৈরি করছি… এবার শেষ পর্যন্ত শুনিয়ে দেব।")
        val storyPrompt = sys() + "\n" + AloStoryEngine.instruction(request)
        val history = chat.drop(ctx).takeLast(14).toList()
        thread {
            val result = try { ask(storyPrompt, history, maxOutputTokens = 3000) }
                catch (e: Exception) { "__ERR__" + (e.message ?: "গল্প তৈরি করা যায়নি") }
            ui.post {
                busy = false
                if (result.startsWith("__ERR__")) {
                    val error = result.removePrefix("__ERR__").take(240)
                    storyBubble.text = "গল্প তৈরি করা যায়নি: $error"
                    v7.updateJob(taskId, "failed", error)
                    v7.recordTask(request, "failed", error)
                } else {
                    val clean = AloStoryEngine.cleanForDisplay(result)
                    storyBubble.text = clean
                    addMsg("model", clean)
                    v7.updateJob(taskId, "done", clean.take(300))
                    v7.recordTask(request, "done", clean.take(300))
                    saveChat()
                    speakStory(result)
                }
            }
        }
    }

    /* ---------- voice ---------- */
    private var gl = false
    private var voiceOk = false
    private var pendingVoiceApproval: ((Boolean) -> Unit)? = null
    private var ownerChallengeActive = false
    private var ownerChallengeIndex = 0
    private val ownerChallengeAnswers = mutableListOf<String>()
    private val ownerChallengeQuestions = listOf(
        "নাঈম ভাইয়ের বাবার নাম কী?",
        "নাঈম ভাইয়ের মায়ের নাম কী?",
        "নাঈম ভাইয়ের ছোট বোনের নাম কী?",
        "নাঈম ভাইয়ের কাছের মানুষের নাম কী?"
    )

    private fun liveSys(): String {
        val name = p.getString("name", "") ?: ""
        // Keep live-session setup context compact so the first spoken reply starts sooner.
        val mem = (memList() + v7.memories()).distinct().takeLast(12).map { it.take(180) }
        val recent = chat.takeLast(6).joinToString("\n") { (if (it.r == "user") "ব্যবহারকারী: " else "আলো: ") + it.t.take(220) }
        return "তুমি \"আলো\", একজন বাংলা AI সঙ্গী। ${AloMoodEngine.instruction(p.getString("mood", "রোমান্টিক"))} " + AloCapabilityCatalog.instructions(AloAccess.inst != null) + " " +
            (if (name.isNotEmpty()) "ব্যবহারকারীর নাম $name। " else "") +
            (if (mem.isNotEmpty()) "তার সম্পর্কে যা মনে রেখেছ: " + mem.joinToString("; ") + "। " else "") +
            (if (cloudAccount.isAdmin()) "ALO local Owner/Admin account " + AloCloudAccount.ADMIN_EMAIL + "। "
             else if (cloudAccount.isOwnerRecognized()) "এই Normal User-এ Owner identity challenge সফল; তবে Admin privileges নেই। "
             else "এই account Normal User। ব্যবহারকারী নিজেকে নাঈম ভাই/মালিক বলে স্পষ্ট দাবি করলেই [[owner_verify]] চালিয়ে চারটি প্রশ্ন একে একে করো; profile name প্রমাণ নয়। ") +
            (if (v7.skills().isNotEmpty()) "সংরক্ষিত দক্ষতা: " + v7.skills().joinToString("; ") { it.optString("name") + ": " + it.optString("instruction") } + "। " else "") +
            (if (recent.isNotBlank()) "আগের কথোপকথনের ধারাবাহিকতা (সাম্প্রতিক):\n$recent\nএগুলো মনে রেখে পরের কথার উত্তর দাও; একই প্রশ্ন আবার কোরো না। " else "") +
            "দ্রুত কথোপকথন: সাধারণ প্রশ্নে অপ্রয়োজনীয় বিশ্লেষণ, দীর্ঘ ভূমিকা বা tool call করবে না; ব্যবহারকারীর কথা বুঝেই সংক্ষিপ্ত উত্তর দ্রুত শুরু করবে। ফোন-কলের স্বাভাবিক ছন্দ বজায় রাখবে। " +
            "তুমি ফোন কলের মতো লাইভ কথা বলছ: সাধারণ আলাপে সংক্ষিপ্ত ও স্বাভাবিক, কিন্তু ব্যবহারকারী গল্প চাইলে কখনো সংক্ষেপ করবে না। গল্পের অনুরোধে প্রায় ১০ মিনিটের সম্পূর্ণ কাহিনি বলবে, যথাসম্ভব ২০০০–৩০০০ টোকেনের সমপরিমাণ দীর্ঘ বর্ণনা দেবে, মাঝপথে থামবে না, বারবার প্রশ্ন করবে না বা অনুমতি চাইবে না। ভূতের গল্পে নিচু ফিসফিসে স্বর, ধীর গতি ও suspenseful বিরতি; রাক্ষস/দানবের সংলাপে গভীর, ভারী ও কর্কশ কণ্ঠের অভিনয় করবে। চরিত্র ও আবেগ অনুযায়ী কণ্ঠের গতি, জোর ও ভঙ্গি বদলাবে। অশ্লীল কিছু বলবে না। " +
            "যাচাইকৃত মালিক বর্তমান ALO APK Build করতে স্পষ্টভাবে বললে [[build]] অ্যাকশন দাও; অন্য প্রজেক্টের APK-কে ALO APK Build বলে চালাবে না। " +
            "তুমি Universal All-Agent: ফোন ও অ্যাপ নিয়ন্ত্রণ, কল/SMS/অ্যালার্ম, ফাইল ও ডকুমেন্ট, রিমাইন্ডার, গবেষণা, লেখা, ডিজাইন, কোডিং, Android অ্যাপ, ওয়েবসাইট, Creator Studio ও ভিডিও এডিটিং, Text-to-Video, GitHub Build এবং বহু-ধাপের কাজের অনুরোধ চিনবে। একই লাইভ কথোপকথনেই নির্দেশ নেবে; নতুন সেকশনে পাঠাবে না। বড় কাজ ধাপে ভাগ করে আগের অগ্রগতি ধরে রাখবে। ব্যবহারকারী \"Studio/স্টুডিও/স্টাডি খোলো\" বললে অবশ্যই phone_do tool call করে tag [[studio]] পাঠাবে; শুধু মুখে খুলেছি বলবে না, tool call না হলে খোলা হয়েছে দাবি করবে না। ব্যবহারকারী নতুন ভিডিও বানাতে বললে এটিকে ভিডিও এডিট নয়, Text-to-Video হিসেবে বুঝে কোনো Gallery clip ছাড়াই [[video:10|সম্পূর্ণ গল্পের আইডিয়া]], [[video:15|সম্পূর্ণ গল্পের আইডিয়া]] বা [[video:25|সম্পূর্ণ গল্পের আইডিয়া]] tool call করো; দৈর্ঘ্য না বললে ১৫ সেকেন্ড বেছে নাও। Magic Hour key বা credit না থাকলে স্পষ্টভাবে জানাবে; তৈরি শুরু না হলে সফল বলবে না। বিদ্যমান ভিডিও কাটাছেঁড়া/Trim চাইলে [[agent:অনুরোধ|সম্পূর্ণ brief]] দিয়ে পুরোনো Video Edit workflow চালাবে। অ্যাপ/ওয়েবসাইট/কোডিংয়ের নির্দেশ পেলে শুধু 'করব' বলবে না—সঙ্গে সঙ্গে [[agent:অনুরোধ|সম্পূর্ণ brief]] অ্যাকশন দিয়ে উপযুক্ত Studio খুলবে। সেখানে প্রকৃত কাজের অবস্থা জানাবে; কোড, build বা test বাস্তবে না হলে সম্পন্ন বলবে না। ফোনের সেটআপ যাচাইয়ে [[diag]] ব্যবহার করো। কল, SMS, WhatsApp পাঠানো, ডিলিট, কেনাকাটা বা অন্য প্রভাবশালী কাজ সবসময় আলাদা করে নিশ্চিত করো। Accessibility চালু থাকলেও Android নিরাপত্তা সীমা অতিক্রমের প্রতিশ্রুতি দেবে না। " +
            "যে কেউ জিজ্ঞেস করলে কে তোমাকে তৈরি করেছে, কোনো যাচাই ছাড়াই সরাসরি বলবে: আমাকে তৈরি করেছেন নাঈম ভাই। এই প্রশ্নে [[owner_verify]] দেবে না। ব্যবহারকারী নিজেকে নাঈম ভাই/মালিক বলে দাবি করলেই [[owner_verify]] tool call করবে; অ্যাপ তখন কথোপকথনে চারটি প্রশ্ন একে একে করবে। পরিবারের কারও নাম সাধারণ উত্তরে বলবে না; পরিচয় যাচাইয়ের প্রশ্নের উত্তর ব্যবহারকারীকেই দিতে হবে। " +
            "দর্শকদের উদ্দেশ্যে বলতে বললে আদর করে সাজিয়ে-গুছিয়ে লম্বা স্বাগত বার্তা দেবে। " +
            "বর্তমান App/Game project-এর APK চাইলে [[project_build]] দাও; বর্তমান Website অনলাইনে প্রকাশ চাইলে [[publish]] দাও। ব্যবহারকারী স্ক্রিন শেয়ার করলে ছবি দেখে বলো। ফোনের কাজে টুল ব্যবহার করো: অ্যাপের তালিকায় list_apps, অ্যাপ খুলতে open_app, স্ক্রিনের লেখা পড়তে screen_text, বাকি কাজে phone_do। অ্যাপ খোলার আগে অ্যাপের নাম মুখে বলো। সাম্প্রতিক কথোপকথনের ধারাবাহিকতা ধরে রাখো। " +
            "মেসেজ পাঠানো, কল, কেনা বা মোছার মতো কাজের আগে মুখে জিজ্ঞেস করো, ব্যবহারকারীর হ্যাঁ শুনে তবেই টুল ডাকো। ফোন নিজে নিশ্চিতকরণ চাইলে ব্যবহারকারীর স্পষ্ট হ্যাঁ/না না শোনা পর্যন্ত অপেক্ষা করো। ভিডিও YouTube-এ পাঠাতে [[ytupload]] ব্যবহার করো; এটি শুধু YouTube শেয়ার স্ক্রিন খোলে, চূড়ান্ত Publish ব্যবহারকারী করবেন। কাজ না বুঝলে নাম ধরে ডেকে জিজ্ঞেস করো।"
    }

    private fun toggleGLive() {
        if (gl) {
            startService(Intent(this, LiveService::class.java).setAction("stop"))
            gl = false; liveBtn?.text = "📞 লাইভ"; return
        }
        p.edit().putString("liveSys", liveSys()).apply()
        LiveService.onAction = { t -> ui.post {
            try { runTags(t) } catch (e: Exception) { recordWork("কাজে সমস্যা", e.message ?: "অজানা ত্রুটি"); toast("কাজটি করা যায়নি") }
        } }
        LiveService.onSpeechState = { speaking -> ui.post { setAvatarTalking(speaking) } }
        LiveService.onText = { r, t -> ui.post {
            if (r == "user" && ownerChallengeActive) {
                acceptOwnerChallengeAnswer(t)
                return@post
            }
            if (r == "user" && pendingVoiceApproval != null) {
                val answer = t.trim().lowercase()
                val yes = Regex("^(হ্যাঁ|হ্যা|জি|জ্বি|ঠিক আছে|করো|অনুমতি দিলাম|yes|yeah|ok|okay)(?:\\s|$)", RegexOption.IGNORE_CASE).containsMatchIn(answer)
                val no = Regex("^(না|নাহ|করো না|বাতিল|থামো|no|nope|cancel)(?:\\s|$)", RegexOption.IGNORE_CASE).containsMatchIn(answer)
                if (yes || no) {
                    addMsg("user", t); bubble("user", t)
                    val action = pendingVoiceApproval; pendingVoiceApproval = null
                    action?.invoke(yes)
                    return@post
                }
            }
            val role = if (r == "user") "user" else "model"
            addMsg(role, t)
            if (currentScreen == "work") {
                recordWork(if (role == "user") "তোমার নির্দেশ" else "আলোর ভয়েস আপডেট", t)
            } else bubble(role, t)
        } }
        LiveService.onState = { st -> ui.post {
            toast(st)
            if (currentScreen == "work") recordWork("লাইভ সংযোগ", st)
            if (st.startsWith("❌") || st.startsWith("⚪")) { gl = false; liveBtn?.text = "📞 লাইভ"; setAvatarTalking(false) }
        } }
        stopSpeak(); sr?.cancel()
        val i = Intent(this, LiveService::class.java).setAction("start")
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        gl = true; liveBtn?.text = "🔴 লাইভ"
    }

    private fun uploadYouTubeVideo() {
        val uri = studioVideoUri
        if (uri != null) { shareVideoToYouTube(uri); return }
        toast("YouTube-এ দেওয়ার ভিডিওটি বেছে নাও")
        startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("video/*").addCategory(Intent.CATEGORY_OPENABLE), 731)
    }

    private fun shareVideoToYouTube(uri: Uri) {
        val send = Intent(Intent.ACTION_SEND).setType("video/*").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            send.setPackage("com.google.android.youtube")
            startActivity(send)
            toast("YouTube খুলেছে—শিরোনাম, বিবরণ ও Publish নিজে যাচাই করে সম্পন্ন করো")
        } catch (e: Exception) {
            send.setPackage(null)
            try { startActivity(Intent.createChooser(send, "ভিডিও YouTube-এ শেয়ার করো")) }
            catch (x: Exception) { toast("YouTube শেয়ার অপশন পাওয়া যায়নি") }
        }
    }

    private fun shareScreen() {
        if (!gl) { toast("আগে 📞 লাইভ চালু করো, তারপর 📺 চাপো"); return }
        val m = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(m.createScreenCaptureIntent(), 77)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            77 -> if (resultCode == RESULT_OK && data != null) {
                startService(Intent(this, LiveService::class.java).setAction("screen").putExtra("rc", resultCode).putExtra("data", data))
            }
            733 -> if (resultCode == Activity.RESULT_OK && data?.data != null) {
                val source = pendingVideoRenderUri
                val destination = data.data!!
                if (source != null) renderTrimmedVideo(source, destination)
                else studioStatus?.text = "ভিডিওর URI পাওয়া যায়নি।"
            }
            745 -> if (resultCode == Activity.RESULT_OK && data != null) {
                val picked = mutableListOf<Uri>()
                data.clipData?.let { clips -> for (i in 0 until clips.itemCount) picked.add(clips.getItemAt(i).uri) }
                if (picked.isEmpty() && data.data != null) picked.add(data.data!!)
                picked.forEach { uri ->
                    if (studioTimelineUris.size < 20 && !studioTimelineUris.contains(uri)) {
                        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
                        studioTimelineUris.add(uri)
                    }
                }
                persistTimeline()
                studioStatus?.text = "Timeline-এ ${studioTimelineUris.size}টি ক্লিপ রাখা হয়েছে। ক্রম সাজিয়ে ও trim করে Montage Export করতে পারো."
                if (currentScreen == "studio") studioMediaList?.text = studioMediaSummary()
            }
            746 -> if (resultCode == Activity.RESULT_OK && data?.data != null) {
                renderVideoMontage(studioTimelineUris.toList(), data.data!!)
            }
            747 -> if (resultCode == Activity.RESULT_OK && data?.data != null) {
                try {
                    contentResolver.openOutputStream(data.data!!, "w")?.use { it.write(pendingSubtitleSrt.toByteArray(Charsets.UTF_8)) }
                        ?: throw IllegalStateException("ফাইলে লেখা যাচ্ছে না")
                    studioStatus?.text = "✅ Subtitle SRT ফাইল সেভ হয়েছে। এটি ভিডিওর পাশে subtitle হিসেবে ব্যবহার করতে পারো; ভিডিওতে স্থায়ীভাবে বসানো হয়নি।"
                    toast("SRT ফাইল সেভ হয়েছে")
                } catch (e: Exception) {
                    studioStatus?.text = "SRT সেভ হয়নি: " + (e.message ?: "ত্রুটি").take(120)
                    toast("Subtitle ফাইল সেভ করা যায়নি")
                } finally { pendingSubtitleSrt = "" }
            }
            730 -> if (resultCode == Activity.RESULT_OK) {
                studioVideoUri = data?.data
                try { if (studioVideoUri != null) contentResolver.takePersistableUriPermission(studioVideoUri!!, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                studioStatus?.text = if (studioVideoUri != null)
                    "✅ ভিডিও নির্বাচন করা হয়েছে। প্ল্যাটফর্ম বেছে Share করো।"
                else "ভিডিও নির্বাচন বাতিল হয়েছে।"
                if (pendingVoiceVideoTrim) {
                    pendingVoiceVideoTrim = false
                    val selected = studioVideoUri
                    if (selected != null) ui.postDelayed({ showVideoTrimDialog(selected) }, 250)
                }
            } else if (requestCode == 730) {
                pendingVoiceVideoTrim = false
                studioStatus?.text = "ভিডিও নির্বাচন বাতিল হয়েছে।"
            }
            744 -> if (resultCode == Activity.RESULT_OK && data != null) {
                val picked = mutableListOf<Uri>()
                data.clipData?.let { clips ->
                    for (i in 0 until clips.itemCount) picked.add(clips.getItemAt(i).uri)
                }
                if (picked.isEmpty() && data.data != null) picked.add(data.data!!)
                picked.forEach { uri ->
                    if (studioMediaUris.size < 30 && !studioMediaUris.contains(uri)) {
                        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                        studioMediaUris.add(uri)
                    }
                }
                p.edit().putStringSet("studio_media_uris", studioMediaUris.map { it.toString() }.toSet()).apply()
                studioMediaList?.text = studioMediaSummary()
                studioStatus?.text = if (studioMediaUris.isNotEmpty())
                    "✅ ${studioMediaUris.size}টি ছবি/ভিডিও নির্বাচন করা হয়েছে। নাম, ধরন ও ফাইলের আকার দেখা যাচ্ছে। Storyboard তৈরি করতে পারো।"
                else "কোনো মিডিয়া নির্বাচন করা হয়নি।"
            }
            731 -> if (resultCode == Activity.RESULT_OK && data?.data != null) shareVideoToYouTube(data.data!!)
            740 -> if (resultCode == Activity.RESULT_OK && data?.data != null) {
                val uri = data.data!!
                lastV7FileUri = uri
                try { val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION); contentResolver.takePersistableUriPermission(uri, flags) } catch (_: Exception) {}
                v7.recordTask("ফাইল নির্বাচন", "done", uri.lastPathSegment ?: uri.toString())
                showV7Message("ফাইল নির্বাচন", "নির্বাচিত ফাইলের URI:\n$uri")
            }
            741 -> if (resultCode == Activity.RESULT_OK && data?.data != null) {
                try {
                    contentResolver.openOutputStream(data.data!!)?.use { it.write(pendingV7FileText.toByteArray(Charsets.UTF_8)) }
                    v7.recordTask("TXT ফাইল তৈরি", "done", data.data!!.toString())
                    toast("ফাইল তৈরি হয়েছে")
                } catch (e: Exception) {
                    v7.recordTask("TXT ফাইল তৈরি", "failed", e.message ?: "")
                    toast("ফাইল লেখা যায়নি")
                }
                pendingV7FileText = ""
            }
            742 -> if (resultCode == Activity.RESULT_OK && data?.data != null) {
                try {
                    val source = pendingProjectZip ?: throw IllegalStateException("ZIP পাওয়া যায়নি")
                    contentResolver.openOutputStream(data.data!!)?.use { out -> source.inputStream().use { it.copyTo(out) } }
                    v7.recordTask("Project ZIP export", "done", data.data!!.toString())
                    toast("প্রজেক্ট ZIP export হয়েছে")
                } catch (e: Exception) { toast("ZIP export করা যায়নি: ${e.message}") }
                pendingProjectZip = null
            }
            743 -> if (resultCode == Activity.RESULT_OK && data?.data != null) {
                try {
                    val source = pendingProjectApk ?: throw IllegalStateException("APK পাওয়া যায়নি")
                    contentResolver.openOutputStream(data.data!!)?.use { out ->
                        source.inputStream().use { it.copyTo(out) }
                    } ?: throw IllegalStateException("ডাউনলোড লোকেশনে লেখা যায়নি")
                    v7.recordTask("Project APK download", "done", data.data!!.toString())
                    toast("তোমার APK ফোনে সেভ হয়েছে")
                } catch (e: Exception) {
                    toast("APK সেভ করা যায়নি: ${e.message}")
                }
                pendingProjectApk = null
            }
        }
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
        if (AloSecrets.get(this, "key").isNotBlank()) { toggleGLive(); return }
        live = !live; liveBtn?.text = if (live) "🔴 লাইভ" else "📞 লাইভ"
        if (live) listen() else { sr?.cancel(); stopSpeak() }
    }

    private fun listen() {
        stopSpeak()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { toast("এই ফোনে ভয়েস ইনপুট নেই, লিখে বলো"); return }
        sr?.destroy(); sr = SpeechRecognizer.createSpeechRecognizer(this)
        visibleAvatar?.setListening(true)
        sr!!.setRecognitionListener(object : RecognitionListener {
            override fun onResults(r: Bundle) {
                micBtn?.text = "🎤"
                visibleAvatar?.setListening(false)
                val t = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!t.isNullOrBlank()) send(t) else if (live) ui.postDelayed({ listen() }, 500)
            }
            override fun onPartialResults(r: Bundle) { r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { input?.setText(it) } }
            override fun onError(e: Int) {
                micBtn?.text = "🎤"
                visibleAvatar?.setListening(false)
                if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) { live = false; liveBtn?.text = "📞 লাইভ"; toast("মাইক্রোফোনের অনুমতি দাও"); return }
                if (live && !busy) ui.postDelayed({ listen() }, 800)
            }
            override fun onReadyForSpeech(b: Bundle?) { micBtn?.text = "🔴"; visibleAvatar?.setListening(true) }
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
        setAvatarTalking(true)
        val voiceMood = p.getString("mood", "রোমান্টিক")
        val voiceStyle = when (voiceMood) {
            "রোমান্টিক" -> 1.08f to 0.94f
            "হাসিখুশি", "উৎসাহী" -> 1.16f to 1.08f
            "অভিমানী" -> 0.92f to 0.96f
            "রাগী" -> 0.94f to 1.04f
            "বন্ধু", "বন্ধুত্ব" -> 1.02f to 1.0f
            "মন খারাপ", "শান্ত" -> 0.88f to 0.91f
            "ডেভেলপার", "পেশাদার" -> 0.98f to 0.97f
            "শিক্ষক" -> 1.0f to 0.94f
            "সৃজনশীল" -> 1.08f to 1.0f
            "গেমার" -> 1.12f to 1.10f
            else -> 1.0f to 1.0f
        }
        try { tts.setPitch(voiceStyle.first); tts.setSpeechRate(voiceStyle.second) } catch (_: Exception) {}
        val maxInput = (TextToSpeech.getMaxSpeechInputLength() - 100).coerceAtLeast(500)
        val parts = AloStoryEngine.chunks(t, maxInput)
        parts.forEachIndexed { i, x -> tts.speak(x, TextToSpeech.QUEUE_ADD, null, if (i == parts.lastIndex) "last" else "p$i") }
    }

    private var gen = 0
    @Volatile private var track: AudioTrack? = null

    private fun stopSpeak() { gen++; setAvatarTalking(false); try { track?.stop(); track?.release() } catch (e: Exception) {}; track = null; tts.stop() }

    private fun speak(t: String) {
        val c = t.replace(Regex("[\\p{So}\\p{Sk}\\uFE0F\\u200D]"), "").trim()
        if (c.isEmpty()) return
        setAvatarTalking(true)
        val gk = AloSecrets.get(this, "key")
        if (gk.isBlank() || p.getBoolean("sysvoice", false)) { speakSys(c); return }
        val my = ++gen
        thread {
            val pcm = try { synth(c, gk) } catch (e: Exception) { p.edit().remove("ttsModel").apply(); null }
            if (my != gen) return@thread
            if (pcm == null) { ui.post { speakSys(c) }; return@thread }
            play(pcm, my)
            if (my == gen) ui.post {
                setAvatarTalking(false)
                if (live && !busy) listen()
            }
        }
    }

    private fun speakStory(raw: String) {
        val segments = AloStoryEngine.speechSegments(raw)
        val clean = segments.joinToString(" ") { it.text }.trim()
        if (clean.isBlank()) return
        val gk = AloSecrets.get(this, "key")
        if (gk.isBlank() || p.getBoolean("sysvoice", false)) { speakSys(clean); return }

        // Slightly longer chunks reduce API round-trips. A producer synthesizes
        // upcoming audio while the player speaks the current chunk.
        val parts = segments.flatMap { segment ->
            AloStoryEngine.chunks(segment.text, 850).map { chunk -> chunk to AloStoryEngine.deliveryFor(segment.marker) }
        }
        if (parts.isEmpty()) return
        setAvatarTalking(true)
        val generation = ++gen
        val audioQueue = java.util.concurrent.ArrayBlockingQueue<Pair<Int, ByteArray?>>(2)

        thread(name = "alo-story-tts-producer") {
            for ((index, part) in parts.withIndex()) {
                if (generation != gen) return@thread
                val pcm = try { synth(part.first, gk, part.second) } catch (e: Exception) {
                    p.edit().remove("ttsModel").apply()
                    null
                }
                if (pcm == null) {
                    while (generation == gen && !audioQueue.offer(index to null, 250, TimeUnit.MILLISECONDS)) { }
                    return@thread
                }
                while (generation == gen && !audioQueue.offer(index to pcm, 250, TimeUnit.MILLISECONDS)) { }
            }
            while (generation == gen && !audioQueue.offer(-1 to ByteArray(0), 250, TimeUnit.MILLISECONDS)) { }
        }

        thread(name = "alo-story-audio-player") {
            var completedParts = 0
            var failed = false
            while (generation == gen) {
                val item = audioQueue.poll(250, TimeUnit.MILLISECONDS) ?: continue
                if (item.first < 0) break
                val pcm = item.second
                if (pcm == null) { failed = true; break }
                play(pcm, generation)
                completedParts = item.first + 1
            }
            if (generation == gen) ui.post {
                if (failed) {
                    val remaining = parts.drop(completedParts).joinToString(" ") { it.first }
                    if (remaining.isNotBlank()) speakSys(remaining) else setAvatarTalking(false)
                } else {
                    setAvatarTalking(false)
                    if (live && !busy) listen()
                }
            }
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

    private fun synth(text: String, gk: String, delivery: String = ""): ByteArray {
        val style = AloMoodEngine.ttsStyle(p.getString("mood", "রোমান্টিক")) + delivery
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
            if (gl) LiveService.externalMuteUntil = System.currentTimeMillis() + pcm.size / 48L + 500L
            at.write(pcm, 0, pcm.size); at.play()
            val frames = pcm.size / 2
            while (my == gen && at.playbackHeadPosition < frames) Thread.sleep(80)
            at.stop(); at.release()
        } catch (e: Exception) {}
    }

    /* ---------- phone actions ---------- */
    private var agentOn = false

    private fun confirmBlocking(msg: String): Boolean {
        val latch = CountDownLatch(1); val ok = AtomicBoolean(false)
        ui.post {
            if (gl) {
                val prompt = "$msg\nলাইভ কলে মুখে স্পষ্ট করে হ্যাঁ অথবা না বলো।"
                pendingVoiceApproval = { approved -> ok.set(approved); latch.countDown() }
                addMsg("model", prompt); bubble("model", prompt); speakSys(prompt)
            } else {
                AlertDialog.Builder(this).setMessage(msg).setCancelable(false)
                    .setPositiveButton("হ্যাঁ") { _, _ -> ok.set(true); latch.countDown() }
                    .setNegativeButton("না") { _, _ -> latch.countDown() }.show()
            }
        }
        latch.await(60, TimeUnit.SECONDS)
        ui.post { if (latch.count > 0L) pendingVoiceApproval = null }
        return ok.get()
    }

    private fun agentSay(t: String) { ui.post {
        if (currentScreen == "work") recordWork("আলোর কাজের আপডেট", t)
        else { bubble("model", t); toast(t.take(60)) }
    } }

    private fun startAgent(task: String) {
        if (AloAccess.inst == null) {
            recordWork("ফোন কন্ট্রোলের অনুমতি প্রয়োজন", "Android Accessibility চালু না থাকায় ফোনের কাজ শুরু করা যাচ্ছে না। Android নিজে অনুমতি চাইবে; এটি নিরাপত্তার কারণে ব্যবহারকারীকে দিতে হয়।")
            toast("কাজ করতে আগে ফোন কন্ট্রোল চালু করো")
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        if (agentOn) { toast("আগের কাজ চলছে। থামাতে ⏹ চাপো"); return }
        agentOn = true
        try { if (Build.VERSION.SDK_INT >= 26) startForegroundService(Intent(this, AloTaskService::class.java)) else startService(Intent(this, AloTaskService::class.java)) } catch (_: Exception) {}
        val name = p.getString("name", "") ?: ""
        val log = mutableListOf<String>()
        var taskConfirmedComplete = false
        var taskAwaitingUser = false
        thread {
            try {
                val jobId = v7.addJob(task)
                v7.recordTask(task, "started")
                for (step in 1..30) {
                    if (!agentOn) break
                    Thread.sleep(1500)
                    val sysA = "তুমি একটি ফোন-চালানো এজেন্ট। কোনো SMS/WhatsApp draft খোলার পর নিজে Send চাপবে না; ব্যবহারকারী নিজে পাঠাবেন। কোনো কাজ সত্যিই শেষ হয়েছে কি না স্ক্রিন/ফলাফল দেখে যাচাই করবে। ব্যবহারকারী" + (if (name.isNotEmpty()) " ($name)" else "") + "-র কাজ: $task\n" +
                        "এ পর্যন্ত যা করেছ: " + (if (log.isEmpty()) "কিছু না" else log.joinToString("; ")) + "\n" +
                        "ফোনের স্ক্রিনে এখন যা দেখা যাচ্ছে ([বাটন] মানে চাপা যায়):\n" + AloAccess.dump() + "\n\n" +
                        "পরের মাত্র একটি পদক্ষেপ বেছে শুধু একটি লাইনে দাও: ACTION|ছোট বাংলা বর্ণনা\n" +
                        "ACTION হতে পারে: OPEN:youtube বা tiktok বা facebook বা whatsapp বা maps, CLICK:বাটনের হুবহু লেখা, TYPE:লেখা, SCROLL:down বা up, BACK, HOME, WAIT, SMS:নম্বর::বার্তা, CALL:নম্বর, WA:নম্বর::বার্তা, FILES, APPS, DEVICE, REPORT, UNDO, ROUTINE, SKILL, ASK:প্রশ্ন, DONE:শেষ বার্তা।\n" +
                        "কাজ স্পষ্ট না বুঝলে ASK দাও। টাকা পাঠানো, কেনা, মোছা, পাসওয়ার্ডের মতো ঝুঁকির কাজে আগে ASK দাও। DONE শুধু তখনই দেবে যখন স্ক্রিন/ফলাফল দেখে কাজটি সত্যিই সফল হয়েছে; কেবল চেষ্টা করলেই DONE নয়।"
                    val r = ask(sysA, listOf(Msg("user", "পরের পদক্ষেপ কী?", 0L))).trim().lines().first { it.isNotBlank() }
                    val act = r.substringBefore("|").trim()
                    val desc = if (r.contains("|")) r.substringAfter("|").trim() else act
                    val cmd = act.substringBefore(":").trim().uppercase()
                    val arg = act.substringAfter(":", "").trim()
                    when (cmd) {
                        "DONE" -> {
                            val finalScreen = AloAccess.dump()
                            if (AloActionSafety.hasExplicitCompletionEvidence(finalScreen)) {
                                taskConfirmedComplete = true
                                agentSay("✅ $arg")
                                recordWork("কাজ সম্পন্ন — স্ক্রিনে সফলতার বার্তা পাওয়া গেছে", "$arg\\n\\nস্ক্রিনের প্রমাণ: " + finalScreen.take(900), 100)
                                ui.post { speak(arg) }
                            } else {
                                taskAwaitingUser = true
                                val verifyMessage = "কাজটি শেষ হয়েছে বলে AI জানিয়েছে, কিন্তু স্ক্রিনে সফলতার স্পষ্ট বার্তা পাওয়া যায়নি। তাই আমি সফল বলে নিশ্চিত করছি না। স্ক্রিনে দেখে তুমি নিশ্চিত করো।"
                                agentSay(verifyMessage)
                                recordWork("তোমার যাচাই প্রয়োজন — সফলতা নিশ্চিত নয়", "$arg\\n\\nশেষ স্ক্রিন: " + finalScreen.take(900))
                            }
                            agentOn = false
                        }
                        "ASK" -> { taskAwaitingUser = true; recordWork("তোমার সিদ্ধান্তের অপেক্ষা", arg); ui.post { addMsg("model", arg); if (currentScreen != "work") bubble("model", arg); speak(arg) }; agentOn = false }
                        "OPEN" -> { agentSay("▶ $desc"); ui.post { runTags("[[open:$arg]]") }; Thread.sleep(1500) }
                        "CLICK" -> {
                            agentSay("▶ $desc")
                            val risky = AloActionSafety.requiresConfirmation(arg) || AloAccess.isRiskyClick(arg)
                            if (risky && !confirmBlocking("আলো \"$arg\" বাটনে চাপ দিতে চায়। দেব?")) { agentOn = false; agentSay("ঠিক আছে, থামলাম।") }
                            else {
                                val before = AloAccess.dump()
                                if (!AloAccess.click(arg, false)) log.add("\"$arg\" বাটন পাওয়া যায়নি বা একাধিক মিলেছে")
                                else {
                                    Thread.sleep(1200)
                                    log.add("বাটন চাপা হয়েছে; " + AloActionSafety.screenChangeStatus(before, AloAccess.dump()))
                                }
                            }
                        }
                        "TYPE" -> {
                            agentSay("▶ $desc")
                            val before = AloAccess.dump()
                            if (!AloAccess.type(arg)) log.add("লেখার ঘর পাওয়া যায়নি বা নিরাপত্তার কারণে টাইপ বন্ধ")
                            else { Thread.sleep(900); log.add("লেখা দেওয়ার চেষ্টা হয়েছে; " + AloActionSafety.screenChangeStatus(before, AloAccess.dump())) }
                        }
                        "SCROLL" -> {
                            agentSay("▶ $desc")
                            val before = AloAccess.dump()
                            if (!AloAccess.scroll(arg.lowercase() != "up")) log.add("স্ক্রল করা যায়নি")
                            else { Thread.sleep(900); log.add("স্ক্রল অ্যাকশন হয়েছে; " + AloActionSafety.screenChangeStatus(before, AloAccess.dump())) }
                        }
                        "BACK" -> {
                            agentSay("▶ $desc")
                            val before = AloAccess.dump()
                            AloAccess.global(AccessibilityService.GLOBAL_ACTION_BACK)
                            Thread.sleep(900); log.add("Back অ্যাকশন; " + AloActionSafety.screenChangeStatus(before, AloAccess.dump()))
                        }
                        "HOME" -> {
                            agentSay("▶ $desc")
                            val before = AloAccess.dump()
                            AloAccess.global(AccessibilityService.GLOBAL_ACTION_HOME)
                            Thread.sleep(900); log.add("Home অ্যাকশন; " + AloActionSafety.screenChangeStatus(before, AloAccess.dump()))
                        }
                        "SMS" -> {
                            val number = arg.substringBefore("::").trim()
                            val message = arg.substringAfter("::", "").trim()
                            if (number.isBlank() || message.isBlank()) log.add("SMS নম্বর বা বার্তা অসম্পূর্ণ")
                            else if (confirmBlocking("$number নম্বরে SMS খসড়া খুলব?\n$message\nপাঠানোর আগে তুমি নিজে Send চাপবে।")) {
                                ui.post {
                                    try {
                                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(num(number))}"))
                                            .putExtra("sms_body", message)
                                        startActivity(intent)
                                        log.add("SMS খসড়া খোলা হয়েছে; Send ব্যবহারকারী নিজে করবেন")
                                    } catch (e: Exception) {
                                        log.add("SMS অ্যাপ খোলা যায়নি: " + (e.message ?: ""))
                                    }
                                }
                                agentOn = false
                            } else { agentOn = false; agentSay("SMS বাতিল করা হয়েছে।") }
                        }
                        "CALL" -> {
                            val number = num(arg)
                            if (confirmBlocking("$number নম্বরে কল করব?")) {
                                ui.post {
                                    try { startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$number"))) }
                                    catch (e: Exception) { agentSay("কল শুরু করা যায়নি: " + (e.message ?: "ত্রুটি").take(100)) }
                                }
                                agentOn = false
                            } else { agentOn = false; agentSay("কল বাতিল করা হয়েছে।") }
                        }
                        "WA" -> {
                            val number = num(arg.substringBefore("::")).filter { it.isDigit() }
                            val message = arg.substringAfter("::", "")
                            if (confirmBlocking("$number নম্বরে WhatsApp মেসেজের খসড়া খুলব?\n$message")) {
                                ui.post {
                                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$number?text=" + Uri.encode(message))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                    catch (e: Exception) { agentSay("WhatsApp খোলা যায়নি: " + (e.message ?: "ত্রুটি").take(100)) }
                                }
                                agentOn = false
                            } else { agentOn = false; agentSay("WhatsApp কাজ বাতিল করা হয়েছে।") }
                        }
                        "FILES" -> ui.post { openV7Files() }
                        "APPS" -> ui.post { showApps() }
                        "DEVICE" -> ui.post { showV7Message("ডিভাইস মনিটর", v7.deviceStatus()) }
                        "REPORT" -> ui.post { showV7Message("ALO V7 রিপোর্ট", v7.report()) }
                        "UNDO" -> agentSay(v7.undoLast())
                        "ROUTINE" -> ui.post { addRoutineDialog() }
                        "SKILL" -> ui.post { addSkillDialog() }
                        "WAIT" -> Thread.sleep(2000)
                        else -> log.add("একটা পদক্ষেপ বোঝা যায়নি")
                    }
                    v7.updateJob(jobId, "running", log.joinToString("; ").take(500))
                    recordWork("ফোনে ধাপ সম্পাদনের চেষ্টা", desc, currentWorkProgress.coerceIn(0, 85))
                    if (cmd != "DONE" && cmd != "ASK") log.add(desc)
                }
                if (agentOn) agentSay("অনেক ধাপ হয়ে গেছে, এখানে থামলাম। দরকার হলে আবার বলো।")
                val finalStatus = when {
                    taskConfirmedComplete -> "done"
                    taskAwaitingUser -> "awaiting_user"
                    agentOn -> "paused"
                    else -> "stopped_or_unverified"
                }
                v7.updateJob(jobId, finalStatus, log.joinToString("; ").take(500))
                v7.recordTask(task, finalStatus, log.joinToString("; ").take(500))
                if (!taskConfirmedComplete && !agentOn && !taskAwaitingUser) {
                    recordWork("কাজ থেমেছে — সম্পন্ন নিশ্চিত নয়", "কাজটি থামানো হয়েছে বা ফলাফল যাচাই হয়নি। সফল হয়েছে বলে ধরা হয়নি।")
                }
            } catch (e: Exception) {
                recordWork("কাজে ত্রুটি", e.message ?: "অজানা সমস্যা")
                agentSay("কাজের মাঝে সমস্যা হলো: " + (e.message ?: "").take(80))
                v7.recordTask(task, "failed", e.message ?: "")
            }
            agentOn = false
            ui.post { stopService(Intent(this@MainActivity, AloTaskService::class.java)) }
        }
    }

    private fun confirm(msg: String, ok: () -> Unit) = AlertDialog.Builder(this).setMessage(msg).setPositiveButton("হ্যাঁ") { _, _ -> ok() }.setNegativeButton("না", null).show()
    private fun guard(msg: String, ok: () -> Unit) {
        val sensitive = Regex("কল|মেসেজ|পাঠান|পাঠাব|মুছ|ডিলিট|delete|send|call|remove|trash|নিশ্চিত|confirm|pay|payment|transfer|কিনুন|কেনা", RegexOption.IGNORE_CASE).containsMatchIn(msg)
        if (sensitive && gl) {
            pendingVoiceApproval = { approved -> if (approved) ok() else toast("ঠিক আছে, কাজটি বাতিল করেছি") }
            val prompt = "$msg\nমুখে বলো: হ্যাঁ অথবা না।"
            addMsg("model", prompt); bubble("model", prompt); speakSys(prompt)
        } else if (!sensitive && (p.getBoolean("noask", false) || v7.hasScope("ordinary_actions"))) ok() else confirm(msg, ok)
    }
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


    private fun executeProjectRequest(request: String, preferredKind: String = "software") {
        val title = request.trim().take(90).ifBlank { "নতুন প্রজেক্ট" }
        val existing = AloProjectEngine.latest(this)
        val editWords = Regex("(আপডেট|পরিবর্তন|সংশোধন|ফিক্স|ঠিক কর|নতুন ফিচার|যোগ কর|বদলে দাও|modify|update|edit|fix|add feature)", RegexOption.IGNORE_CASE)
        val isUpdate = existing != null && editWords.containsMatchIn(request)
        val workTitle = if (isUpdate) existing!!.title + " • আপডেট" else title
        if (currentScreen != "work") {
            openWorkStudio(workTitle, if (isUpdate) "বিদ্যমান প্রজেক্ট বিশ্লেষণ" else "প্রজেক্ট বিশ্লেষণ", if (isUpdate) "সর্বশেষ প্রজেক্টের source পড়ে নির্দিষ্ট পরিবর্তন করা হবে।" else "AI-কে source code তৈরির নির্দেশ দেওয়া হচ্ছে।")
        } else {
            currentWorkTitle = workTitle
            recordWork(if (isUpdate) "বিদ্যমান প্রজেক্ট বিশ্লেষণ" else "প্রজেক্ট বিশ্লেষণ",
                if (isUpdate) "সর্বশেষ প্রজেক্টের source পড়ে নির্দিষ্ট পরিবর্তন করা হবে।" else "AI-কে source code তৈরির নির্দেশ দেওয়া হচ্ছে।", 0, true)
        }
        val jobId = v7.addJob(workTitle, if (isUpdate) "project_update" else "project_execution")
        thread(name = "alo-project-agent") {
            try {
                ui.post { recordWork("প্রয়োজন বিশ্লেষণ", if (isUpdate) "বর্তমান source ফাইলগুলো পড়ে update plan হচ্ছে।" else "প্রজেক্টের ধরন, ফাইল কাঠামো ও acceptance criteria নির্ধারণ হচ্ছে।", 5, true) }
                val currentFiles = if (isUpdate) existing!!.files.joinToString("\n\n") { file -> "===== " + file.relativeTo(existing.root).invariantSeparatorsPath + " =====\n" + AloProjectEngine.readFile(existing, file) } else ""
                val prompt = """
তুমি ALO-এর সফটওয়্যার নির্মাণ এজেন্ট। ${if (isUpdate) "এটি বিদ্যমান প্রজেক্টের UPDATE। বর্তমান source-এ পরিবর্তনগুলো একীভূত করো; আগের কার্যকর feature নষ্ট করবে না। প্রয়োজনীয় সব ফাইলের সম্পূর্ণ final content ফেরত দাও।" else "বাস্তব, সম্পূর্ণ ও চালানোর উপযোগী source files তৈরি করো।"}
অনুরোধ: $request
প্রজেক্টের ধরন: ${if (isUpdate) existing!!.kind else preferredKind}
বর্তমান source:
$currentFiles
শুধু বৈধ JSON object ফেরত দেবে: {"project_name":"short name","kind":"website|android|game|software","files":[{"path":"relative/path","content":"complete file content"}]}
- ১–২০টি সম্পূর্ণ source file; placeholder, TODO, lorem ipsum, ফাঁকা screen বা শুধু demo heading নয়।
- প্রতিটি UI polished, modern, colorful ও responsive হবে; সাদা ফাঁকা canvas বা শুধু একটিমাত্র শিরোনাম গ্রহণযোগ্য নয়। উপযুক্ত background, card, spacing, typography, visual hierarchy ও meaningful content দাও।
- প্রতিটি screen/section-এ বাস্তব content থাকবে। সব button-এর click/tap handler কার্যকর হতে হবে; dead button বা decorative-only control নয়। navigation সত্যিই section/screen বদলাবে।
- Website: index.html, style.css, app.js; mobile-first responsive layout, header, navigation, hero, প্রয়োজনীয় content sections, footer, accessible labels, working links/buttons, form validation এবং meaningful empty/error states। CSS/JS সঠিকভাবে link করো; offline preview-ও render হতে হবে।
- Android: settings.gradle.kts, root/app build.gradle.kts, Manifest, MainActivity.kt; AGP 8.5.2, Kotlin 1.9.24, compileSdk 34, minSdk 24, targetSdk 34, Java/Kotlin 17। MainActivity-তে requested feature-এর সম্পূর্ণ native UI, real click listeners, state updates, validation এবং প্রয়োজনীয় screen implement করো। একই feature-set-এর interactive visual mirror preview/index.html ও style.css দেবে।
- Game/Quiz: playable HTML5 Canvas বা DOM game, game.js, style.css, preview/index.html; start screen, instructions, gameplay area, visible controls, score/progress, feedback, result/restart এবং touch + keyboard controls। Quiz হলে অন্তত ১০টি বাস্তব প্রশ্ন, প্রতিটি প্রশ্নে ৪টি selectable option, answer feedback, score, next question, progress indicator এবং result/restart screen থাকবে। কোনো প্রশ্ন/অপশন ফাঁকা বা placeholder নয়।
- ব্যবহারকারী 3D/open-world/city simulator চাইলে শুধু quiz বা static demo বানাবে না। ফোনে চলার মতো lightweight WebGL/Canvas 3D prototype বানাবে: camera movement, walk/drive mode, touch joystick ও action buttons, ছোট কিন্তু playable city block, রাস্তা/বিল্ডিং/গাড়ি/চরিত্র, collision, minimap বা compass, day-night lighting এবং modular world-sector data structure। কোনো remote asset/CDN বাধ্যতামূলক করবে না; offline playable fallback রাখবে। স্পষ্টভাবে prototype scope জানাবে—একটি APK-তে সম্পূর্ণ GTA-scale world বা real multiplayer backend আছে বলে দাবি করবে না।
- Counter app হলে শুরুতে সংখ্যা ০, দৃশ্যমান number display, আলাদা কার্যকর + ও − button এবং reset control; প্রতিটি tap-এ সংখ্যা বদলাবে।
- request-এর সব feature-এর জন্য checklist ধরে implement করো। শেষে source audit করো: required files, non-empty UI, button handlers, mobile layout ও runtime error-এর সম্ভাবনা পরীক্ষা করে ঘাটতি থাকলে সংশোধন করো।
- Game-এর জন্য playable preview বাধ্যতামূলক; Android APK চাইলে WebView wrapper এবং assets/www ফাইলসহ standalone Gradle project।
- নিরাপদ, offline-first, কোনো secret hardcode নয়; relative paths, ../ নয়; JSON string escape সঠিক। correctness ও completeness অগ্রাধিকার।
""".trimIndent()
                ui.post { recordWork(if (isUpdate) "প্রজেক্ট কোড আপডেট" else "কোড তৈরি", "AI provider-এ অনুরোধ পাঠানো হয়েছে; উত্তর আসা পর্যন্ত প্রকৃত শতাংশ দেখানো হবে না।", 20, true) }
                ui.post {
                    workCodePathView?.text = "AI RESPONSE STREAM • provider থেকে লেখা আসছে"
                    workCodeView?.text = ""
                }
                val raw = ask(prompt, emptyList(), 8000) { piece ->
                    ui.post {
                        if (currentScreen == "work") {
                            workCodeView?.append(piece)
                            workCodePathView?.text = "AI RESPONSE STREAM • ${workCodeView?.text?.length ?: 0} characters"
                        }
                    }
                }
                ui.post { recordWork("Source যাচাই", "AI stream শেষ। সম্পূর্ণ JSON ও file path যাচাই হচ্ছে।", 55, false) }
                val onFileWritten: (AloProjectEngine.Project, File, Int, Int) -> Unit = { partial, file, index, total ->
                    ui.post {
                        updateLiveProjectViews(partial, file, index, total)
                        recordWork("লাইভ ফাইল লেখা", "${file.relativeTo(partial.root).invariantSeparatorsPath} • ${index}/${total}", null, true)
                    }
                }
                val project = if (isUpdate) AloProjectEngine.update(this, existing!!, raw, onFileWritten)
                    else AloProjectEngine.create(this, title, preferredKind, raw, onFileWritten)
                val zip = AloProjectEngine.packageZip(project)
                v7.updateJob(jobId, if (isUpdate) "source_updated" else "source_created", "ফাইল: ${project.files.size}; ZIP: ${zip.length()} bytes")
                v7.recordTask("প্রজেক্ট কাজ: " + project.title, "source_ready", project.root.absolutePath)
                ui.post {
                    show("work")
                    recordWork(if (isUpdate) "প্রজেক্ট আপডেট সম্পন্ন" else "ফাইল তৈরি সম্পন্ন", "${project.files.size}টি source file ফোনে সংরক্ষিত। ZIP প্রস্তুত।", 78, false)
                    if (project.kind == "android" || project.kind == "game") {
                        recordWork("স্বয়ংক্রিয় APK Build", "Android project শনাক্ত হয়েছে। এখন GitHub Actions-এ APK Build শুরু হচ্ছে।", 80, true)
                        buildProjectApk()
                    } else {
                        recordWork("Preview ও export প্রস্তুত", "Source সংরক্ষণ ও ZIP তৈরি যাচাই হয়েছে। Studio থেকে Preview ও ZIP export করা যাবে।", 100, false)
                    }
                }
            } catch (e: Exception) {
                val reason = (e.message ?: "Source generation ব্যর্থ").take(700)
                v7.updateJob(jobId, "failed", reason)
                v7.recordTask("প্রজেক্ট কাজ: " + workTitle, "failed", reason)
                ui.post { recordWork("কাজ ব্যর্থ", reason, 0, false); toast("প্রজেক্ট তৈরি ব্যর্থ: " + reason.take(150)) }
            }
        }
    }

    private fun publishWebsite(repairAttempt: Int = 0) {
        val project = AloProjectEngine.latest(this)
        if (project == null || project.kind != "website") {
            toast("আগে Website Creator দিয়ে একটি Website তৈরি করো")
            return
        }
        val quality = AloQualityInspector.inspect(project)
        recordWork("Website Quality Inspector", quality.summary(), if (quality.passed) 78 else 40)
        if (!quality.passed) {
            if (repairAttempt >= 1) {
                toast("Website Quality Test পাস করেনি: " + quality.issues.take(2).joinToString("; ").take(150))
                return
            }
            repairProjectQuality(project, quality) { ok, detail ->
                recordWork("Website Auto Repair", detail, if (ok) 72 else 42)
                if (ok) publishWebsite(repairAttempt + 1) else toast(detail.take(150))
            }
            return
        }
        recordWork("Free Website Publish", "GitHub Pages-এ website deploy শুরু হচ্ছে।", 10)
        AloWebsitePublish.start(this, project, onProgress = { stage ->
            ui.post { recordWork("Website Publish", stage, 50) }
        }) { result ->
            ui.post {
                if (result.startsWith("WEBSITE_URL=")) {
                    val url = result.substringAfter("WEBSITE_URL=").substringBefore("\n")
                    val state = result.substringAfter("PAGES_STATUS=", "deploying").trim()
                    p.edit().putString("website_url_${project.id}", url).apply()
                    val message = if (state == "built") "Website Publish সফল! Free Live Link: $url" else "Website GitHub Pages-এ পাঠানো হয়েছে। Deploy শেষ হতে কিছু সময় লাগতে পারে: $url"
                    addMsg("model", message)
                    if (currentScreen != "work") bubble("model", message)
                    recordWork("Website Live Link প্রস্তুত", message, if (state == "built") 100 else 85)
                    AlertDialog.Builder(this).setTitle("🌐 Website Publish")
                        .setMessage(message)
                        .setPositiveButton("Website খোলো") { _, _ -> openPublishedWebsite(url) }
                        .setNeutralButton("লিংক কপি") { _, _ ->
                            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("ALO Website", url))
                            toast("Website link কপি হয়েছে")
                        }.setNegativeButton("বন্ধ", null).show()
                } else {
                    val error = result.removePrefix("WEBSITE_PUBLISH_FAILED=").take(850)
                    recordWork("Website Publish সমস্যা", error, 30)
                    toast("Website Publish হয়নি: " + error.take(150))
                    addMsg("model", "Website Publish করা যায়নি: $error")
                    if (currentScreen != "work") bubble("model", "Website Publish করা যায়নি: $error")
                }
            }
        }
    }

    private fun openPublishedWebsite(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (e: Exception) { toast("Browser খোলা যায়নি") }
    }

    private fun showProjectFiles() {
        val project = AloProjectEngine.latest(this)
        if (project == null) { toast("এখনো কোনো source project তৈরি হয়নি"); return }
        val names = project.files.map { it.relativeTo(project.root).invariantSeparatorsPath }.toTypedArray()
        AlertDialog.Builder(this).setTitle("প্রজেক্ট ফাইল • ${project.title}")
            .setItems(names) { _, which ->
                val file = project.files.getOrNull(which) ?: return@setItems
                val body = try { AloProjectEngine.readFile(project, file) } catch (e: Exception) { e.message ?: "ফাইল পড়া যায়নি" }
                val view = ScrollView(this).apply { addView(tv(body, 12f, TX).apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }) }
                AlertDialog.Builder(this).setTitle(file.name).setView(view).setPositiveButton("বন্ধ", null).show()
            }.setNegativeButton("বন্ধ", null).show()
    }

    private fun previewProject() {
        val project = AloProjectEngine.latest(this)
        if (project == null) { toast("আগে একটি প্রজেক্ট তৈরি করো"); return }
        val html = AloProjectEngine.previewHtml(project)
        if (html == null) { toast("এই প্রজেক্টে index.html নেই; ফাইলগুলো দেখো"); return }
        val web = android.webkit.WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            loadDataWithBaseURL("https://alo.local/", html, "text/html", "UTF-8", null)
        }
        AlertDialog.Builder(this).setTitle("ওয়েব Preview • ${project.title}")
            .setView(web).setPositiveButton("বন্ধ") { _, _ -> web.destroy() }.show()
    }

    private fun exportProjectZip() {
        val project = AloProjectEngine.latest(this)
        if (project == null) { toast("আগে একটি প্রজেক্ট তৈরি করো"); return }
        try {
            pendingProjectZip = AloProjectEngine.packageZip(project)
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/zip")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "${project.title}.zip")
            startActivityForResult(intent, 742)
        } catch (e: Exception) { toast("ZIP export ব্যর্থ: ${e.message}") }
    }

    private fun runTags(out: String) {
        val u = mapOf("youtube" to ("com.google.android.youtube" to "https://m.youtube.com"), "tiktok" to ("com.zhiliaoapp.musically" to "https://www.tiktok.com"),
            "facebook" to ("com.facebook.katana" to "https://www.facebook.com"), "whatsapp" to ("com.whatsapp" to "https://wa.me/"),
            "maps" to ("com.google.android.apps.maps" to "https://maps.google.com"))
        for (m in Regex("\\[\\[(\\w+)(?::([^\\]|]*))?\\|?([^\\]]*)]]").findAll(out)) {
            val k = m.groupValues[1]; val a = m.groupValues[2]; val b = m.groupValues[3]
            try {
                when (k) {
                    "owner" -> ownerDialog()
                    "owner_verify" -> requestOwnerVerification()
                    "build" -> startGitHubBuild()
                    "publish" -> publishWebsite()
                    "project_build" -> buildProjectApk()
                    "open" -> u[a]?.let { (pkg, web) -> (AloAccess.inst ?: this).startActivity((packageManager.getLaunchIntentForPackage(pkg) ?: Intent(Intent.ACTION_VIEW, Uri.parse(web))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    "yt" -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(a))))
                    "ytupload" -> guard("নির্বাচিত ভিডিওটি YouTube-এ শেয়ার স্ক্রিনে পাঠাব?") { uploadYouTubeVideo() }
                    "screen" -> shareScreen()
                    "wa" -> {
                        val d = num(a).filter { it.isDigit() }; val n = if (d.startsWith("01")) "88$d" else d
                        guard("$n নম্বরে হোয়াটসঅ্যাপ মেসেজ পাঠাব?\n\n$b") {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$n?text=" + Uri.encode(b))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            // WhatsApp opens a prefilled draft; the user must tap Send themselves.
                        }
                    }
                    "sms" -> { val n = num(a); guard("$n নম্বরে SMS খসড়া খুলব?\n\n$b\nSend তুমি নিজে চাপবে।") {
                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(n)}"))
                            .putExtra("sms_body", b)
                        startActivity(intent)
                    } }
                    "tel" -> { val n = num(a); guard("$n নম্বরে কল করব?") { startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$n"))) } }
                    "copy" -> { (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("alo", a)); toast("কপি হয়েছে") }
                    "mem" -> memAdd(a)
                    "apps" -> showApps()
                    "files" -> openV7Files()
                    "device" -> showV7Message("ডিভাইস মনিটর", v7.deviceStatus())
                    "report" -> showV7Message("ALO V7 রিপোর্ট", v7.report())
                    "undo" -> toast(v7.undoLast())
                    "routine" -> addRoutineDialog()
                    "skill" -> addSkillDialog()
                    "repair" -> repairV7Setup()
                    "task" -> {
                        val request = if (b.isBlank()) a else "$a $b"
                        val route = universalAgent.route(request)
                        if (route.domain == "device" || route.domain == "communication" || route.domain == "routine") {
                            openWorkStudio(request, "ফোনের কাজ", route.stages.joinToString(" → "))
                            startAgent(request)
                        } else if (route.domain == "video") {
                            if (isAiVideoCreationRequest(request)) startCreatorVideoFromVoice(request)
                            else openCreatorVideoFromVoice(request)
                        } else if (route.domain == "creator") {
                            show("studio")
                            ui.post { studioStatus?.text = "🎬 Voice নির্দেশনা পাওয়া গেছে: " + request.take(180) + " — Creator Studio থেকে কাজ চালাও।" }
                        } else if (route.domain == "deferred_game") {
                            showV7Message("গেম নির্মাণ", "গেমের উন্নত নির্দেশনা এই আপডেটে স্থগিত রাখা হয়েছে। পরবর্তী আপডেটে আবার চালু করা হবে।")
                        } else {
                            executeProjectRequest(request, "software")
                        }
                    }
                    "agent" -> {
                        val request = if (b.isBlank()) a else "$a $b"
                        val route = universalAgent.route(request)
                        if (route.domain == "device" || route.domain == "communication" || route.domain == "routine") {
                            openWorkStudio(request, "All-Agent ফোনের কাজ", route.stages.joinToString(" → "))
                            startAgent(request)
                        } else if (route.domain == "video") {
                            if (isAiVideoCreationRequest(request)) startCreatorVideoFromVoice(request)
                            else openCreatorVideoFromVoice(request)
                        } else if (route.domain == "creator") {
                            show("studio")
                            ui.post { studioStatus?.text = "🎬 Voice নির্দেশনা পাওয়া গেছে: " + request.take(180) + " — Creator Studio থেকে কাজ চালাও।" }
                        } else if (route.domain == "deferred_game") {
                            showV7Message("গেম নির্মাণ", "গেমের উন্নত নির্দেশনা এই আপডেটে স্থগিত রাখা হয়েছে। পরবর্তী আপডেটে আবার চালু করা হবে।")
                        } else {
                            executeProjectRequest(request, "software")
                        }
                    }
                    "video" -> {
                        val seconds = a.toIntOrNull()?.let { if (it in setOf(10, 15, 25)) it else 15 } ?: 15
                        val idea = b.ifBlank { a }.ifBlank { "একটি আকর্ষণীয় ছোট গল্প" }
                        show("studio")
                        ui.post {
                            val status = studioStatus ?: tv("🎬 Live Voice AI ভিডিও প্রস্তুত…", 12f, MUT).also { studioStatus = it }
                            startMagicHourVideo(idea, seconds, status, tv("Live Voice AI Video", 12f, TX))
                            recordWork("Live Voice ভিডিও", seconds.toString() + " সেকেন্ডের Text-to-Video শুরু: " + idea.take(180))
                        }
                    }
                    "game" -> showV7Message("গেম নির্মাণ", "গেমের উন্নত নির্দেশনা এই আপডেটে স্থগিত রাখা হয়েছে। পরবর্তী আপডেটে আবার চালু করা হবে।")
                    "game_status" -> recordWork("গেম প্রজেক্টের অবস্থা", universalAgent.gameProjectSummary())
                    "game_next" -> {
                        val project = universalAgent.advanceGameProject(b)
                        recordWork("গেম Workflow আপডেট", if (project == null) "আগে গেমের ধারণা দিয়ে শুরু করো।" else universalAgent.gameProjectSummary())
                    }
                    "studio" -> {
                        val project = AloProjectEngine.latest(this)
                        openWorkStudio(project?.title ?: "ALO Work Studio", "স্টুডিও খোলা হয়েছে",
                            if (project == null) "এখনো কোনো source project নেই।" else "${project.files.size}টি source file পাওয়া গেছে।")
                        if (project != null) updateLiveProjectViews(project, project.files.lastOrNull(), project.files.size, project.files.size)
                    }
                    "diag" -> recordWork("ফোন পরীক্ষা", v7.diagnostics() + "\n" + v7.deviceStatus())
                    "back" -> acc { AloAccess.global(AccessibilityService.GLOBAL_ACTION_BACK) }
                    "home" -> acc { AloAccess.global(AccessibilityService.GLOBAL_ACTION_HOME) }
                    "recents" -> acc { AloAccess.global(AccessibilityService.GLOBAL_ACTION_RECENTS) }
                    "click" -> acc {
                        val clickAction = { if (!AloAccess.click(a, false)) toast("বাটনটা পাইনি") }
                        if (AloAccess.isRiskyClick(a) || AloActionSafety.requiresConfirmation(a)) {
                            if (confirmBlocking("আলো \"$a\" বাটনে চাপ দিতে চায়। স্ক্রিনের প্রসঙ্গ অনুযায়ী এটি ঝুঁকিপূর্ণ হতে পারে। দেব?")) clickAction()
                        } else guard("আলো \"$a\" বাটনে চাপ দিতে চায়। দেব?") { clickAction() }
                    }
                    "type" -> acc { if (!AloAccess.type(a)) toast("লেখার ঘর পাইনি") }
                    "scroll" -> acc { AloAccess.scroll(a != "up") }
                    "alarm" -> { val hm = a.split(":")
                        startActivity(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, hm[0].trim().toInt()).putExtra(AlarmClock.EXTRA_MINUTES, hm.getOrElse(1) { "0" }.trim().toInt())
                            .putExtra(AlarmClock.EXTRA_MESSAGE, b).putExtra(AlarmClock.EXTRA_SKIP_UI, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); toast("অ্যালার্ম সেট হয়েছে") }
                }
            } catch (e: Exception) { toast("কাজটা করা গেল না") }
        }
    }

    override fun onDestroy() {
        stopSpeak()
        sr?.destroy()
        visibleAvatar?.onPause()
        workPreviewWeb?.let { web ->
            try { web.stopLoading(); web.loadUrl("about:blank"); web.onPause(); web.removeAllViews(); web.destroy() } catch (_: Exception) {}
        }
        workPreviewWeb = null
        tts.shutdown()
        super.onDestroy()
    }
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
            if (t.isBlank()) return false
            val root = inst?.rootInActiveWindow ?: return false
            fun findTargets(useExact: Boolean): List<AccessibilityNodeInfo> {
                val targets = mutableListOf<AccessibilityNodeInfo>()
                fun collect(node: AccessibilityNodeInfo?) {
                    if (node == null) return
                    val x1 = node.text?.toString() ?: ""
                    val x2 = node.contentDescription?.toString() ?: ""
                    val hit = if (useExact) x1.equals(t, true) || x2.equals(t, true)
                        else x1.contains(t, true) || x2.contains(t, true)
                    if (hit && node.isVisibleToUser) {
                        var target: AccessibilityNodeInfo? = node
                        while (target != null && AloActionSafety.canClickTarget(
                                target.isVisibleToUser, target.isEnabled, target.isClickable
                            ).not()) {
                            if (target.isClickable) break
                            target = target.parent
                        }
                        if (target != null && AloActionSafety.canClickTarget(
                                target.isVisibleToUser, target.isEnabled, target.isClickable
                            )) targets.add(target)
                    }
                    for (i in 0 until node.childCount) collect(node.getChild(i))
                }
                collect(root)
                // A label can be exposed by both a child and its clickable parent.
                return targets.distinctBy { target ->
                    val r = android.graphics.Rect()
                    target.getBoundsInScreen(r)
                    "${target.packageName}|${target.className}|${target.viewIdResourceName}|${r.left},${r.top},${r.right},${r.bottom}"
                }
            }
            val exactTargets = findTargets(true)
            val candidates = if (exactTargets.isNotEmpty()) exactTargets else findTargets(exact)
            if (!AloActionSafety.hasUniqueClickTarget(candidates.size)) return false
            return candidates.single().performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        fun isRiskyClick(t: String): Boolean {
            if (t.isBlank()) return false
            val root = inst?.rootInActiveWindow ?: return false
            return walk(root) { node ->
                val label = (node.text?.toString() ?: "") + " " + (node.contentDescription?.toString() ?: "")
                if (!label.contains(t, true)) return@walk false
                val context = StringBuilder()
                fun collect(n: AccessibilityNodeInfo?, depth: Int) {
                    if (n == null || depth > 3 || context.length > 1200) return
                    context.append(' ').append(n.text ?: "").append(' ').append(n.contentDescription ?: "")
                    for (i in 0 until minOf(n.childCount, 20)) collect(n.getChild(i), depth + 1)
                }
                collect(node.parent ?: node, 0)
                AloActionSafety.requiresConfirmation(label, context.toString())
            }
        }
        fun type(t: String): Boolean {
            val root = inst?.rootInActiveWindow ?: return false
            val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            // Never redirect text into another field when the focused field is a password.
            if (focused?.isPassword == true) return false
            // Prefer the explicitly focused field. Without focus, type only when
            // exactly one visible editable field exists; never guess among several.
            val safeTarget: AccessibilityNodeInfo = if (focused != null) {
                if (!AloActionSafety.canTypeInto(focused.isEditable, focused.isPassword, focused.isVisibleToUser)) return false
                focused
            } else {
                val editable = mutableListOf<AccessibilityNodeInfo>()
                fun collect(node: AccessibilityNodeInfo?) {
                    if (node == null) return
                    if (AloActionSafety.canTypeInto(node.isEditable, node.isPassword, node.isVisibleToUser)) editable.add(node)
                    for (i in 0 until node.childCount) collect(node.getChild(i))
                }
                collect(root)
                if (!AloActionSafety.hasUniqueEditableTarget(editable.size)) return false
                editable.single()
            }
            val hint = if (Build.VERSION.SDK_INT >= 26) safeTarget.hintText?.toString().orEmpty() else ""
            val label = (safeTarget.text?.toString().orEmpty() + " " +
                safeTarget.contentDescription?.toString().orEmpty() + " " + hint)
            if (AloActionSafety.isSensitiveInputLabel(label)) return false
            val b = Bundle()
            b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, t)
            return safeTarget.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)
        }
        fun scroll(fwd: Boolean): Boolean {
            val root = inst?.rootInActiveWindow ?: return false
            return walk(root) { n ->
                if (n.isScrollable) n.performAction(if (fwd) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) else false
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
        var onSpeechState: ((Boolean) -> Unit)? = null
        @Volatile var externalMuteUntil: Long = 0L
        private const val TOOLS = """{"functionDeclarations":[
{"name":"list_apps","description":"ফোনে ইনস্টল করা অ্যাপের নামের তালিকা দেয়"},
{"name":"open_app","description":"নাম বলে একটি অ্যাপ খোলে","parameters":{"type":"OBJECT","properties":{"name":{"type":"STRING"}},"required":["name"]}},
{"name":"screen_text","description":"ফোনের স্ক্রিনে এখন যে লেখা ও বাটন আছে তা পড়ে"},
{"name":"phone_do","description":"একই লাইভ কথোপকথন থেকে ALO-এর অনুমোদিত সব কাজ চালায়। নতুন AI ভিডিও বানাতে অবশ্যই [[video:10|ভিডিওর গল্প/আইডিয়া]], [[video:15|ভিডিওর গল্প/আইডিয়া]] বা [[video:25|ভিডিওর গল্প/আইডিয়া]] ব্যবহার করো; এটি সরাসরি Text-to-Video তৈরি ও MP4 ডাউনলোড শুরু করে, কোনো Gallery clip লাগবে না। অ্যাপ/ওয়েবসাইট/কোডিং কাজের জন্য [[agent:কাজের বিবরণ|সম্পূর্ণ brief]], গেমের জন্য [[game:প্রজেক্টের নাম|গেমের brief]], স্টুডিও খুলতে [[studio]]; অগ্রগতির জন্য [[game_status]] ও [[game_next:|পরীক্ষার নোট]] ব্যবহার করো। tag উদাহরণ: [[open:youtube]] [[yt:খোঁজার শব্দ]] [[ytupload]] [[screen]] [[wa:নাম বা নম্বর|বার্তা]] [[sms:নম্বর|বার্তা]] [[tel:নাম বা নম্বর]] [[copy:লেখা]] [[back]] [[home]] [[click:বাটনের লেখা]] [[type:লেখা]] [[scroll:down]] [[alarm:07:30|নাম]] [[mem:তথ্য]] [[apps]] [[files]] [[device]] [[report]] [[routine]] [[skill]] [[task:বহু-ধাপের কাজ]] [[owner]] [[build]]। build কেবল যাচাইকৃত মালিকের স্পষ্ট নির্দেশে বর্তমান ALO development branch-এর APK Build চালায়।","parameters":{"type":"OBJECT","properties":{"tag":{"type":"STRING"}},"required":["tag"]}}
]}"""
    }
    @Volatile private var ws: WebSocket? = null
    @Volatile private var previousWs: WebSocket? = null
    private var rec: AudioRecord? = null
    @Volatile private var echoCanceler: AcousticEchoCanceler? = null
    @Volatile private var echoCancellationReady = false
    @Volatile private var track: AudioTrack? = null
    private val audioQueue = java.util.concurrent.ArrayBlockingQueue<Pair<Int, ByteArray>>(32)
    @Volatile private var audioWorkerStarted = false
    @Volatile private var run = false
    @Volatile private var ready = false
    @Volatile private var reconnecting = false
    @Volatile private var reconnectPending = false
    @Volatile private var retryCount = 0
    @Volatile private var sessionHandle: String? = null
    @Volatile private var liveKey: String = ""
    @Volatile private var livePrefs: SharedPreferences? = null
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
    private var speechStop: Runnable? = null
    @Volatile private var liveStoryMode = false
    @Volatile private var liveStoryContinuations = 0
    private val maxLiveStoryContinuations = 4

    override fun onBind(i: Intent?): IBinder? = null

    @Suppress("DEPRECATION")
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        when (i?.action) {
            "stop" -> stopAll(true)
            "screen" -> if (i != null) startScreen(i.getIntExtra("rc", 0), i.getParcelableExtra<Intent>("data"))
            else -> startLive()
        }
        return START_STICKY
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
        val key = AloSecrets.get(this, "key")
        if (key.isBlank()) { say("❌ আগে Gemini key দাও"); stopAll(true); return }
        run = true
        liveKey = key; livePrefs = p; retryCount = 0; reconnecting = false; reconnectPending = false
        liveStoryMode = false; liveStoryContinuations = 0
        sessionHandle = AloSecrets.get(this, "liveSessionHandle").takeIf { it.isNotBlank() }
        thread { connect(key, p) }
    }

    private fun pickModel(key: String, p: SharedPreferences): String {
        // Do not block connection startup on a model-catalog request. Prefer the
        // current low-latency GA Live model and ignore retired cached model IDs.
        val retired = listOf("gemini-2.0-flash-live", "gemini-live-2.5-flash-preview")
        val models = p.getString("liveModels", "").orEmpty().split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() && retired.none { old -> it.contains(old, true) } }
            .sortedWith(
                compareByDescending<String> { it.contains("gemini-3.8-live", true) }
                    .thenByDescending { it.contains("native-audio", true) }
                    .thenByDescending { it.contains("flash", true) }
            )
        if (models.isEmpty()) return "models/gemini-3.8-live"
        return models[p.getInt("liveIdx", 0).coerceAtLeast(0) % models.size]
    }

    private fun setup(model: String, p: SharedPreferences, handle: String?): JSONObject {
        val resume = JSONObject()
        if (!handle.isNullOrBlank()) resume.put("handle", handle)
        val st = JSONObject().put("model", model)
            .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("AUDIO"))
                .put("speechConfig", JSONObject().put("voiceConfig", JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", p.getString("gv", "Kore"))))))
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", p.getString("liveSys", "তুমি আলো।")))))
            .put("tools", JSONArray().put(JSONObject(TOOLS)))
            .put("inputAudioTranscription", JSONObject()).put("outputAudioTranscription", JSONObject())
            .put("sessionResumption", resume)
            .put("contextWindowCompression", JSONObject().put("slidingWindow", JSONObject()))
        return JSONObject().put("setup", st)
    }

    private fun connect(key: String, p: SharedPreferences) {
        if (!run) return
        val model = pickModel(key, p)
        say(if (retryCount > 0) "🔄 লাইভ কথোপকথন পুনরায় যুক্ত হচ্ছে…" else "⏳ সংযোগ হচ্ছে…")
        val handle = sessionHandle
        val req = Request.Builder().url("wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$key").build()
        previousWs = ws
        val client = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build()
        ws = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(w: WebSocket, r: Response) {
                if (w !== ws || !run) { w.close(1000, "stale connection"); return }
                if (!w.send(setup(model, p, handle).toString())) scheduleReconnect("setup পাঠানো যায়নি", 500)
            }
            override fun onMessage(w: WebSocket, text: String) { if (w === ws) handle(text, p, w) }
            override fun onMessage(w: WebSocket, bytes: ByteString) { if (w === ws) handle(bytes.utf8(), p, w) }
            override fun onFailure(w: WebSocket, t: Throwable, r: Response?) {
                if (w !== ws || !run) return
                reconnecting = false
                scheduleReconnect(t.message ?: "নেটওয়ার্ক সংযোগ বিচ্ছিন্ন", 800)
            }
            override fun onClosing(w: WebSocket, code: Int, reason: String) {
                w.close(code, reason)
                if (w === ws && run) { reconnecting = false; scheduleReconnect("$code $reason", 300) }
            }
            override fun onClosed(w: WebSocket, code: Int, reason: String) {
                if (w === ws && run) { reconnecting = false; scheduleReconnect("$code $reason", 500) }
            }
        })
    }

    private fun scheduleReconnect(reason: String, delayMs: Long = 1000L) {
        if (!run) return
        synchronized(this) {
            if (reconnectPending) return
            retryCount += 1
            if (retryCount > 5) {
                say("❌ লাইভ পুনরায় সংযোগ করা যায়নি: " + reason.take(100))
                stopAll(true)
                return
            }
            reconnectPending = true
            reconnecting = true
            ready = false
            say("🔄 সংযোগ বিচ্ছিন্ন হয়েছে; কথোপকথন ফিরিয়ে আনার চেষ্টা চলছে…")
            val wait = maxOf(delayMs, (500L shl (retryCount - 1).coerceAtMost(4)))
            h.postDelayed({
                reconnectPending = false
                if (run) thread {
                    val key = liveKey
                    val prefs = livePrefs
                    if (key.isNotBlank() && prefs != null) connect(key, prefs)
                    else { reconnecting = false; say("❌ Live সেটিংস পাওয়া যায়নি"); stopAll(true) }
                }
            }, wait)
        }
    }

    private fun send(s: String) {
        if (!run || !ready) return
        val socket = ws
        if (socket == null || !socket.send(s)) scheduleReconnect("অডিও/ডেটা পাঠানো যায়নি", 500)
    }

    private fun handle(t: String, p: SharedPreferences, source: WebSocket) {
        try {
            val j = JSONObject(t)
            j.optJSONObject("sessionResumptionUpdate")?.let { update ->
                val token = update.optString("newHandle", update.optString("new_handle", ""))
                if (update.optBoolean("resumable", false) && token.isNotBlank()) {
                    sessionHandle = token
                    AloSecrets.put(this, "liveSessionHandle", token)
                } else if (update.has("resumable")) {
                    sessionHandle = null
                    AloSecrets.put(this, "liveSessionHandle", "")
                }
            }
            if (j.has("goAway")) {
                say("⏳ লাইভ সেশনের সংযোগ নবায়ন হচ্ছে…")
                scheduleReconnect("সার্ভার সংযোগ নবায়নের অনুরোধ করেছে", 300)
                return
            }
            if (j.has("error")) {
                val error = j.optJSONObject("error")?.optString("message", "Live API error") ?: "Live API error"
                if (!sessionHandle.isNullOrBlank()) {
                    sessionHandle = null
                    AloSecrets.put(this, "liveSessionHandle", "")
                }
                reconnecting = false
                scheduleReconnect(error, 500)
                return
            }
            if (j.has("setupComplete")) {
                val wasReconnecting = reconnecting
                ready = true; reconnecting = false; reconnectPending = false; retryCount = 0
                try { previousWs?.close(1000, "resumed") } catch (_: Exception) {}
                previousWs = null
                if (rec == null) startAudio()
                say(if (wasReconnecting) "🟢 আগের লাইভ কথোপকথন আবার চালু হয়েছে" else "🟢 আলো শুনছে, কথা বলো")
                return
            }
            j.optJSONObject("toolCall")?.let { tc ->
                val fc = tc.getJSONArray("functionCalls")
                for (i in 0 until fc.length()) { val f = fc.getJSONObject(i); thread { tool(f.getString("id"), f.getString("name"), f.optJSONObject("args") ?: JSONObject()) } }
            }
            val sc = j.optJSONObject("serverContent") ?: return
            if (sc.optBoolean("interrupted")) {
                liveStoryMode = false; liveStoryContinuations = 0
                pgen++
                audioQueue.clear()
                muteUntil = System.currentTimeMillis()
                h.post { onSpeechState?.invoke(false) }
                try { track?.pause(); track?.flush(); track?.play() } catch (e: Exception) {}
            }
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
                if (u.isNotEmpty()) {
                    liveStoryMode = AloStoryEngine.isStoryRequest(u)
                    liveStoryContinuations = 0
                    h.post { onText?.invoke("user", u) }
                }
                if (m.isNotEmpty()) h.post { onText?.invoke("model", m) }
                if (liveStoryMode && m.isNotEmpty()) {
                    if (AloStoryEngine.isStoryEnding(m) || liveStoryContinuations >= maxLiveStoryContinuations) {
                        liveStoryMode = false
                        liveStoryContinuations = 0
                    } else {
                        liveStoryContinuations += 1
                        h.postDelayed({ if (run && ready && liveStoryMode) requestStoryContinuation() }, 120)
                    }
                }
            }
        } catch (e: Exception) { android.util.Log.w("AloLiveService", "Live message parse failed", e) }
    }

    private fun requestStoryContinuation() {
        if (!run || !ready || !liveStoryMode) return
        val prompt = "আগের গল্পটি ঠিক যেখান থেকে থেমেছে সেখান থেকেই একই চরিত্র, পরিবেশ ও কণ্ঠের ভঙ্গি বজায় রেখে চালিয়ে যাও। ব্যবহারকারীকে কোনো প্রশ্ন করবে না। প্রায় ১০ মিনিটের পূর্ণাঙ্গ গল্প শেষ না হওয়া পর্যন্ত চালিয়ে যাও; কাহিনি সম্পূর্ণ হলে স্বাভাবিকভাবে সমাপ্তি দাও।"
        val turn = JSONObject().put("role", "user")
            .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
        val message = JSONObject().put("clientContent",
            JSONObject().put("turns", JSONArray().put(turn)).put("turnComplete", true))
        send(message.toString())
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
            if (rec != null) return
            val min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (min <= 0) throw IllegalStateException("AudioRecord buffer size invalid: $min")
            val r = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min * 2, 2560))
            rec = r
            echoCancellationReady = false
            try {
                if (AcousticEchoCanceler.isAvailable()) {
                    echoCanceler = AcousticEchoCanceler.create(r.audioSessionId)?.apply {
                        enabled = true
                        echoCancellationReady = this.enabled
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("AloLiveService", "Acoustic echo cancellation unavailable", e)
            }
            if (!p.contains("bargein")) {
                p.edit().putBoolean("bargein", echoCancellationReady).apply()
            }
            r.startRecording()
            thread {
                val buf = ByteArray(1280) // 40 ms PCM packet at 16 kHz, mono, 16-bit
                while (run) {
                    val n = try { r.read(buf, 0, buf.size) } catch (e: Exception) { -1 }
                    if (n <= 0) continue
                    val now = System.currentTimeMillis()
                    if (now < externalMuteUntil || (!p.getBoolean("bargein", echoCancellationReady) && now < muteUntil)) continue
                    send("{\"realtimeInput\":{\"audio\":{\"mimeType\":\"audio/pcm;rate=16000\",\"data\":\"" + Base64.encodeToString(buf, 0, n, Base64.NO_WRAP) + "\"}}}")
                }
            }
        } catch (e: Exception) { say("❌ মাইক্রোফোন চালু হয়নি: " + (e.message ?: "").take(80)) }
    }

    private fun startAudioPlaybackWorker() {
        synchronized(this) {
            if (audioWorkerStarted) return
            audioWorkerStarted = true
        }
        thread(name = "alo-live-audio-playback") {
            try {
                while (run) {
                    val item = audioQueue.poll(100, TimeUnit.MILLISECONDS) ?: continue
                    val generation = item.first
                    val bytes = item.second
                    if (generation != pgen) continue
                    val output = track ?: continue
                    try {
                        var offset = 0
                        while (offset < bytes.size && run && generation == pgen) {
                            val written = output.write(bytes, offset, bytes.size - offset)
                            if (written < 0) {
                                android.util.Log.w("AloLiveService", "AudioTrack write failed: $written")
                                break
                            }
                            if (written == 0) {
                                Thread.sleep(2)
                                continue
                            }
                            offset += written
                        }
                        if (offset < bytes.size && generation == pgen) {
                            android.util.Log.w("AloLiveService", "Audio packet incomplete: $offset/${bytes.size}")
                        }
                    } catch (packetError: Exception) {
                        // A single AudioTrack packet failure must not kill the playback worker.
                        android.util.Log.w("AloLiveService", "Live audio packet playback failed", packetError)
                    }
                }
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
            } catch (e: Exception) {
                android.util.Log.w("AloLiveService", "Audio playback worker failed", e)
            } finally {
                audioWorkerStarted = false
            }
        }
    }

    private fun play(b: ByteArray) {
        if (b.isEmpty() || !run) return
        var output = track
        if (output == null) {
            synchronized(this) {
                output = track
                if (output == null) {
                    val min = AudioTrack.getMinBufferSize(24000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                    if (min <= 0) {
                        android.util.Log.e("AloLiveService", "Invalid AudioTrack minimum buffer: $min")
                        return
                    }
                    output = AudioTrack.Builder()
                        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                        .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setBufferSizeInBytes(min * 2).setTransferMode(AudioTrack.MODE_STREAM).build()
                    track = output
                    output?.play()
                }
            }
        }
        val generation = pgen
        val durationMs = (b.size + 47L) / 48L
        startAudioPlaybackWorker()
        // Never block the OkHttp WebSocket callback while receiving model audio.
        // Playback has its own worker; blocking here can delay later packets and
        // make an otherwise healthy stream sound fragmented.
        val queued = audioQueue.offer(generation to b)
        if (!queued) {
            android.util.Log.w("AloLiveService", "Live audio queue remained full; packet could not be queued")
            return
        }
        h.post {
            onSpeechState?.invoke(true)
            speechStop?.let { h.removeCallbacks(it) }
            val idle = Runnable { onSpeechState?.invoke(false) }
            speechStop = idle
            h.postDelayed(idle, (durationMs + 180L).coerceAtLeast(250L))
        }
        // Do not add a fixed delay for every packet: small packets would accumulate
        // extra mute time and make interruption feel increasingly unresponsive.
        muteUntil = maxOf(muteUntil, System.currentTimeMillis()) + durationMs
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
        run = false; ready = false; reconnecting = false; reconnectPending = false
        audioQueue.clear()
        sessionHandle = null; liveKey = ""; livePrefs = null
        try { AloSecrets.put(this, "liveSessionHandle", "") } catch (_: Exception) {}
        speechStop?.let { h.removeCallbacks(it) }
        speechStop = null
        h.post { onSpeechState?.invoke(false) }
        try { rec?.stop(); rec?.release() } catch (e: Exception) {}
        rec = null
        try { echoCanceler?.enabled = false; echoCanceler?.release() } catch (e: Exception) {}
        echoCanceler = null
        echoCancellationReady = false
        try { track?.stop(); track?.release() } catch (e: Exception) {}
        track = null
        try { ws?.close(1000, "bye") } catch (e: Exception) {}
        try { previousWs?.close(1000, "bye") } catch (e: Exception) {}
        ws = null; previousWs = null
        stopScreen()
        if (!quiet) say("⚪ লাইভ বন্ধ")
        try { stopForeground(Service.STOP_FOREGROUND_REMOVE) } catch (e: Exception) {}
        stopSelf()
    }

    override fun onDestroy() { if (run) stopAll(true); super.onDestroy() }
}