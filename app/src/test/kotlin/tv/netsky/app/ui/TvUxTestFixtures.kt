package tv.netsky.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.requestFocus
import tv.netsky.app.AppContainer
import tv.netsky.app.ComposeTestHostActivity
import tv.netsky.app.data.previewHome
import tv.netsky.core.model.HomeRow
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.model.NetSkySettings
import tv.netsky.core.model.OnDemandHome
import tv.netsky.core.model.ServerVault
import tv.netsky.core.model.StoredJellyfin

fun tvUxHomeRows(settings: NetSkySettings, rowCount: Int, itemsPerRow: Int): List<HomeRow> {
    val base = previewHome(settings).rows.take(rowCount.coerceAtLeast(1))
    val pool = previewHome(settings).rows.flatMap { it.items }.distinctBy { it.id }
    return base.mapIndexed { rowIndex, row ->
        val items = row.items.toMutableList()
        var cursor = 0
        while (items.size < itemsPerRow && cursor < pool.size * 2) {
            val candidate = pool[(rowIndex + cursor) % pool.size]
            if (items.none { it.id == candidate.id }) items += candidate
            cursor++
        }
        row.copy(items = items.take(itemsPerRow.coerceAtLeast(1)))
    }
}

fun buildTvUxOnDemandHome(settings: NetSkySettings, rowCount: Int = 6, itemsPerRow: Int = 10): OnDemandHome {
    val base = previewHome(settings)
    return base.copy(rows = tvUxHomeRows(settings, rowCount, itemsPerRow))
}

fun AppContainer.installTvUxHomeLibrary(home: OnDemandHome) {
    shelves.saveHome(home)
    catalog.publishHome(home)
    TvUxTestHooks.onDemandHome = { home }
    session.update { vault ->
        vault.copy(
            preview = false,
            offline = false,
            jellyfin = StoredJellyfin(
                baseUrl = "http://127.0.0.1:8096",
                serverName = "TV UX",
                serverId = "test-server",
                userId = "user",
                username = "user",
                accessToken = "test-token",
            ),
        )
    }
}

fun rowPosterTag(home: OnDemandHome, rowIndex: Int, itemIndex: Int = 0): String {
    val rows = home.rows
    val row = rows[rowIndex]
    return if (rowIndex == 0 && itemIndex == 0) {
        "first-row-poster"
    } else {
        "poster-slot-${row.id.hashCode()}-$itemIndex"
    }
}

@Composable
fun TvUxRealHomeScreen(
    container: AppContainer,
    navigator: Navigator,
    settings: NetSkySettings = NetSkySettings(),
    home: OnDemandHome,
) {
    androidx.compose.runtime.remember(home) {
        container.installTvUxHomeLibrary(home)
    }
    HomeScreen(container, navigator, Section.HOME)
}

fun AndroidComposeTestRule<*, ComposeTestHostActivity>.focusTagAndSettle(
    tag: String,
    animationMs: Long = 1200L,
) {
    waitForIdle()
    runCatching { onNodeWithTag(tag, useUnmergedTree = true).requestFocus() }
    waitForIdle()
    mainClock.advanceTimeBy(animationMs)
    waitForIdle()
}

fun AndroidComposeTestRule<*, ComposeTestHostActivity>.pressDpadDown(fromTag: String) {
    onNodeWithTag(fromTag, useUnmergedTree = true).requestFocus()
    waitForIdle()
    onRoot().performKeyInput {
        keyDown(Key.DirectionDown)
        keyUp(Key.DirectionDown)
    }
    waitForIdle()
    mainClock.advanceTimeBy(500)
    waitForIdle()
}

fun AndroidComposeTestRule<*, ComposeTestHostActivity>.pressDpadUp(fromTag: String) {
    onNodeWithTag(fromTag, useUnmergedTree = true).requestFocus()
    waitForIdle()
    onNodeWithTag(fromTag, useUnmergedTree = true).performKeyInput {
        keyDown(Key.DirectionUp)
        keyUp(Key.DirectionUp)
    }
    waitForIdle()
    mainClock.advanceTimeBy(400)
    waitForIdle()
}

fun AndroidComposeTestRule<*, ComposeTestHostActivity>.dpadRight() {
    onRoot().performKeyInput {
        keyDown(Key.DirectionRight)
        keyUp(Key.DirectionRight)
    }
    waitForIdle()
    mainClock.advanceTimeBy(500)
    waitForIdle()
}

fun AndroidComposeTestRule<*, ComposeTestHostActivity>.dpadLeftFrom(tag: String) {
    onNodeWithTag(tag, useUnmergedTree = true).requestFocus()
    waitForIdle()
    onRoot().performKeyInput {
        keyDown(Key.DirectionLeft)
        keyUp(Key.DirectionLeft)
    }
    waitForIdle()
    mainClock.advanceTimeBy(500)
    waitForIdle()
}