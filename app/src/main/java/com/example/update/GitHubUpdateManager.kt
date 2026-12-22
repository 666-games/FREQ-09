package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object NeedsRepoSetup : UpdateStatus
    data object Checking : UpdateStatus
    data class UpToDate(val checkedAt: String, val remoteVersion: String) : UpdateStatus
    data class UpdateAvailable(
        val version: String,
        val notes: String,
        val downloadUrl: String,
        val isDirectApk: Boolean
    ) : UpdateStatus
    data class Error(val message: String) : UpdateStatus
}

class GitHubUpdateManager {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val repoRegex = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")

    private val _status = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)
    val status: StateFlow<UpdateStatus> = _status.asStateFlow()

    fun sanitizeRepo(raw: String): String {
        val cleaned = raw.trim()
            .removePrefix("https://www.github.com/")
            .removePrefix("http://www.github.com/")
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .substringBefore("?")
            .substringBefore("#")
            .trim('/')
        val parts = cleaned.split("/").filter { it.isNotBlank() }
        return if (parts.size >= 2) {
            "${parts[0]}/${parts[1].removeSuffix(".git")}"
        } else {
            cleaned.removeSuffix(".git")
        }
    }

    fun isValidRepo(raw: String): Boolean = repoRegex.matches(sanitizeRepo(raw))

    suspend fun checkForUpdates(rawRepo: String, userInitiated: Boolean = false) {
        val repo = sanitizeRepo(rawRepo)
        if (repo.isEmpty()) {
            _status.value = UpdateStatus.NeedsRepoSetup
            return
        }
        if (!isValidRepo(repo)) {
            if (userInitiated) {
                _status.value = UpdateStatus.Error("Неверный формат репозитория. Пример: user/freq-nine")
            }
            return
        }

        _status.value = UpdateStatus.Checking
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url("https://api.github.com/repos/$repo/releases/latest")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "FreqNine/${AppReleaseInfo.versionName}")
                    .build()

                client.newCall(request).execute().use { response ->
                    when (response.code) {
                        404 -> return@runCatching UpdateStatus.Error(
                            "Релизы не найдены. Убедитесь, что репозиторий публичный и GitHub Actions уже создал релиз."
                        )
                        403 -> return@runCatching UpdateStatus.Error(
                            "Лимит запросов GitHub API или закрытый репозиторий. Попробуйте позже."
                        )
                        !in 200..299 -> return@runCatching UpdateStatus.Error(
                            "GitHub вернул ошибку HTTP ${response.code}."
                        )
                    }

                    val bodyStr = response.body?.string().orEmpty()
                    val json = JSONObject(bodyStr)
                    val tagRaw = json.optString("tag_name", "").trim()
                    val remoteVersion = tagRaw.removePrefix("v").removePrefix("V").trim()
                    val notes = json.optString("body", "").trim()
                        .ifBlank { json.optString("name", "Обновление приложения") }
                    val htmlUrl = json.optString("html_url", "https://github.com/$repo/releases/latest")

                    var apkUrl: String? = null
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name", "")
                            val url = asset.optString("browser_download_url", "")
                            if (name.endsWith(".apk", ignoreCase = true) && isSafeGitHubUrl(url)) {
                                apkUrl = url
                                break
                            }
                        }
                    }

                    val safeReleaseUrl = if (isSafeGitHubUrl(htmlUrl)) htmlUrl else "https://github.com/$repo/releases/latest"
                    val now = timeFmt.format(Date())

                    if (remoteVersion.isNotEmpty() && compareVersions(remoteVersion, AppReleaseInfo.versionName) > 0) {
                        UpdateStatus.UpdateAvailable(
                            version = remoteVersion,
                            notes = notes.take(360),
                            downloadUrl = apkUrl ?: safeReleaseUrl,
                            isDirectApk = apkUrl != null
                        )
                    } else {
                        UpdateStatus.UpToDate(
                            checkedAt = now,
                            remoteVersion = remoteVersion.ifEmpty { AppReleaseInfo.versionName }
                        )
                    }
                }
            }.getOrElse {
                UpdateStatus.Error("Нет связи с GitHub. Проверьте интернет.")
            }
        }
        _status.value = result
    }

    fun openUrl(context: Context, url: String) {
        if (!isSafeGitHubUrl(url)) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openReleasesPage(context: Context, rawRepo: String) {
        val repo = sanitizeRepo(rawRepo)
        val url = if (isValidRepo(repo)) {
            "https://github.com/$repo/releases"
        } else {
            "https://github.com"
        }
        openUrl(context, url)
    }

    private fun isSafeGitHubUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return lower.startsWith("https://github.com/") ||
            lower.startsWith("https://objects.githubusercontent.com/")
    }

    /**
     * Сравнивает версии вида "1.0.2" и "1.0.1".
     * Возвращает >0, если remote новее local.
     */
    internal fun compareVersions(remote: String, local: String): Int {
        val rParts = remote.split(".", "-", "_").mapNotNull { it.toIntOrNull() }
        val lParts = local.split(".", "-", "_").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }
}
