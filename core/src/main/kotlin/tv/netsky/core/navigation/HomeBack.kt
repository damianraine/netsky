package tv.netsky.core.navigation

/** Result of the global Back key on a main [Home] shell. */
enum class HomeBackAction {
    /** Pop the navigation stack (detail, search, sub-page). */
    POP_STACK,
    /** Leave the current section for Home. */
    GO_HOME,
    /** Scroll to top and focus the current section icon in the top menu. */
    FOCUS_TOP_MENU,
    /** Ask before exiting the app. */
    CONFIRM_EXIT,
    /** Ignore — another handler consumed Back. */
    CONSUMED,
}

object HomeBack {
    fun decide(
        canPopStack: Boolean,
        onHomeSection: Boolean,
        atSectionRoot: Boolean,
        leanback: Boolean = false,
        topMenuFocused: Boolean = false,
    ): HomeBackAction = when {
        canPopStack -> HomeBackAction.POP_STACK
        leanback && topMenuFocused -> HomeBackAction.CONFIRM_EXIT
        leanback && atSectionRoot -> HomeBackAction.FOCUS_TOP_MENU
        onHomeSection && atSectionRoot -> HomeBackAction.FOCUS_TOP_MENU
        !onHomeSection && atSectionRoot -> HomeBackAction.GO_HOME
        else -> HomeBackAction.POP_STACK
    }
}