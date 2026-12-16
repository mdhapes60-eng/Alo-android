package com.alo.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * On-device project workspace. AI-produced files are validated, stored locally,
 * indexed and packaged without allowing path traversal outside the project root.
 */
object AloProjectEngine {
    data class Project(val id: String, val title: String, val kind: String, val root: File, val files: List<File>)

    fun create(context: Context, title: String, kind: String, response: String, onFileWritten: ((Project, File, Int, Int) -> Unit)? = null): Project {
        val start = response.indexOf('{')
        val end = response.lastIndexOf('}')
        if (start < 0 || end <= start) throw IllegalArgumentException("AI থেকে বৈধ project JSON পাওয়া যায়নি")
        val json = JSONObject(response.substring(start, end + 1))
        val filesJson = json.optJSONArray("files") ?: throw IllegalArgumentException("প্রজেক্টে files তালিকা নেই")
        if (filesJson.length() !in 1..20) throw IllegalArgumentException("প্রজেক্টে ১–২০টি ফাইল থাকতে হবে")
        val id = System.currentTimeMillis().toString()
        val base = File(context.filesDir, "alo_projects/$id")
        if (!base.mkdirs() && !base.isDirectory) throw IllegalStateException("প্রজেক্ট ফোল্ডার তৈরি হয়নি")
        val written = mutableListOf<File>()
        var total = 0L
        try {
            for (i in 0 until filesJson.length()) {
                val item = filesJson.optJSONObject(i) ?: continue
                val relative = item.optString("path").replace('\\', '/').trim()
                val content = item.optString("content")
                if (relative.isBlank() || relative.startsWith("/") || relative.split('/').any { it == ".." || it.isBlank() }) {
                    throw IllegalArgumentException("নিরাপত্তার জন্য অবৈধ ফাইল path বাতিল করা হয়েছে")
                }
                if (!relative.matches(Regex("[A-Za-z0-9_./-]{1,180}"))) throw IllegalArgumentException("ফাইলের নামে অসমর্থিত অক্ষর আছে")
                if (content.isBlank()) throw IllegalArgumentException("খালি ফাইল গ্রহণ করা হয়নি: $relative")
                total += content.toByteArray(Charsets.UTF_8).size
                if (total > 1_500_000L) throw IllegalArgumentException("প্রজেক্টের মোট source ১.৫ MB ছাড়িয়েছে")
                val target = File(base, relative).canonicalFile
                if (!target.path.startsWith(base.canonicalPath + File.separator)) throw IllegalArgumentException("প্রজেক্টের বাইরে ফাইল লেখা যাবে না")
                target.parentFile?.mkdirs()
                target.writeText(content, Charsets.UTF_8)
                written.add(target)
                val partial = Project(id, title.take(100), kind, base, written.toList())
                onFileWritten?.invoke(partial, target, written.size, filesJson.length())
            }
            if (written.isEmpty()) throw IllegalArgumentException("কোনো source file তৈরি হয়নি")
            val safeTitle = title.take(100)
            val actualKind = json.optString("kind", kind).lowercase().let {
                if (it in setOf("website", "android", "game", "software")) it else kind
            }
            val meta = JSONObject().put("id", id).put("title", safeTitle)
                .put("kind", actualKind).put("created_at", System.currentTimeMillis())
                .put("file_count", written.size).put("status", "source_created")
            File(base, "alo-project.json").writeText(meta.toString(2), Charsets.UTF_8)
            return Project(id, safeTitle, actualKind, base, written)
        } catch (e: Exception) {
            base.deleteRecursively()
            throw e
        }
    }


