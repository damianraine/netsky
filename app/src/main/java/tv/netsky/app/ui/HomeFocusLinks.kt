package tv.netsky.app.ui

import androidx.compose.ui.focus.FocusRequester

/** Wires explicit TV D-pad moves between the home hero and catalog poster rows. */
class HomeFocusLinks {
    val heroPlayFocus = FocusRequester()
    val firstPosterFocus = FocusRequester()

    private val rowLeads = linkedMapOf<Int, FocusRequester>()

    /** Optional hook to scroll the home list before moving to another catalog row. */
    var scrollToCatalogRow: (suspend (catalogRowIndex: Int) -> Unit)? = null

    fun setCatalogRowLead(rowIndex: Int, leadPoster: FocusRequester) {
        rowLeads[rowIndex] = leadPoster
    }

    fun rowLead(rowIndex: Int): FocusRequester? = rowLeads[rowIndex]

    suspend fun prepareCatalogRow(catalogRowIndex: Int) {
        scrollToCatalogRow?.invoke(catalogRowIndex)
    }

    private fun requestFocusWithRetry(requester: FocusRequester): Boolean {
        repeat(8) { attempt ->
            if (runCatching { requester.requestFocus() }.isSuccess) return true
            if (attempt < 7) Thread.sleep(40)
        }
        return false
    }

    fun focusDownFromHero(): Boolean = requestFocusWithRetry(firstPosterFocus)

    fun focusDownFromRow(rowIndex: Int): Boolean {
        val next = rowLeads[rowIndex + 1] ?: return false
        return requestFocusWithRetry(next)
    }

    fun focusUpFromRow(rowIndex: Int): Boolean {
        if (rowIndex == 0) return requestFocusWithRetry(heroPlayFocus)
        val prev = rowLeads[rowIndex - 1] ?: return false
        return requestFocusWithRetry(prev)
    }
}