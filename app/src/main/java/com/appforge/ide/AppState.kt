package com.appforge.ide

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

enum class ProjectKind(
    val label: String,
    val isSite: Boolean
) {
    HTML_SITE("إنشاء موقع HTML (رابط مباشر)", true),
    HTML_APK("تطبيق HTML -> APK", false),
    KOTLIN_APK("تطبيق Kotlin -> APK", false),
    JAVA_APK("تطبيق Java -> APK", false),
    FLUTTER_APK("تطبيق Flutter -> APK", false)
}

data class ProjectEntry(
    val path: String,
    var content: String
)

data class AppProject(
    val id: String,
    val name: String,
    val slug: String,
    val kind: ProjectKind,
    val files: MutableList<ProjectEntry>,
    var outputUrl: String? = null
)

class AppState(context: Context) {
    private val prefs = context.getSharedPreferences("appforge_prefs", Context.MODE_PRIVATE)

    var token by mutableStateOf(prefs.getString("token", "") ?: "")
    var owner by mutableStateOf(prefs.getString("owner", "") ?: "")
    var siteRepo by mutableStateOf(prefs.getString("site_repo", "html-sites") ?: "html-sites")

    var tabIndex by mutableStateOf(0)
    var activeProject by mutableStateOf<AppProject?>(null)
    var activeFileIndex by mutableStateOf(0)

    var busy by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
    var error by mutableStateOf<String?>(null)

    val projects = mutableStateListOf<AppProject>()

    init {
        loadFromPrefs()
        if (projects.isEmpty()) {
            projects.add(Templates.newProject("موقعي", ProjectKind.HTML_SITE))
            projects.add(Templates.newProject("تطبيقي", ProjectKind.HTML_APK))
            saveToPrefs()
        }
        activeProject = projects.firstOrNull()
    }

    fun saveTokenSettings(newToken: String, newOwner: String, newSiteRepo: String) {
        token = newToken.trim()
        owner = newOwner.trim()
        siteRepo = newSiteRepo.trim().ifEmpty { "html-sites" }
        prefs.edit()
            .putString("token", token)
            .putString("owner", owner)
            .putString("site_repo", siteRepo)
            .apply()
        message = "تم حفظ التوكن والإعدادات"
        error = null
    }

    fun addProject(name: String, kind: ProjectKind) {
        val proj = Templates.newProject(name, kind)
        projects.add(0, proj)
        activeProject = proj
        activeFileIndex = 0
        saveToPrefs()
        tabIndex = 1
    }

    fun updateFile(text: String) {
        val proj = activeProject ?: return
        if (activeFileIndex in proj.files.indices) {
            proj.files[activeFileIndex] = proj.files[activeFileIndex].copy(content = text)
            val idx = projects.indexOfFirst { it.id == proj.id }
            if (idx >= 0) projects[idx] = proj
            saveToPrefs()
        }
    }

    fun setProjectOutputUrl(projectId: String, url: String) {
        val idx = projects.indexOfFirst { it.id == projectId }
        if (idx >= 0) {
            val updated = projects[idx].copy(outputUrl = url)
            projects[idx] = updated
            if (activeProject?.id == projectId) activeProject = updated
            saveToPrefs()
        }
    }

    fun importHtml(fileName: String, htmlText: String, makeApk: Boolean) {
        val clean = fileName.substringBeforeLast(".").ifBlank { "site" }
        val proj = activeProject
        if (proj != null && (proj.kind == ProjectKind.HTML_SITE || proj.kind == ProjectKind.HTML_APK)) {
            val targetIdx = proj.files.indexOfFirst { it.path.endsWith(".html") }
            if (targetIdx >= 0) {
                proj.files[targetIdx] = proj.files[targetIdx].copy(content = htmlText)
                activeFileIndex = targetIdx
            } else {
                proj.files.add(0, ProjectEntry("index.html", htmlText))
                activeFileIndex = 0
            }
            saveToPrefs()
            message = "تم تحميل الملف $fileName"
        } else {
            val kind = if (makeApk) ProjectKind.HTML_APK else ProjectKind.HTML_SITE
            val created = Templates.newProject(clean, kind)
            val htmlIdx = created.files.indexOfFirst { it.path.endsWith(".html") }
            if (htmlIdx >= 0) created.files[htmlIdx] = created.files[htmlIdx].copy(content = htmlText)
            projects.add(0, created)
            activeProject = created
            activeFileIndex = htmlIdx.coerceAtLeast(0)
            saveToPrefs()
            message = "تم إنشاء مشروع من $fileName"
        }
        tabIndex = 1
    }

    private fun saveToPrefs() {
        try {
            val arr = JSONArray()
            for (p in projects) {
                val fArr = JSONArray()
                for (f in p.files) {
                    fArr.put(JSONObject().apply {
                        put("path", f.path)
                        put("content", f.content)
                    })
                }
                arr.put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("slug", p.slug)
                    put("kind", p.kind.name)
                    put("files", fArr)
                    put("outputUrl", p.outputUrl ?: "")
                })
            }
            prefs.edit().putString("projects_data", arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun loadFromPrefs() {
        try {
            val raw = prefs.getString("projects_data", null) ?: return
            val arr = JSONArray(raw)
            projects.clear()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val kind = runCatching { ProjectKind.valueOf(o.getString("kind")) }
                    .getOrDefault(ProjectKind.HTML_SITE)
                val fArr = o.getJSONArray("files")
                val list = mutableListOf<ProjectEntry>()
                for (j in 0 until fArr.length()) {
                    val fo = fArr.getJSONObject(j)
                    list.add(ProjectEntry(fo.getString("path"), fo.getString("content")))
                }
                projects.add(
                    AppProject(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        slug = o.getString("slug"),
                        kind = kind,
                        files = list,
                        outputUrl = o.optString("outputUrl", "").takeIf { it.isNotBlank() }
                    )
                )
            }
        } catch (_: Exception) {
        }
    }
}
