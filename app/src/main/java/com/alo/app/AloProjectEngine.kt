package com.alo.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.util.zip.ZipInputStream

/**
 * On-device project workspace. All AI paths are validated before writes.
 * Updates are staged and rolled back on failure so a bad response cannot
 * leave a half-updated project on disk.
 */
object AloProjectEngine {
    data class Project(val id: String, val title: String, val kind: String, val root: File, val files: List<File>)

    private data class SourceFile(val path: String, val content: String)

    private fun parseFiles(response: String): Pair<JSONObject, List<SourceFile>> {
        val start = response.indexOf('{')
        val end = response.lastIndexOf('}')
        if (start < 0 || end <= start) throw IllegalArgumentException("AI থেকে বৈধ project JSON পাওয়া যায়নি")
        val json = JSONObject(response.substring(start, end + 1))
        val array = json.optJSONArray("files") ?: throw IllegalArgumentException("প্রজেক্টে files তালিকা নেই")
        if (array.length() !in 1..20) throw IllegalArgumentException("প্রজেক্টে ১–২০টি ফাইল থাকতে হবে")
        val result = mutableListOf<SourceFile>()
        val seen = mutableSetOf<String>()
        var total = 0L
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: throw IllegalArgumentException("ফাইল #${i + 1} অবৈধ")
            val path = item.optString("path").replace('\\', '/').trim()
            val body = item.optString("content")
            validatePath(path)
            if (!seen.add(path)) throw IllegalArgumentException("একই ফাইল একাধিকবার এসেছে: $path")
            if (body.isBlank()) throw IllegalArgumentException("খালি ফাইল গ্রহণ করা হয়নি: $path")
            total += body.toByteArray(Charsets.UTF_8).size
            if (total > 1_500_000L) throw IllegalArgumentException("প্রজেক্টের মোট source ১.৫ MB ছাড়িয়েছে")
            result.add(SourceFile(path, body))
        }
        return json to result
    }

    private fun validatePath(path: String) {
        if (path.isBlank() || path.startsWith("/") || path.split('/').any { it == ".." || it.isBlank() } ||
            !path.matches(Regex("[A-Za-z0-9_./-]{1,180}"))) {
            throw IllegalArgumentException("নিরাপত্তার জন্য অবৈধ ফাইল path বাতিল করা হয়েছে")
        }
    }

    private fun targetFile(root: File, relative: String): File {
        validatePath(relative)
        val target = File(root, relative).canonicalFile
        if (!target.path.startsWith(root.canonicalPath + File.separator)) throw SecurityException("প্রজেক্টের বাইরে ফাইল লেখা যাবে না")
        return target
    }

    data class VersionSnapshot(val id: String, val file: File)

    private fun sourceFiles(root: File): List<File> =
        root.walkTopDown().filter { file ->
            file.isFile && file.name != "alo-project.json" &&
                !file.relativeTo(root).invariantSeparatorsPath.startsWith(".alo_versions/")
        }.toList()

    fun saveVersionSnapshot(project: Project): File {
        val dir = File(project.root, ".alo_versions")
        if (!dir.exists() && !dir.mkdirs()) throw IllegalStateException("Version history folder তৈরি হয়নি")
        val snapshot = File(dir, "${System.currentTimeMillis()}.zip")
        ZipOutputStream(FileOutputStream(snapshot)).use { out ->
            sourceFiles(project.root).forEach { file ->
                val relative = file.relativeTo(project.root).invariantSeparatorsPath
                out.putNextEntry(ZipEntry(relative))
                file.inputStream().use { it.copyTo(out) }
                out.closeEntry()
            }
        }
        dir.listFiles()?.filter { it.isFile && it.extension == "zip" }
            ?.sortedByDescending { it.nameWithoutExtension.toLongOrNull() ?: 0L }
            ?.drop(8)?.forEach { it.delete() }
        return snapshot
    }

    fun versionHistory(project: Project): List<VersionSnapshot> {
        val dir = File(project.root, ".alo_versions")
        return dir.listFiles()?.filter { it.isFile && it.extension == "zip" }
            ?.sortedByDescending { it.nameWithoutExtension.toLongOrNull() ?: 0L }
            ?.map { VersionSnapshot(it.nameWithoutExtension, it) } ?: emptyList()
    }

    fun restoreVersion(project: Project, selected: VersionSnapshot): Project {
        val versionsRoot = File(project.root, ".alo_versions").canonicalFile
        val chosen = selected.file.canonicalFile
        if (!chosen.path.startsWith(versionsRoot.path + File.separator) || !chosen.isFile) {
            throw SecurityException("অবৈধ Version Snapshot")
        }
        val currentBackup = saveVersionSnapshot(project)
        val stage = File(project.root.parentFile, ".${project.id}-restore-stage-${UUID.randomUUID()}")
        val backupStage = File(project.root.parentFile, ".${project.id}-restore-backup-${UUID.randomUUID()}")
        if (!stage.mkdirs() || !backupStage.mkdirs()) throw IllegalStateException("Restore staging folder তৈরি হয়নি")
        fun extract(zip: File, destination: File): List<File> {
            var total = 0L
            val extracted = mutableListOf<File>()
            ZipInputStream(zip.inputStream().buffered()).use { input ->
                while (true) {
                    val entry = input.nextEntry ?: break
                    val path = entry.name.replace('\\', '/')
                    validatePath(path)
                    val target = File(destination, path).canonicalFile
                    if (!target.path.startsWith(destination.canonicalPath + File.separator)) throw SecurityException("Snapshot path নিরাপদ নয়")
                    if (entry.isDirectory) target.mkdirs() else {
                        target.parentFile?.mkdirs()
                        target.outputStream().use { output ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                total += read
                                if (total > 1_500_000L) throw IllegalStateException("Snapshot ১.৫ MB সীমা ছাড়িয়েছে")
                                output.write(buffer, 0, read)
                            }
                        }
                        extracted.add(target)
                    }
                    input.closeEntry()
                }
            }
            return extracted
        }
        fun copyIntoRoot(files: List<File>, from: File) {
            files.forEach { source ->
                val relative = source.relativeTo(from).invariantSeparatorsPath
                val target = targetFile(project.root, relative)
                target.parentFile?.mkdirs()
                source.copyTo(target, overwrite = true)
            }
        }
        try {
            val staged = extract(chosen, stage)
            if (staged.isEmpty()) throw IllegalStateException("Version Snapshot ফাঁকা")
            val rollback = extract(currentBackup, backupStage)
            sourceFiles(project.root).forEach { it.delete() }
            copyIntoRoot(staged, stage)
            val metaFile = File(project.root, "alo-project.json")
            val meta = try { JSONObject(metaFile.readText()) } catch (_: Exception) { JSONObject() }
            meta.put("status", "version_restored").put("updated_at", System.currentTimeMillis())
                .put("file_count", sourceFiles(project.root).size)
            metaFile.writeText(meta.toString(2), Charsets.UTF_8)
            return project.copy(files = sourceFiles(project.root))
        } catch (e: Exception) {
            sourceFiles(project.root).forEach { it.delete() }
            copyIntoRoot(extract(currentBackup, backupStage), backupStage)
            throw e
        } finally {
            stage.deleteRecursively()
            backupStage.deleteRecursively()
        }
    }

    fun create(context: Context, title: String, kind: String, response: String,
               onFileWritten: ((Project, File, Int, Int) -> Unit)? = null): Project {
        val (json, sources) = parseFiles(response)
        val id = System.currentTimeMillis().toString()
        val base = File(context.filesDir, "alo_projects/$id")
        if (!base.mkdirs() && !base.isDirectory) throw IllegalStateException("প্রজেক্ট ফোল্ডার তৈরি হয়নি")
        val written = mutableListOf<File>()
        try {
            sources.forEachIndexed { index, source ->
                val target = targetFile(base, source.path)
                target.parentFile?.mkdirs()
                target.writeText(source.content, Charsets.UTF_8)
                written.add(target)
                val partial = Project(id, json.optString("project_name", title).take(100),
                    if (kind in setOf("website", "android", "game")) kind else safeKind(json.optString("kind", kind), kind), base, written.toList())
                onFileWritten?.invoke(partial, target, index + 1, sources.size)
            }
            val safeTitle = json.optString("project_name", title).take(100).ifBlank { title.take(100) }
            val actualKind = if (kind in setOf("website", "android", "game")) kind else safeKind(json.optString("kind", kind), kind)
            File(base, "alo-project.json").writeText(
                JSONObject().put("id", id).put("title", safeTitle).put("kind", actualKind)
                    .put("created_at", System.currentTimeMillis()).put("file_count", written.size)
                    .put("status", "source_created").toString(2), Charsets.UTF_8)
            context.getSharedPreferences("alo", Context.MODE_PRIVATE).edit().putString("active_project_id", id).apply()
            val created = Project(id, safeTitle, actualKind, base, written)
            saveVersionSnapshot(created)
            return created
        } catch (e: Exception) {
            base.deleteRecursively()
            throw e
        }
    }

    fun update(context: Context, project: Project, response: String,
               onFileWritten: ((Project, File, Int, Int) -> Unit)? = null): Project {
        val (_, sources) = parseFiles(response)
        saveVersionSnapshot(project)
        var total = sourceFiles(project.root).sumOf { it.length() }
        for (source in sources) {
            val target = targetFile(project.root, source.path)
            total += source.content.toByteArray(Charsets.UTF_8).size - if (target.exists()) target.length() else 0L
        }
        if (total > 1_500_000L) throw IllegalArgumentException("আপডেটের পর source ১.৫ MB ছাড়াবে")

        val nonce = UUID.randomUUID().toString()
        val staging = File(project.root.parentFile, ".${project.id}-stage-$nonce")
        val backup = File(project.root.parentFile, ".${project.id}-backup-$nonce")
        if (!staging.mkdirs() || !backup.mkdirs()) throw IllegalStateException("Update staging directory তৈরি হয়নি")
        val applied = mutableListOf<Pair<File, File?>>()
        try {
            sources.forEach { source ->
                val staged = File(staging, source.path)
                staged.parentFile?.mkdirs()
                staged.writeText(source.content, Charsets.UTF_8)
            }
            sources.forEachIndexed { index, source ->
                val target = targetFile(project.root, source.path)
                val staged = File(staging, source.path)
                val saved = if (target.exists()) File(backup, source.path).also { it.parentFile?.mkdirs() } else null
                if (saved != null && !target.renameTo(saved)) throw IllegalStateException("পুরোনো ফাইল backup করা যায়নি: ${source.path}")
                if (!target.parentFile!!.exists() && !target.parentFile!!.mkdirs()) {
                    if (saved != null) saved.renameTo(target)
                    throw IllegalStateException("ফোল্ডার তৈরি হয়নি: ${source.path}")
                }
                if (!staged.renameTo(target)) {
                    if (saved != null) saved.renameTo(target)
                    throw IllegalStateException("নতুন ফাইল বসানো যায়নি: ${source.path}")
                }
                applied.add(target to saved)
                val currentFiles = sourceFiles(project.root)
                onFileWritten?.invoke(project.copy(files = currentFiles), target, index + 1, sources.size)
            }
            val allFiles = sourceFiles(project.root)
            val metaFile = File(project.root, "alo-project.json")
            val meta = try { JSONObject(metaFile.readText()) } catch (_: Exception) {
                JSONObject().put("id", project.id).put("title", project.title).put("kind", project.kind)
            }
            meta.put("updated_at", System.currentTimeMillis()).put("file_count", allFiles.size).put("status", "source_updated")
            metaFile.writeText(meta.toString(2), Charsets.UTF_8)
            return project.copy(files = allFiles)
        } catch (e: Exception) {
            applied.asReversed().forEach { (target, saved) ->
                target.delete()
                if (saved != null && saved.exists()) {
                    target.parentFile?.mkdirs()
                    saved.renameTo(target)
                }
            }
            throw e
        } finally {
            staging.deleteRecursively()
            backup.deleteRecursively()
        }
    }

    private fun safeKind(value: String, fallback: String): String {
        val normalized = value.lowercase()
        return if (normalized in setOf("website", "android", "game", "software")) normalized else fallback
    }

    fun listProjects(context: Context): List<Project> {
        val parent = File(context.filesDir, "alo_projects")
        return parent.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.mapNotNull { dir ->
                try {
                    val meta = JSONObject(File(dir, "alo-project.json").readText())
                    val files = sourceFiles(dir)
                    Project(meta.optString("id", dir.name), meta.optString("title", "প্রজেক্ট"),
                        meta.optString("kind", "software"), dir, files)
                } catch (_: Exception) { null }
            }?.sortedByDescending { it.id.toLongOrNull() ?: 0L } ?: emptyList()
    }

    fun latest(context: Context): Project? {
        val projects = listProjects(context)
        if (projects.isEmpty()) return null
        val activeId = context.getSharedPreferences("alo", Context.MODE_PRIVATE).getString("active_project_id", null)
        return projects.firstOrNull { it.id == activeId } ?: projects.first()
    }

    /**
     * Wraps an HTML5 game in a real Android WebView project so it can be built as an installable APK.
     * Existing native Gradle projects are left untouched.
     */
    fun ensureAndroidWrapper(project: Project): Project {
        if (File(project.root, "settings.gradle.kts").exists() &&
            File(project.root, "app/build.gradle.kts").exists()) return project
        if (project.kind != "game") throw IllegalArgumentException("এই প্রজেক্টে Android Gradle structure নেই")
        saveVersionSnapshot(project)
        val selected = project.files.firstOrNull { it.relativeTo(project.root).invariantSeparatorsPath.equals("index.html", true) }
            ?: project.files.firstOrNull { it.relativeTo(project.root).invariantSeparatorsPath.equals("preview/index.html", true) }
            ?: project.files.firstOrNull { it.relativeTo(project.root).invariantSeparatorsPath.equals("www/index.html", true) }
            ?: throw IllegalStateException("Playable game index.html পাওয়া যায়নি")
        val selectedPath = selected.relativeTo(project.root).invariantSeparatorsPath
        val stripPrefix = when {
            selectedPath.startsWith("preview/") -> "preview/"
            selectedPath.startsWith("www/") -> "www/"
            else -> ""
        }
        val webRoot = File(project.root, "app/src/main/assets/www")
        if (!webRoot.exists() && !webRoot.mkdirs()) throw IllegalStateException("Game assets folder তৈরি হয়নি")
        project.files.forEach { source ->
            val original = source.relativeTo(project.root).invariantSeparatorsPath
            if (original == "alo-project.json" || original.startsWith("app/")) return@forEach
            val relative = if (stripPrefix.isNotBlank() && original.startsWith(stripPrefix)) original.removePrefix(stripPrefix) else original
            if (relative.isBlank() || relative.startsWith("/") || relative.split("/").any { it == ".." }) return@forEach
            val target = File(webRoot, relative).canonicalFile
            if (!target.path.startsWith(webRoot.canonicalPath + File.separator)) throw SecurityException("Game asset path নিরাপদ নয়")
            target.parentFile?.mkdirs()
            source.copyTo(target, overwrite = true)
        }
        val entry = File(webRoot, "index.html")
        if (!entry.exists() || entry.length() < 100L) {
            selected.copyTo(entry, overwrite = true)
        }
        val packageName = "com.alo.generated.p" + project.id.filter { it.isDigit() }
        val appLabel = project.title.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;").take(48)
        fun write(relative: String, content: String) {
            val target = File(project.root, relative)
            target.parentFile?.mkdirs()
            target.writeText(content, Charsets.UTF_8)
        }
        write("settings.gradle.kts", """
pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name = "ALOGame"
include(":app")
""".trimIndent())
        write("build.gradle.kts", """
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
}
""".trimIndent())
        write("app/build.gradle.kts", """
plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "$packageName"
    compileSdk = 34
    defaultConfig {
        applicationId = "$packageName"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
""".trimIndent())
        write("app/src/main/AndroidManifest.xml", """
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.INTERNET"/>
    <application android:label="$appLabel" android:icon="@drawable/alo_game_icon" android:roundIcon="@drawable/alo_game_icon" android:theme="@android:style/Theme.Material.Light.NoActionBar">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
    </application>
</manifest>
""".trimIndent())
        write("app/src/main/res/drawable/alo_game_icon.xml", """
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="48dp" android:height="48dp" android:viewportWidth="48" android:viewportHeight="48">
    <path android:fillColor="#5B35A8" android:pathData="M8,2h32a6,6 0,0 1,6 6v32a6,6 0,0 1,-6 6H8a6,6 0,0 1,-6 -6V8a6,6 0,0 1,6 -6z"/>
    <path android:fillColor="#FFFFFF" android:pathData="M13,16h22c4,0 6,3 7,7l2,9c1,4 -3,7 -6,4l-8,-6H18l-8,6c-3,3 -7,0 -6,-4l2,-9c1,-4 3,-7 7,-7z"/>
    <path android:fillColor="#5B35A8" android:pathData="M13,21h3v8h-3zM10.5,23.5h8v3h-8zM31,22a2,2 0,1 0,0.1 0zM36,27a2,2 0,1 0,0.1 0z"/>
</vector>
""".trimIndent())
        write("app/src/main/java/${packageName.replace('.', '/')}/MainActivity.kt", """
package $packageName

import android.app.Activity
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient

class MainActivity : Activity() {
    private lateinit var game: WebView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        game = WebView(this)
        game.settings.javaScriptEnabled = true
        game.settings.domStorageEnabled = true
        game.settings.allowFileAccess = true
        game.settings.allowContentAccess = true
        game.webViewClient = WebViewClient()
        setContentView(game)
        game.loadUrl("file:///android_asset/www/index.html")
    }
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (::game.isInitialized && game.canGoBack()) game.goBack() else super.onBackPressed()
    }
}
""".trimIndent())
        val allFiles = sourceFiles(project.root)
        val meta = try { JSONObject(File(project.root, "alo-project.json").readText()) } catch (_: Exception) {
            JSONObject().put("id", project.id).put("title", project.title).put("kind", project.kind)
        }
        meta.put("android_wrapper", "webview").put("status", "android_wrapper_ready")
            .put("file_count", allFiles.size).put("updated_at", System.currentTimeMillis())
        File(project.root, "alo-project.json").writeText(meta.toString(2), Charsets.UTF_8)
        return project.copy(files = allFiles)
    }

    fun packageZip(project: Project): File {
        val zip = File(project.root.parentFile, project.id + ".zip")
        ZipOutputStream(FileOutputStream(zip)).use { out ->
            sourceFiles(project.root).forEach { file ->
                val relative = file.relativeTo(project.root).invariantSeparatorsPath
                out.putNextEntry(ZipEntry(relative))
                file.inputStream().use { it.copyTo(out) }
                out.closeEntry()
            }
        }
        if (!zip.exists() || zip.length() == 0L) throw IllegalStateException("প্রজেক্ট ZIP তৈরি হয়নি")
        return zip
    }

    fun readFile(project: Project, file: File): String {
        if (!file.canonicalPath.startsWith(project.root.canonicalPath + File.separator)) throw SecurityException("অবৈধ project file")
        return file.readText(Charsets.UTF_8).take(60000)
    }

    fun previewHtml(project: Project): String? {
        val htmlFile = project.files.firstOrNull { it.relativeTo(project.root).invariantSeparatorsPath.equals("index.html", true) }
            ?: project.files.firstOrNull { it.relativeTo(project.root).invariantSeparatorsPath.equals("preview/index.html", true) }
            ?: project.files.firstOrNull { it.relativeTo(project.root).invariantSeparatorsPath.equals("www/index.html", true) }
            ?: return null
        var html = readFile(project, htmlFile)
        val htmlPath = htmlFile.relativeTo(project.root).invariantSeparatorsPath
        val parent = htmlPath.substringBeforeLast('/', "").let { if (it.isBlank()) "" else "\${it}/" }
        fun findLocal(reference: String): File? {
            val clean = reference.trim().trim('\'', '"').substringBefore('?').substringBefore('#')
            if (clean.isBlank() || clean.startsWith("http:", true) || clean.startsWith("https:", true) ||
                clean.startsWith("data:", true) || clean.startsWith("blob:", true) || clean.startsWith("//")) return null
            val normalized = ArrayDeque<String>()
            (parent + clean).split('/').forEach { part ->
                when (part) { "", "." -> Unit; ".." -> if (normalized.isNotEmpty()) normalized.removeLast(); else -> normalized.addLast(part) }
            }
            val relative = normalized.joinToString("/")
            return project.files.firstOrNull { it.relativeTo(project.root).invariantSeparatorsPath.equals(relative, true) }
                ?.takeIf { it.length() <= 2_000_000L }
        }
        fun dataUri(file: File): String {
            val mime = when (file.extension.lowercase(Locale.ROOT)) {
                "png" -> "image/png"; "jpg", "jpeg" -> "image/jpeg"; "webp" -> "image/webp"
                "gif" -> "image/gif"; "svg" -> "image/svg+xml"; "ico" -> "image/x-icon"
                "woff" -> "font/woff"; "woff2" -> "font/woff2"; "ttf" -> "font/ttf"; "otf" -> "font/otf"
                else -> "application/octet-stream"
            }
            return "data:$mime;base64," + android.util.Base64.encodeToString(file.readBytes(), android.util.Base64.NO_WRAP)
        }
        val linkRegex = Regex("<link\\b([^>]*?)href=[\"']([^\"']+)[\"']([^>]*)>", RegexOption.IGNORE_CASE)
        html = linkRegex.replace(html) { match ->
            val asset = findLocal(match.groupValues[2])
            if (asset != null && asset.extension.equals("css", true)) {
                var css = readFile(project, asset)
                val cssParent = asset.relativeTo(project.root).invariantSeparatorsPath.substringBeforeLast('/', "")
                css = Regex("url\\(([^)]+)\\)", RegexOption.IGNORE_CASE).replace(css) { urlMatch ->
                    val raw = urlMatch.groupValues[1].trim().trim('\'', '"')
                    val relative = (cssParent + "/" + raw.substringBefore('?').substringBefore('#')).split('/')
                    val stack = ArrayDeque<String>()
                    relative.forEach { part -> when (part) {
                        "", "." -> Unit
                        ".." -> if (stack.isNotEmpty()) stack.removeLast()
                        else -> stack.addLast(part)
                    } }
                    val imageFile = if (raw.startsWith("http", true) || raw.startsWith("data:", true) || raw.startsWith("//")) null
                        else project.files.firstOrNull { it.relativeTo(project.root).invariantSeparatorsPath.equals(stack.joinToString("/"), true) }?.takeIf { it.length() <= 2_000_000L }
                    if (imageFile != null) "url(\"" + dataUri(imageFile) + "\")" else urlMatch.value
                }
                "<style>\n$css\n</style>"
            } else match.value
        }
        val scriptRegex = Regex("<script\\b([^>]*?)src=[\"']([^\"']+)[\"']([^>]*)>\\s*</script>", RegexOption.IGNORE_CASE)
        html = scriptRegex.replace(html) { match ->
            val asset = findLocal(match.groupValues[2])
            if (asset != null && asset.extension.equals("js", true) && asset.length() <= 300_000L) {
                val source = readFile(project, asset).replace("</script>", "<\\/script>", ignoreCase = true)
                "<script\${match.groupValues[1]}\${match.groupValues[3]}>\n$source\n</script>"
            } else match.value
        }
        val mediaRegex = Regex("(\\b(?:src|poster)=['\"])([^'\"]+)(['\"])", RegexOption.IGNORE_CASE)
        html = mediaRegex.replace(html) { match ->
            val asset = findLocal(match.groupValues[2])
            if (asset != null) match.groupValues[1] + dataUri(asset) + match.groupValues[3] else match.value
        }
        return html.take(4_000_000)
    }
}
