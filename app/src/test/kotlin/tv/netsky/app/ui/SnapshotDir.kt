package tv.netsky.app.ui

import java.io.File

/** Robolectric unit tests run with working directory = the app module. */
object SnapshotDir {
    fun root(): File = File(System.getProperty("user.dir"), "src/test/snapshots").apply { mkdirs() }

    fun file(name: String): File = File(root(), name)
}