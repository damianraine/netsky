package tv.netsky.core.navigation

/** Result of the global Back key on a main [Home] shell. */
enum class HomeBackAction {
    /** Pop the navigation stack (detail, search, sub-page). */
    POP_STACK,
    /** Leave the current section for Home. */
    GO_HOME,
    /** Open the side navigation menu. */
    OPEN_MENU,
    /** Close the menu without leaving Home. */
    CLOSE_MENU,
    /** Ask before exiting the app. */
    CONFIRM_EXIT,
    /** Ignore — another handler consumed Back. */
    CONSUMED,
}

object HomeBack {
    fun decide(
        canPopStack: Boolean,
        menuOpen: Boolean,
        onHomeSection: Boolean,
        atSectionRoot: Boolean,
        leanback: Boolean = false,
        railFocused: Boolean = false,
    ): HomeBackAction = when {
        canPopStack -> HomeBackAction.POP_STACK
        leanback && railFocused -> HomeBackAction.CONFIRM_EXIT
        menuOpen && onHomeSection && !leanback -> HomeBackAction.CONFIRM_EXIT
        menuOpen -> HomeBackAction.CLOSE_MENU
        leanback && atSectionRoot -> HomeBackAction.OPEN_MENU
        onHomeSection && atSectionRoot -> HomeBackAction.OPEN_MENU
        !onHomeSection && atSectionRoot -> HomeBackAction.GO_HOME
        else -> HomeBackAction.POP_STACK
    }
}