package com.buchmory.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.buchmory.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float?) : UpdateState
    data class ReadyToInstall(val release: ReleaseInfo, val file: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/** Checks GitHub Releases for a newer version and installs it. */
class AppUpdater(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** Whether the user has been shown the result of the latest check. */
    private val _showDialog = MutableStateFlow(false)
    val showDialog: StateFlow<Boolean> = _showDialog.asStateFlow()

    private var job: Job? = null
    private val updateDir get() = File(context.cacheDir, "updates")

    /**
     * Looks for a newer release. A [silent] check (on app start) only opens
     * the dialog if an update exists; a manual one always reports back.
     */
    fun check(silent: Boolean) {
        if (job?.isActive == true) return
        if (silent) updateDir.deleteRecursively() // leftovers from an installed update
        job = scope.launch {
            _state.value = UpdateState.Checking
            if (!silent) _showDialog.value = true
            val result = runCatching { withContext(Dispatchers.IO) { fetchLatest() } }
            val release = result.getOrNull()
            _state.value = when {
                result.isFailure -> UpdateState.Failed("Couldn't check for updates. Are you online?")
                release != null && UpdateParser.isNewer(release.version, BuildConfig.VERSION_NAME) ->
                    UpdateState.Available(release)
                else -> UpdateState.UpToDate
            }
            if (_state.value is UpdateState.Available) _showDialog.value = true
            else if (silent) _state.value = UpdateState.Idle
        }
    }

    fun download(release: ReleaseInfo) {
        if (job?.isActive == true) return
        job = scope.launch {
            _state.value = UpdateState.Downloading(release, null)
            val file = runCatching {
                withContext(Dispatchers.IO) {
                    downloadApk(release) { p -> _state.value = UpdateState.Downloading(release, p) }
                }
            }.getOrNull()
            _state.value = if (file != null) {
                UpdateState.ReadyToInstall(release, file)
            } else {
                UpdateState.Failed("The download didn't finish. Please try again.")
            }
            if (file != null) {
                _showDialog.value = true
                install(file)
            }
        }
    }

    /** Opens Android's installer, or the "install unknown apps" setting if needed. */
    fun install(file: File) {
        val pm = context.packageManager
        if (!pm.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun dismiss() {
        _showDialog.value = false
        if (job?.isActive != true && _state.value !is UpdateState.ReadyToInstall) {
            _state.value = UpdateState.Idle
        }
    }

    private fun fetchLatest(): ReleaseInfo? {
        val conn = open(LATEST_URL)
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (conn.responseCode == 404) return null // no releases yet
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            return UpdateParser.parseRelease(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadApk(release: ReleaseInfo, onProgress: (Float?) -> Unit): File {
        updateDir.mkdirs()
        val target = File(updateDir, "Buchmory-${release.version}.apk")
        val partial = File(updateDir, "download.part")
        val conn = open(release.apkUrl)
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSize.takeIf { it > 0 }
            var done = 0L
            var lastReported = -1
            conn.inputStream.use { input ->
                partial.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total != null) {
                            val pct = (done * 100 / total).toInt()
                            if (pct != lastReported) {
                                lastReported = pct
                                onProgress(done.toFloat() / total)
                            }
                        }
                    }
                }
            }
            if (total != null && done != total) error("Incomplete download")
            if (!partial.renameTo(target)) error("Couldn't save the update")
            return target
        } finally {
            conn.disconnect()
            partial.delete()
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "Buchmory/${BuildConfig.VERSION_NAME} (Android)")
        }

    companion object {
        const val LATEST_URL = "https://api.github.com/repos/Yuri054/Buchmory/releases/latest"
    }
}
