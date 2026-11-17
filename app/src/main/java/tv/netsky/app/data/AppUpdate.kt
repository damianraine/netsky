package tv.netsky.app.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import tv.netsky.app.BuildConfig
import tv.netsky.app.UpdateInstallReceiver
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Downloads the sideload APK that GitHub replaces on every main build and installs it
 * through PackageInstaller. Fire OS has no activity that will open an APK link, so the
 * session commit is what puts the confirm screen on the television.
 */
class AppUpdate(private val context: Context, private val http: OkHttpClient) {
    private val apkUrl = "https://github.com/damianraine/netsky/releases/download/continuous/netsky.apk"
    private val notesUrl = "https://api.github.com/repos/damianraine/netsky/releases/tags/continuous"

    fun installedLabel(): String = "NetSky ${BuildConfig.VERSION_NAME}"

    suspend fun installLatest(onStatus: (String) -> Unit) {
        val report: suspend (String) -> Unit = { text ->
            withContext(Dispatchers.Main) { onStatus(text) }
        }
        withContext(Dispatchers.IO) {
            val remote = remoteVersion()
            if (remote != null && remote.code == BuildConfig.VERSION_CODE) {
                report("Already the latest, ${remote.name}.")
                return@withContext
            }
            if (remote != null && remote.code < BuildConfig.VERSION_CODE) {
                report("This copy is newer than the published build.")
                return@withContext
            }
            report(if (remote == null) "Downloading the latest build" else "Downloading ${remote.name}")
            val file = File(context.cacheDir, "updates/netsky.apk")
            file.parentFile?.mkdirs()
            val request = Request.Builder()
                .url(apkUrl)
                .header("User-Agent", "NetSky")
                .header("Accept", "application/octet-stream")
                .build()
            val download = http.newBuilder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(3, TimeUnit.MINUTES)
                .writeTimeout(3, TimeUnit.MINUTES)
                .callTimeout(0, TimeUnit.MILLISECONDS)
                .build()
            try {
                download.newCall(request).execute().use { response ->
                    if (response.code == 404 || response.code == 401 || response.code == 403) {
                        report("This television cannot fetch the file while the GitHub repository is private. Make the repository public, then press Update again.")
                        return@withContext
                    }
                    if (!response.isSuccessful) {
                        report("The download answered HTTP ${response.code}.")
                        return@withContext
                    }
                    val body = response.body
                    val total = body.contentLength()
                    var copied = 0L
                    var mark = 0
                    file.outputStream().use { out ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                out.write(buffer, 0, read)
                                copied += read
                                if (total > 0) {
                                    val percent = ((copied * 100) / total).toInt()
                                    if (percent >= mark + 25) {
                                        mark = percent
                                        report("Downloading $percent%")
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                report("The download did not finish. Check the television's internet connection and press Update again.")
                return@withContext
            }
            if (!looksLikeApk(file)) {
                file.delete()
                report("The file that arrived is not an app. The GitHub repository has to be public.")
                return@withContext
            }
            report("Opening the installer. Confirm it on the television.")
            withContext(Dispatchers.Main) {
                onStatus(launchInstaller(file))
            }
        }
    }

    private fun looksLikeApk(file: File): Boolean {
        if (file.length() < 100_000) return false
        val header = ByteArray(2)
        return try {
            file.inputStream().use { input -> input.read(header) == 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() }
        } catch (_: Exception) {
            false
        }
    }

    private fun remoteVersion(): Remote? {
        val request = Request.Builder()
            .url(notesUrl)
            .header("User-Agent", "NetSky")
            .header("Accept", "application/vnd.github+json")
            .build()
        return try {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body.string()
                val code = Regex("versionCode:\\s*(\\d+)").find(body)?.groupValues?.get(1)?.toIntOrNull() ?: return null
                val name = Regex("versionName:\\s*([^\\s\"]+)").find(body)?.groupValues?.get(1) ?: code.toString()
                Remote(code, name)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun launchInstaller(file: File): String {
        return try {
            commit(file)
            "Confirm the install on the television. If it says the app was not installed, uninstall NetSky once and install this file."
        } catch (error: SecurityException) {
            openUnknownSources()
            "Allow NetSky to install unknown apps, then press Update again."
        } catch (_: Exception) {
            openPackageView(file)
        }
    }

    private fun commit(file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setSize(file.length())
        val sessionId = installer.createSession(params)
        val session = installer.openSession(sessionId)
        try {
            session.openWrite("netsky.apk", 0, file.length()).use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val pending = PendingIntent.getBroadcast(
                context,
                sessionId,
                Intent(context, UpdateInstallReceiver::class.java),
                flags,
            )
            session.commit(pending.intentSender)
        } catch (error: Exception) {
            session.abandon()
            throw error
        } finally {
            session.close()
        }
    }

    private fun openUnknownSources() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(settings) }
    }

    private fun openPackageView(file: File): String {
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "tv.netsky.app.files", file)
        val install = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(install)
            "Confirm the install. If it says the app was not installed, uninstall NetSky once and install this file."
        } catch (_: Exception) {
            "The television would not open the installer. Allow apps from unknown sources, then press Update again."
        }
    }

    private data class Remote(val code: Int, val name: String)
}
