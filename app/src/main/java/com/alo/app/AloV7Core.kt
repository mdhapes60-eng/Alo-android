package com.alo.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import org.json.JSONArray
import org.json.JSONObject

/**
 * ALO V7 local agent data layer. Keeps task history, routines, skills,
 * permission scopes, reversible routine changes and device diagnostics on-device.
 */
class AloV7Core(private val context: Context) {
    private val store = context.getSharedPreferences("alo_v7", Context.MODE_PRIVATE)
    private val app = context.getSharedPreferences("alo", Context.MODE_PRIVATE)

    private fun array(key: String): JSONArray = try { JSONArray(store.getString(key, "[]")) } catch (_: Exception) { JSONArray() }
    private fun save(key: String, value: JSONArray) { store.edit().putString(key, value.toString()).apply() }

    fun recordTask(title: String, status: String, detail: String = "") {
        val a = array("tasks")
        a.put(JSONObject().put("title", title.take(240)).put("status", status.take(40))
            .put("detail", detail.take(1200)).put("at", System.currentTimeMillis()))
        while (a.length() > 250) a.remove(0)
        save("tasks", a)
    }

    fun taskHistory(): List<JSONObject> {
        val a = array("tasks")
        return (a.length() - 1 downTo 0).mapNotNull { i -> try { a.getJSONObject(i) } catch (_: Exception) { null } }
    }

    fun addMemory(value: String) {
        val v = value.trim().take(500)
        if (v.isBlank()) return
        val a = array("memory")
        if ((0 until a.length()).any { a.optString(it).equals(v, true) }) return
        a.put(v)
        while (a.length() > 150) a.remove(0)
        save("memory", a)
    }

    fun memories(): List<String> {
        val a = array("memory")
        return (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
    }

    fun clearMemories() { save("memory", JSONArray()) }

    fun grantScope(scope: String, durationHours: Int = 24) {
        store.edit().putLong("scope_" + scope, System.currentTimeMillis() + durationHours.coerceIn(1, 720) * 3600000L).apply()
    }

    fun hasScope(scope: String): Boolean = store.getLong("scope_" + scope, 0L) > System.currentTimeMillis()

    fun saveSkill(name: String, instruction: String) {
        val key = name.trim().take(60)
        val value = instruction.trim().take(1200)
        if (key.isBlank() || value.isBlank()) return
        val a = array("skills")
        val item = JSONObject().put("name", key).put("instruction", value)
        var replaced = false
        for (i in 0 until a.length()) {
            if (a.optJSONObject(i)?.optString("name")?.equals(key, true) == true) {
                a.put(i, item); replaced = true; break
            }
        }
        if (!replaced) a.put(item)
        save("skills", a)
    }

    fun skills(): List<JSONObject> {
        val a = array("skills")
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }

    fun addJob(title: String, detail: String = ""): String {
        val id = System.currentTimeMillis().toString()
        val a = array("jobs")
        a.put(JSONObject().put("id", id).put("title", title.take(160)).put("detail", detail.take(500))
            .put("status", "queued").put("at", System.currentTimeMillis()))
        while (a.length() > 100) a.remove(0)
        save("jobs", a)
        return id
    }

    fun updateJob(id: String, status: String, detail: String = "") {
        val a = array("jobs")
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            if (o.optString("id") == id) {
                o.put("status", status.take(40))
                if (detail.isNotBlank()) o.put("detail", detail.take(500))
                break
            }
        }
        save("jobs", a)
    }

    fun saveRoutine(title: String, instruction: String, triggerAt: Long, daily: Boolean): String {
        val id = (System.currentTimeMillis() and 0x7fffffffL).toInt()
        val item = JSONObject().put("id", id).put("title", title.take(100))
            .put("instruction", instruction.take(500)).put("at", triggerAt).put("daily", daily)
        val a = array("routines")
        a.put(item); save("routines", a)
        scheduleRoutine(id, title, instruction, triggerAt, daily)
        store.edit().putString("undo_type", "remove_routine").putInt("undo_id", id)
            .putString("undo_label", "রুটিন: $title").apply()
        recordTask("রুটিন তৈরি: $title", "scheduled", instruction)
        return id.toString()
    }

