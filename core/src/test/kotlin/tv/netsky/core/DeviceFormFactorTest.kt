package tv.netsky.core

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tv.netsky.core.ui.DeviceFormFactor

class DeviceFormFactorTest {
    @Test
    fun fireTvIsTelevisionWithoutTouchChrome() {
        assertTrue(DeviceFormFactor.isTelevision(leanback = true, uiModeTelevision = false, amazonFireTv = false))
        assertTrue(DeviceFormFactor.isTelevision(leanback = false, uiModeTelevision = false, amazonFireTv = true))
        assertFalse(DeviceFormFactor.useTouchNavigation(touchscreen = true, television = true))
    }

    @Test
    fun phoneUsesTouchNavigation() {
        assertFalse(DeviceFormFactor.isTelevision(leanback = false, uiModeTelevision = false, amazonFireTv = false))
        assertTrue(DeviceFormFactor.useTouchNavigation(touchscreen = true, television = false))
    }

    @Test
    fun persistentRailBlocksLeftMenuIntercept() {
        assertFalse(DeviceFormFactor.leftOpensMenuDrawer(sideRailVisible = true))
        assertTrue(DeviceFormFactor.leftOpensMenuDrawer(sideRailVisible = false))
    }
}