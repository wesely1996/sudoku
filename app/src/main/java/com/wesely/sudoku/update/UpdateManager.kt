package com.wesely.sudoku.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.wesely.sudoku.BuildConfig
import com.wesely.sudoku.core.Version
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

data class UpdateInfo(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val sizeBytes: Long,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
    data class ReadyToInstall(val info: UpdateInfo, val file: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * Optional, user-triggered updater. Only talks to the network when the player taps
 * "Check for updates": it reads the latest GitHub release of this repository,
 * downloads its APK into the app cache and hands it to the system installer.
 */
class UpdateManager(private val context: Context) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    val currentVersion: String = BuildConfig.VERSION_NAME

    private val apkFile get() = File(File(context.cacheDir, "updates").apply { mkdirs() }, "sudoku-update.apk")

    suspend fun check() {
        _state.value = UpdateState.Checking
        _state.value = try {
            val info = withContext(Dispatchers.IO) { fetchLatest() }
            when {
                info == null -> UpdateState.Failed("No release with an APK was found.")
                Version.isNewer(info.version, currentVersion) -> UpdateState.Available(info)
                else -> UpdateState.UpToDate
            }
        } catch (e: Exception) {
            UpdateState.Failed("Could not reach GitHub. Check your internet connection.")
        }
    }

    private fun fetchLatest(): UpdateInfo? {
        val conn = URL("https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest")
            .openConnection() as HttpURLConnection
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        try {
            if (conn.responseCode == 404) return null
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            val body = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val assets = body.getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name").endsWith(".apk")) {
                    return UpdateInfo(
                        version = body.getString("tag_name").removePrefix("v"),
                        notes = body.optString("body", ""),
                        apkUrl = a.getString("browser_download_url"),
                        sizeBytes = a.optLong("size", 0),
                    )
                }
            }
            return null
        } finally {
            conn.disconnect()
        }
    }

    suspend fun download(info: UpdateInfo) {
        _state.value = UpdateState.Downloading(info, 0f)
        try {
            val file = withContext(Dispatchers.IO) {
                val conn = URL(info.apkUrl).openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = true
                conn.connectTimeout = 15_000
                conn.readTimeout = 30_000
                try {
                    if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
                    val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.sizeBytes
                    val out = apkFile
                    out.outputStream().use { output ->
                        conn.inputStream.use { input ->
                            val buf = ByteArray(64 * 1024)
                            var read = 0L
                            while (true) {
                                coroutineContext.ensureActive()
                                val n = input.read(buf)
                                if (n < 0) break
                                output.write(buf, 0, n)
                                read += n
                                if (total > 0) {
                                    _state.value = UpdateState.Downloading(info, (read.toFloat() / total).coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                    out
                } finally {
                    conn.disconnect()
                }
            }
            _state.value = UpdateState.ReadyToInstall(info, file)
            install(file)
        } catch (e: Exception) {
            apkFile.delete()
            _state.value = UpdateState.Failed("Download failed. Please try again.")
        }
    }

    /** Opens the system installer, asking for the "install unknown apps" permission first if needed. */
    fun install(file: File) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun dismiss() {
        _state.value = UpdateState.Idle
    }
}