    private fun scheduleRoutine(id: Int, title: String, instruction: String, at: Long, daily: Boolean) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AloRoutineReceiver::class.java)
            .putExtra("id", id).putExtra("title", title).putExtra("instruction", instruction)
            .putExtra("daily", daily).putExtra("scheduled_at", at)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
        val pi = PendingIntent.getBroadcast(context, id, intent, flags)
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.coerceAtLeast(System.currentTimeMillis() + 1000), pi)
    }

    fun rescheduleRoutines() {
        val now = System.currentTimeMillis()
        for (item in routines()) {
            val id = item.optInt("id")
            val title = item.optString("title")
            val instruction = item.optString("instruction")
            val daily = item.optBoolean("daily")
            var at = item.optLong("at")
            if (daily) {
                val next = java.util.Calendar.getInstance().apply {
                    timeInMillis = at
                    while (timeInMillis <= now) add(java.util.Calendar.DAY_OF_YEAR, 1)
                }.timeInMillis
                scheduleRoutine(id, title, instruction, next, true)
            } else if (at > now) {
                scheduleRoutine(id, title, instruction, at, false)
            }
        }
    }

    fun routines(): List<JSONObject> {
        val a = array("routines")
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }

    fun undoLast(): String {
        val type = store.getString("undo_type", "") ?: ""
        if (type == "remove_routine") {
            val id = store.getInt("undo_id", -1)
            val a = array("routines")
            val next = JSONArray()
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                if (o.optInt("id") != id) next.put(o)
            }
            save("routines", next)
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
            PendingIntent.getBroadcast(context, id, Intent(context, AloRoutineReceiver::class.java), flags)?.let { alarm.cancel(it) }
            store.edit().remove("undo_type").remove("undo_id").apply()
            recordTask("শেষ রুটিন বাতিল", "undone", store.getString("undo_label", "") ?: "")
            return "শেষ তৈরি করা রুটিন বাতিল করা হয়েছে।"
        }
        return "এখনো ফিরিয়ে নেওয়ার মতো কোনো সমর্থিত কাজ নেই।"
    }

    fun setProvider(provider: String) { app.edit().putString("v7_provider", provider).apply() }
    fun provider(): String = app.getString("v7_provider", "auto") ?: "auto"

    fun deviceStatus(): String {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
        val stats = StatFs(Environment.getDataDirectory().path)
        val freeMb = stats.availableBlocksLong * stats.blockSizeLong / (1024L * 1024L)
        val totalMb = stats.blockCountLong * stats.blockSizeLong / (1024L * 1024L)
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = if (Build.VERSION.SDK_INT >= 23) {
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            when {
                caps == null -> "অফলাইন"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi‑Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "মোবাইল ডেটা"
                else -> "সংযুক্ত"
            }
        } else "অজানা"
        return "ব্যাটারি: ${if (pct >= 0) "$pct%" else "তথ্য নেই"}\nস্টোরেজ: ${freeMb}MB ফাঁকা / ${totalMb}MB\nনেটওয়ার্ক: $net\nAndroid: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    }

    fun diagnostics(): String {
        val issues = mutableListOf<String>()
        val hasAnyProvider = listOf("groq", "key", "openai", "claude", "xai", "openrouter")
            .any { !app.getString(it, "").isNullOrBlank() }
        if (!hasAnyProvider) issues.add("কোনো সমর্থিত AI provider-এর API key সেট করা নেই")
        if (AloAccess.inst == null) issues.add("Accessibility ফোন কন্ট্রোল বন্ধ")
        if (Build.VERSION.SDK_INT >= 23 && !android.provider.Settings.canDrawOverlays(context)) issues.add("অন্য অ্যাপের উপর দেখানোর অনুমতি বন্ধ")
        val permissions = listOf(
            "android.permission.RECORD_AUDIO" to "মাইক্রোফোন",
            "android.permission.SEND_SMS" to "SMS পাঠানো",
            "android.permission.CALL_PHONE" to "ফোন কল",
            "android.permission.READ_CONTACTS" to "কন্টাক্ট পড়া"
        )
        permissions.forEach { (permission, label) ->
            if (context.checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                issues.add("$label অনুমতি বন্ধ")
            }
        }
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) issues.add("নোটিফিকেশন অনুমতি বন্ধ")
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        if (level in 0..14) issues.add("ব্যাটারি কম; ব্যাকগ্রাউন্ড রুটিন দেরি হতে পারে")
        return if (issues.isEmpty()) "স্থানীয় পরীক্ষা: API key, Accessibility ও নোটিফিকেশন সেটআপে দৃশ্যমান সমস্যা নেই। API-র বাস্তব সংযোগ আলাদা পরীক্ষা করতে হবে।"
        else issues.distinct().joinToString("\n") { "• $it" }
    }

    fun report(): String {
        val tasks = taskHistory()
        val done = tasks.count { it.optString("status") == "done" }
        val failed = tasks.count { it.optString("status") == "failed" }
        val queued = array("jobs").let { a -> (0 until a.length()).count { a.optJSONObject(it)?.optString("status") in listOf("queued", "running", "paused") } }
        return "ALO V7 কাজের রিপোর্ট\nমোট রেকর্ড: ${tasks.size}\nসম্পন্ন: $done\nব্যর্থ: $failed\nঅপেক্ষমাণ/চলমান কাজ: $queued\nসক্রিয় রুটিন: ${routines().size}\nসংরক্ষিত দক্ষতা: ${skills().size}\nসংরক্ষিত স্মৃতি: ${memories().size}\n\n${deviceStatus()}"
    }
}

class AloRoutineReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("id", 0)
        val title = intent.getStringExtra("title") ?: "আলোর রুটিন"
        val instruction = intent.getStringExtra("instruction") ?: "তোমার নির্ধারিত কাজের সময় হয়েছে।"
        val daily = intent.getBooleanExtra("daily", false)
        val scheduledAt = intent.getLongExtra("scheduled_at", System.currentTimeMillis())
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("alo_routines", "আলোর রুটিন", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, id, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("alo_routine_task", instruction),
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        val n = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, "alo_routines") else Notification.Builder(context)
        n.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(instruction)
            .setStyle(Notification.BigTextStyle().bigText(instruction)).setContentIntent(open).setAutoCancel(true)
        nm.notify(id, n.build())
        AloV7Core(context).recordTask("রুটিন নোটিফিকেশন: $title", "notified", instruction)
        if (daily) {
            val next = java.util.Calendar.getInstance().apply {
                timeInMillis = scheduledAt
                do { add(java.util.Calendar.DAY_OF_YEAR, 1) }
                while (timeInMillis <= System.currentTimeMillis())
            }.timeInMillis
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val repeat = Intent(context, AloRoutineReceiver::class.java).putExtra("id", id)
                .putExtra("title", title).putExtra("instruction", instruction)
                .putExtra("daily", true).putExtra("scheduled_at", next)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, PendingIntent.getBroadcast(context, id, repeat, flags))
        }
    }
}


class AloBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) AloV7Core(context).rescheduleRoutines()
    }
}


class AloTaskService : android.app.Service() {
    override fun onBind(intent: Intent?): android.os.IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") {
            stopForeground(android.app.Service.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel("alo_tasks", "আলোর ব্যাকগ্রাউন্ড কাজ", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(this, 780, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "alo_tasks") else Notification.Builder(this)
        val notification = builder.setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentTitle("আলো কাজ করছে")
            .setContentText("তোমার অনুমোদিত বহু-ধাপের কাজ চলমান।")
            .setContentIntent(open).setOngoing(true).build()
        startForeground(8, notification)
        return START_STICKY
    }
}
