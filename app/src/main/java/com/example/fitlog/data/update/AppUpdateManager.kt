package com.example.fitlog.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.fitlog.BuildConfig
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.domain.model.DEFAULT_GITHUB_OWNER
import com.example.fitlog.domain.model.DEFAULT_GITHUB_REPO_NAME
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class UpdateAvailable(
    val version: String,
    val changelog: String,
    val downloadUrl: String
)

sealed interface UpdateCheckResult {
    data class Available(val update: UpdateAvailable) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

@Serializable
private data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    val body: String = "",
    val assets: List<GitHubAsset> = emptyList()
)

@Serializable
private data class GitHubAsset(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = ""
)

/**
 * Проверка и установка обновлений через GitHub Releases.
 *
 * Репозиторий задаётся в настройках в формате owner/repo
 * (по умолчанию [DEFAULT_OWNER]/[DEFAULT_REPO]).
 */
class AppUpdateManager(
    private val context: Context,
    private val settingsRepository: SettingsRepository
) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        val (owner, repo) = repositoryParts()
        if (owner == DEFAULT_OWNER) {
            return@withContext UpdateCheckResult.Error(
                "Укажите GitHub-репозиторий в формате owner/repo"
            )
        }

        val url = URL("https://api.github.com/repos/$owner/$repo/releases/latest")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "FitLog-Android")
        }

        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                return@withContext UpdateCheckResult.Error(
                    if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                        "Релиз не найден: проверьте owner/repo"
                    } else {
                        "GitHub ответил кодом $code"
                    }
                )
            }

            val text = connection.inputStream.bufferedReader().use { it.readText() }
            val release = json.decodeFromString(GitHubRelease.serializer(), text)
            val version = release.tagName.removePrefix("v").removePrefix("V").trim()
            val downloadUrl = release.assets
                .firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                ?.browserDownloadUrl
                ?: release.assets
                    .firstOrNull { it.browserDownloadUrl.endsWith(".apk", ignoreCase = true) }
                    ?.browserDownloadUrl

            if (version.isBlank() || downloadUrl.isNullOrBlank()) {
                return@withContext UpdateCheckResult.Error("В релизе нет APK-файла")
            }

            if (isNewerVersion(version, BuildConfig.VERSION_NAME)) {
                UpdateCheckResult.Available(
                    UpdateAvailable(
                        version = version,
                        changelog = release.body,
                        downloadUrl = downloadUrl
                    )
                )
            } else {
                UpdateCheckResult.UpToDate
            }
        } catch (error: Exception) {
            UpdateCheckResult.Error(
                "Не удалось проверить обновления: ${error.message ?: "нет сети"}"
            )
        } finally {
            connection.disconnect()
        }
    }

    /** Скачивает APK в cacheDir/updates/update.apk, отдавая прогресс 0..100. */
    suspend fun downloadUpdate(
        downloadUrl: String,
        onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(directory, "update.apk")

        val connection = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "FitLog-Android")
        }

        try {
            if (connection.responseCode !in 200..299) {
                error("Ошибка загрузки: ${connection.responseCode}")
            }

            val totalLength = connection.contentLength.toLong()
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(8 * 1024)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalLength > 0) {
                            onProgress(
                                ((downloaded * 100) / totalLength).toInt().coerceIn(0, 100)
                            )
                        }
                    }
                }
            }
            onProgress(100)
            target
        } finally {
            connection.disconnect()
        }
    }

    fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            .setData(Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun installApk(file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun repositoryParts(): Pair<String, String> {
        val parts = settingsRepository.settings.value.githubRepo
            .trim()
            .split('/')
            .filter { it.isNotBlank() }
        return if (parts.size == 2) {
            parts[0] to parts[1]
        } else {
            DEFAULT_OWNER to DEFAULT_REPO
        }
    }

    companion object {
        const val DEFAULT_OWNER = DEFAULT_GITHUB_OWNER
        const val DEFAULT_REPO = DEFAULT_GITHUB_REPO_NAME

        /** Сравнение семантических версий: "v1.0.1" > "1.0.0". */
        fun isNewerVersion(remote: String, local: String): Boolean =
            compareVersions(remote, local) > 0

        fun compareVersions(a: String, b: String): Int {
            fun parts(value: String): List<Int> = value
                .trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
                .split('.')
                .map { it.toIntOrNull() ?: 0 }

            val left = parts(a)
            val right = parts(b)
            val size = maxOf(left.size, right.size)
            for (index in 0 until size) {
                val diff = left.getOrElse(index) { 0 } - right.getOrElse(index) { 0 }
                if (diff != 0) return diff
            }
            return 0
        }
    }
}
