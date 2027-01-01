package tv.netsky.core.ui

/** TV vs touch layout rules shared by the app and unit tests. */
object DeviceFormFactor {
    fun isTelevision(leanback: Boolean, uiModeTelevision: Boolean, amazonFireTv: Boolean): Boolean =
        leanback || uiModeTelevision || amazonFireTv

    /** Touch chrome (hamburger, edge swipe) only on handheld/tablet touch devices. */
    fun useTouchNavigation(touchscreen: Boolean, television: Boolean): Boolean =
        !television && touchscreen

    /** Left from content opens the drawer only when there is no persistent icon rail. */
    fun leftOpensMenuDrawer(sideRailVisible: Boolean): Boolean = !sideRailVisible
}