    fun update(context: Context, project: Project, response: String, onFileWritten: ((Project, File, Int, Int) -> Unit)? = null): Project {
        val start = response.indexOf('{')
        val end = response.lastIndexOf('}')
        if (start < 0 || end <= start) throw IllegalArgumentException("AI থেকে বৈধ update JSON পাওয়া যায়নি")
        val json = JSONObject(response.substring(start, end + 1))
        val filesJson = json.optJSONArray("files") ?: throw IllegalArgumentException("update JSON-এ files নেই")
        if (filesJson.length() !in 1..20) throw IllegalArgumentException("update-এ ১–২০টি ফাইল থাকতে হবে")
        var total = project.root.walkTopDown().filter { it.isFile && it.name != "alo-project.json" }.sumOf { it.length() }
        val touched = mutableSetOf<String>()
        for (i in 0 until filesJson.length()) {
            val item = filesJson.optJSONObject(i) ?: continue
            val relative = item.optString("path").replace('\\', '/').trim()
            val content = item.optString("content")
            if (relative.isBlank() || relative.startsWith("/") || relative.split('/').any { it == ".." || it.isBlank() } ||
                !relative.matches(Regex("[A-Za-z0-9_./-]{1,180}"))) throw IllegalArgumentException("Update-এ অবৈধ ফাইল path")
            if (content.isBlank()) throw IllegalArgumentException("খালি ফাইল update করা যাবে না: " + relative)
            if (!touched.add(relative)) throw IllegalArgumentException("একই ফাইল একাধিকবার এসেছে: " + relative)
            val target = File(project.root, relative).canonicalFile
            if (!target.path.startsWith(project.root.canonicalPath + File.separator)) throw SecurityException("প্রজেক্টের বাইরে লেখা যাবে না")
            total += content.toByteArray(Charsets.UTF_8).size - if (target.exists()) target.length() else 0L
            if (total > 1_500_000L) throw IllegalArgumentException("আপডেটের পর source ১.৫ MB ছাড়াবে")
            target.parentFile?.mkdirs()
            target.writeText(content, Charsets.UTF_8)
            val partialFiles = project.root.walkTopDown().filter { it.isFile && it.name != "alo-project.json" }.toList()
            onFileWritten?.invoke(project.copy(files = partialFiles), target, i + 1, filesJson.length())
        }
        val allFiles = project.root.walkTopDown().filter { it.isFile && it.name != "alo-project.json" }.toList()
        if (allFiles.isEmpty()) throw IllegalStateException("Update-এর পর কোনো source নেই")
        val metaFile = File(project.root, "alo-project.json")
        val meta = JSONObject(metaFile.readText()).put("updated_at", System.currentTimeMillis())
            .put("file_count", allFiles.size).put("status", "source_updated")
        metaFile.writeText(meta.toString(2), Charsets.UTF_8)
        return project.copy(files = allFiles)
    }

    fun latest(context: Context): Project? {
        val parent = File(context.filesDir, "alo_projects")
        val dir = parent.listFiles()?.filter { it.isDirectory }?.maxByOrNull { it.name.toLongOrNull() ?: 0L } ?: return null
        val meta = try { JSONObject(File(dir, "alo-project.json").readText()) } catch (_: Exception) { return null }
        val files = dir.walkTopDown().filter { it.isFile && it.name != "alo-project.json" }.toList()
        return Project(meta.optString("id", dir.name), meta.optString("title", "প্রজেক্ট"),
            meta.optString("kind", "software"), dir, files)
    }

    fun packageZip(project: Project): File {
        val zip = File(project.root.parentFile, project.id + ".zip")
        ZipOutputStream(FileOutputStream(zip)).use { out ->
            project.root.walkTopDown().filter { it.isFile }.forEach { file ->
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
        return file.readText(Charsets.UTF_8).take(12000)
    }

    fun previewHtml(project: Project): String? {
        val file = project.files.firstOrNull { it.relativeTo(project.root).invariantSeparatorsPath.equals("index.html", true) }
            ?: project.files.firstOrNull { it.relativeTo(project.root).invariantSeparatorsPath.equals("preview/index.html", true) }
            ?: project.files.firstOrNull { it.relativeTo(project.root).invariantSeparatorsPath.equals("www/index.html", true) }
            ?: return null
        var html = readFile(project, file)
        val css = project.files.firstOrNull { it.name.equals("style.css", true) || it.name.equals("preview.css", true) }?.let { readFile(project, it) }
        val js = project.files.firstOrNull { it.name.equals("app.js", true) }
            ?: project.files.firstOrNull { it.name.equals("game.js", true) }
            ?: project.files.firstOrNull { it.name.equals("preview.js", true) }
        if (!css.isNullOrBlank()) {
            html = html.replace(Regex("<link[^>]+href=[\"']style\\.css[\"'][^>]*>", RegexOption.IGNORE_CASE),
                "<style>\n$css\n</style>")
        }
        if (js != null) {
            val source = readFile(project, js).replace("</script>", "<\\/script>", ignoreCase = true)
            html = html.replace(Regex("<script[^>]+src=[\"'](?:app|game)\\.js[\"'][^>]*>\\s*</script>", RegexOption.IGNORE_CASE),
                "<script>\n$source\n</script>")
        }
        return html
    }
}
