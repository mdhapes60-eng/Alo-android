package com.alo.app

import java.io.File

/** Deterministic pre-build checks; reports concrete evidence instead of claiming visual/device testing. */
object AloQualityInspector {
    data class Report(val score: Int, val passed: Boolean, val checks: List<String>, val issues: List<String>) {
        fun summary(): String = buildString {
            append("Quality score: ").append(score).append("/100")
            checks.forEach { append("\n✓ ").append(it) }
            issues.forEach { append("\n⚠ ").append(it) }
        }
    }

    fun inspect(project: AloProjectEngine.Project): Report {
        val checks = mutableListOf<String>()
        val issues = mutableListOf<String>()
        val files = project.files.filter { it.isFile && it.name != "alo-project.json" }
        if (files.isEmpty()) return Report(0, false, emptyList(), listOf("Project-এ কোনো source file নেই"))
        checks.add("${files.size}টি source file পাওয়া গেছে")
        val empty = files.filter { it.length() == 0L }
        if (empty.isEmpty()) checks.add("সব source file non-empty") else issues.add("খালি file: " + empty.take(5).joinToString { it.name })
        val unsafe = files.filter {
            val path = it.relativeTo(project.root).invariantSeparatorsPath
            path.startsWith("/") || path.split("/").any { part -> part == ".." }
        }
        if (unsafe.isEmpty()) checks.add("সব file path project root-এর ভেতরে") else issues.add("অসুরক্ষিত file path পাওয়া গেছে")
        val content = files.associateBy { it.relativeTo(project.root).invariantSeparatorsPath }
        val html = content.entries.firstOrNull { it.key.equals("index.html", true) }?.value
            ?: content.entries.firstOrNull { it.key.equals("preview/index.html", true) }?.value
            ?: content.entries.firstOrNull { it.key.equals("www/index.html", true) }?.value

        when (project.kind) {
            "website" -> inspectWeb(html, files, checks, issues, "Website")
            "game" -> {
                if (html != null) inspectGame(html, files, checks, issues)
                val gradle = content.keys.any { it.equals("settings.gradle.kts", true) } &&
                    content.keys.any { it.equals("app/build.gradle.kts", true) }
                if (gradle) checks.add("Android Gradle project structure পাওয়া গেছে")
                else if (html == null) issues.add("Game-এর playable HTML বা Android Gradle project পাওয়া যায়নি")
            }
            "android" -> {
                val required = listOf("settings.gradle.kts", "app/build.gradle.kts", "app/src/main/AndroidManifest.xml")
                required.forEach { path ->
                    if (content.keys.any { it.equals(path, true) }) checks.add("$path আছে")
                    else issues.add("প্রয়োজনীয় Android file নেই: $path")
                }
                if (content.keys.any { it.endsWith(".kt", true) && it.contains("app/src/main/") })
                    checks.add("Android Kotlin source পাওয়া গেছে")
                else issues.add("app/src/main-এর মধ্যে Kotlin source নেই")
                if (html != null) checks.add("Visual Mirror HTML পাওয়া গেছে") else issues.add("Live Visual Mirror-এর index.html নেই")
            }
            else -> if (html != null) inspectWeb(html, files, checks, issues, "Software Preview")
        }

        val placeholderFiles = files.filter { file ->
            val text = try { file.readText(Charsets.UTF_8).take(250000) } catch (_: Exception) { "" }
            Regex("lorem ipsum|TODO|coming soon|placeholder screen", RegexOption.IGNORE_CASE).containsMatchIn(text)
        }
        if (placeholderFiles.isEmpty()) checks.add("সাধারণ placeholder/TODO text পাওয়া যায়নি")
        else issues.add("placeholder/TODO থাকতে পারে: " + placeholderFiles.take(4).joinToString { it.name })

        val score = ((checks.size * 100) / (checks.size + issues.size).coerceAtLeast(1)).coerceIn(0, 100)
        return Report(score, issues.isEmpty(), checks, issues)
    }

    private fun inspectWeb(file: File?, files: List<File>, checks: MutableList<String>, issues: MutableList<String>, label: String) {
        if (file == null) { issues.add("$label-এর index.html নেই"); return }
        val html = try { file.readText(Charsets.UTF_8).take(500000) } catch (_: Exception) { "" }
        if (html.length > 500) checks.add("$label HTML source পর্যাপ্ত আকারের")
        else issues.add("$label HTML খুব ছোট বা অসম্পূর্ণ")
        if (Regex("<body\\b", RegexOption.IGNORE_CASE).containsMatchIn(html)) checks.add("$label body element আছে")
        else issues.add("$label body element পাওয়া যায়নি")
        val visibleSource = html.replace(Regex("<script\\b[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<style\\b[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
        val visibleText = Regex("<[^>]+>").replace(visibleSource, " ").replace(Regex("\\s+"), " ").trim()
        if (visibleText.length > 80) checks.add("$label-এ বাস্তব visible text/content আছে")
        else issues.add("$label page-এ পর্যাপ্ত visible content নেই")
        val buttons = Regex("<button\\b", RegexOption.IGNORE_CASE).findAll(html).count()
        val scriptSource = files.filter { it.extension.equals("js", true) }.take(12)
            .joinToString("\\n") { try { it.readText(Charsets.UTF_8).take(120000) } catch (_: Exception) { "" } }
        val handlers = Regex("onclick\\s*=|addEventListener\\s*\\(|onSubmit\\s*=", RegexOption.IGNORE_CASE)
            .containsMatchIn(html + "\\n" + scriptSource)
        if (buttons == 0 || handlers) checks.add("Button interaction-এর handler evidence পাওয়া গেছে")
        else issues.add("${buttons}টি button আছে কিন্তু HTML/JavaScript handler evidence পাওয়া যায়নি")
        if (Regex("viewport", RegexOption.IGNORE_CASE).containsMatchIn(html)) checks.add("Mobile viewport meta tag আছে")
        else issues.add("Responsive mobile viewport meta tag নেই")
    }

    private fun inspectGame(file: File, files: List<File>, checks: MutableList<String>, issues: MutableList<String>) {
        val html = try { file.readText(Charsets.UTF_8).take(500000) } catch (_: Exception) { "" }
        val scripts = files.filter { it.extension.equals("js", true) }.take(12)
            .joinToString("\\n") { try { it.readText(Charsets.UTF_8).take(120000) } catch (_: Exception) { "" } }
        val all = html + "\\n" + scripts
        if (Regex("<canvas\\b|game-container|game-root", RegexOption.IGNORE_CASE).containsMatchIn(all))
            checks.add("Game rendering surface পাওয়া গেছে")
        else issues.add("Game canvas বা gameplay root নেই")
        val features = listOf("start", "score", "restart").count { Regex(it, RegexOption.IGNORE_CASE).containsMatchIn(all) }
        if (features >= 2) checks.add("Start/Score/Restart gameplay control-এর evidence পাওয়া গেছে")
        else issues.add("Start, Score ও Restart control-এর পর্যাপ্ত evidence নেই")
    }
}
