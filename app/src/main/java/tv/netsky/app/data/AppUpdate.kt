package tv.netsky.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import tv.netsky.app.BuildConfig
import java.io.File

/**
 * Downloads the sideload APK that GitHub replaces on every main build and hands it to Android to install.
 * The television has to be allowed to install apps from NetSky. A private GitHub repository cannot be fetched from the TV.
 */
class AppUpdate(private val context: Context, private val http: OkHttpClient) {
    private val apkUrl = "https://github.com/damianraine/netsky/releases/download/continuous/netsky.apk"
    private val notesUrl = "https://api.github.com/repos/damianraine/netsky/releases/tags/continuous"

    fun installedLabel(): String = "NetSky ${BuildConfig.VERSION_NAME}"

    suspend fun installLatest(onStatus: (String) -> Unit) = withContext(Dispatchers.IO) {
        val remote = remoteVersion()
        if (remote != null && remote.code == BuildConfig.VERSION_CODE) {
            onStatus("Already the latest, ${remote.name}.")
            return@withContext
        }
        if (remote != null && remote.code < BuildConfig.VERSION_CODE) {
            onStatus("This copy is newer than the published build.")
            return@withContext
        }
        onStatus(if (remote == null) "Downloading the latest build" else "Downloading ${remote.name}")
        val file = File(context.cacheDir, "updates/netsky.apk")
        file.parentFile?.mkdirs()
        val request = Request.Builder().url(apkUrl).header("User-Agent", "NetSky").header("Accept", "application/octet-stream").build()
        try {
            http.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    onStatus("The television cannot download the app. The GitHub repository has to be public.")
                    return@withContext
                }
                if (!response.isSuccessful) {
                    onStatus("The download answered HTTP ${response.code}.")
                    return@withContext
                }
                val body = response.body
                file.outputStream().use { out -> body.byteStream().copyTo(out) }
            }
        } catch (_: Exception) {
            onStatus("The download did not finish.")
            return@withContext
        }
        if (file.length() < 1_000_000) {
            onStatus("The file that arrived is not an app.")
            return@withContext
        }
        withContext(Dispatchers.Main) {
            onStatus(launchInstaller(file))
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                context.startActivity(settings)
                "Allow NetSky to install apps, then press Update again."
            } catch (_: Exception) {
                "Allow installs from this app in the television settings, then press Update again."
            }
        }
        val uri = FileProvider.getUriForFile(context, "tv.netsky.app.files", file)
        val install = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(install)
            "Confirm the install. If it says the app was not installed, uninstall NetSky once and install this file. The signing key is fixed from 1.7.1 on."
        } catch (_: Exception) {
            "The television would not open the installer."
        }
    }

    private data class Remote(val code: Int, val name: String)
}
