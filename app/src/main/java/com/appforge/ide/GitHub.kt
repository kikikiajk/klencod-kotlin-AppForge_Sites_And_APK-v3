package com.appforge.ide

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class GitHubResult(
    val ok: Boolean,
    val url: String? = null,
    val msg: String
)

object GitHubClient {

    private const val API = "https://api.github.com"

    suspend fun runForProject(
        token: String,
        ownerInput: String,
        siteRepoInput: String,
        project: AppProject,
        subPathSite: Boolean = true
    ): GitHubResult = withContext(Dispatchers.IO) {
        try {
            if (token.isBlank()) {
                return@withContext GitHubResult(false, msg = "أدخل GitHub Token أولاً")
            }
            val owner = ownerInput.ifBlank { getUserLogin(token) }
                ?: return@withContext GitHubResult(false, msg = "تأكد من صحة التوكن")

            if (project.kind.isSite) {
                val repo = Templates.slugify(siteRepoInput.ifBlank { "html-sites" })
                if (!ensureRepo(token, owner, repo)) {
                    return@withContext GitHubResult(false, msg = "تعذر الوصول أو إنشاء المستودع $repo")
                }
                val htmlEntry = project.files.firstOrNull { it.path.endsWith(".html") } ?: project.files.first()
                val targetPath = if (subPathSite) "sites/${project.slug}/index.html" else "index.html"
                if (!putFile(token, owner, repo, targetPath, htmlEntry.content, "Publish HTML site ${project.name}")) {
                    return@withContext GitHubResult(false, msg = "فشل رفع ملف HTML")
                }
                ensurePages(token, owner, repo)
                val siteUrl = if (subPathSite) {
                    "https://$owner.github.io/$repo/sites/${project.slug}/"
                } else {
                    "https://$owner.github.io/$repo/"
                }
                GitHubResult(true, siteUrl, "تم إنشاء ونشر الموقع بنجاح")
            } else {
                val repo = Templates.slugify("app-${project.slug}")
                if (!ensureRepo(token, owner, repo)) {
                    return@withContext GitHubResult(false, msg = "تعذر إنشاء مستودع التطبيق $repo")
                }
                for (f in project.files) {
                    if (!putFile(token, owner, repo, f.path, f.content, "Push ${f.path}")) {
                        return@withContext GitHubResult(false, msg = "فشل رفع ${f.path}")
                    }
                }
                val actionsUrl = "https://github.com/$owner/$repo/actions"
                GitHubResult(true, actionsUrl, "تم الرفع وبدأ بناء APK في Actions")
            }
        } catch (e: Exception) {
            GitHubResult(false, msg = e.localizedMessage ?: "خطأ في الاتصال")
        }
    }

    private fun getUserLogin(token: String): String? {
        val res = http("GET", "$API/user", token, null)
        return if (res.first in 200..299) {
            JSONObject(res.second).optString("login").takeIf { it.isNotBlank() }
        } else null
    }

    private fun ensureRepo(token: String, owner: String, repo: String): Boolean {
        val chk = http("GET", "$API/repos/$owner/$repo", token, null)
        if (chk.first == 200) return true
        val body = JSONObject().apply {
            put("name", repo)
            put("private", false)
            put("auto_init", true)
        }
        val crt = http("POST", "$API/user/repos", token, body.toString())
        return crt.first in 200..299
    }

    private fun putFile(token: String, owner: String, repo: String, path: String, content: String, msg: String): Boolean {
        val url = "$API/repos/$owner/$repo/contents/$path"
        var sha: String? = null
        val get = http("GET", "$url?ref=main", token, null)
        if (get.first == 200) {
            sha = JSONObject(get.second).optString("sha").takeIf { it.isNotBlank() }
        }
        val b64 = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val body = JSONObject().apply {
            put("message", msg)
            put("content", b64)
            put("branch", "main")
            if (sha != null) put("sha", sha)
        }
        val put = http("PUT", url, token, body.toString())
        return put.first in 200..299
    }

    private fun ensurePages(token: String, owner: String, repo: String) {
        val url = "$API/repos/$owner/$repo/pages"
        val chk = http("GET", url, token, null)
        if (chk.first == 200) return
        val body = JSONObject().apply {
            put("source", JSONObject().apply {
                put("branch", "main")
                put("path", "/")
            })
        }
        http("POST", url, token, body.toString())
    }

    private fun http(method: String, urlStr: String, token: String, bodyStr: String?): Pair<Int, String> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            if (bodyStr != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        if (bodyStr != null) {
            conn.outputStream.use { it.write(bodyStr.toByteArray(Charsets.UTF_8)) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val txt = stream?.bufferedReader()?.use { it.readText() } ?: ""
        conn.disconnect()
        return code to txt
    }
}
