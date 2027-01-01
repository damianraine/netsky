package tv.netsky.app.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import tv.netsky.core.thirdparty.ThirdPartyDeepLinks
import tv.netsky.core.thirdparty.ThirdPartyProvider
import tv.netsky.core.thirdparty.ThirdPartyShow

sealed class ThirdPartyOpenResult {
    data object Launched : ThirdPartyOpenResult()
    data class NeedsInstall(val provider: ThirdPartyProvider, val storeUri: Uri) : ThirdPartyOpenResult()
    data class Failed(val message: String) : ThirdPartyOpenResult()
}

object ThirdPartyLaunch {
    fun isAmazonTv(context: Context): Boolean =
        runCatching {
            context.packageManager.getApplicationInfo("com.amazon.tv.launcher", 0)
            true
        }.getOrDefault(false)

    fun open(context: Context, show: ThirdPartyShow): ThirdPartyOpenResult {
        val target = ThirdPartyDeepLinks.target(show)
        val packages = if (isAmazonTv(context)) target.amazonPackages else target.androidPackages
        val urls = programmeUrls(show) + target.webUrl
        for (pkg in packages) {
            for (url in urls) {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    setPackage(pkg)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    return try {
                        context.startActivity(intent)
                        ThirdPartyOpenResult.Launched
                    } catch (_: ActivityNotFoundException) {
                        continue
                    }
                }
            }
        }
        for (url in urls) {
            val generic = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (generic.resolveActivity(context.packageManager) != null) {
                return try {
                    context.startActivity(generic)
                    ThirdPartyOpenResult.Launched
                } catch (error: ActivityNotFoundException) {
                    return ThirdPartyOpenResult.Failed(error.message ?: "Could not open link")
                }
            }
        }
        val store = storeUri(context, target.playStoreId, target.amazonAsin)
        return ThirdPartyOpenResult.NeedsInstall(show.provider, store)
    }

    fun openStore(context: Context, uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun showInstallToast(context: Context, provider: ThirdPartyProvider) {
        Toast.makeText(
            context,
            "${provider.displayName} is not installed. Opening the store…",
            Toast.LENGTH_LONG,
        ).show()
    }

    private fun programmeUrls(show: ThirdPartyShow): List<String> {
        if (show.provider == ThirdPartyProvider.BBC) {
            return ThirdPartyDeepLinks.bbcProgrammeIntentUrls(show.id)
        }
        return listOf(show.webUrl)
    }

    private fun storeUri(context: Context, playId: String, amazonAsin: String?): Uri {
        if (isAmazonTv(context) && !amazonAsin.isNullOrBlank()) {
            return Uri.parse("amzn://apps/android?asin=$amazonAsin")
        }
        if (isAmazonTv(context)) {
            return Uri.parse("amzn://apps/android?p=$playId")
        }
        return Uri.parse("market://details?id=$playId")
    }

    fun isInstalled(context: Context, provider: ThirdPartyProvider, show: ThirdPartyShow): Boolean {
        val target = ThirdPartyDeepLinks.target(show)
        val packages = if (isAmazonTv(context)) target.amazonPackages else target.androidPackages
        val pm = context.packageManager
        return packages.any { pkg ->
            runCatching { pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES); true }.getOrDefault(false)
        }
    }
}