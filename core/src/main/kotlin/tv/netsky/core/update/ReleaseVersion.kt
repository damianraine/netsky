package tv.netsky.core.update

/** Continuous-release version lines in GitHub release notes, matched by the in-app updater. */
object ReleaseVersion {
    data class Parsed(val code: Int, val name: String)

    fun parseReleaseNotes(body: String): Parsed? {
        val code = Regex("versionCode:\\s*(\\d+)", RegexOption.MULTILINE).find(body)?.groupValues?.get(1)?.toIntOrNull()
            ?: return null
        val name = Regex("versionName:\\s*([^\\s\"]+)", RegexOption.MULTILINE).find(body)?.groupValues?.get(1)
            ?: code.toString()
        return Parsed(code, name)
    }

    fun shouldDownload(installedCode: Int, remote: Parsed?): Boolean {
        if (remote == null) return true
        if (remote.code == installedCode) return false
        if (remote.code < installedCode) return false
        return true
    }
}