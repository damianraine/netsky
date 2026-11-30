package tv.netsky.core.nav

/** Logical home sections for back-stack policy (mirrors the app home tabs). */
enum class HomeSection { HOME, SHOWS, MOVIES, LIST, LIVE, RETRO, SETTINGS }

data class NavFrame(
    val isHome: Boolean = false,
    val homeSection: HomeSection? = null,
    val routeKey: String = "root",
)

/**
 * Pure back-stack rules for TV navigation: top-level tabs return to Home before exit,
 * and duplicate consecutive frames are not stacked.
 */
object NavStack {
    fun shouldOfferExit(frames: List<NavFrame>): Boolean =
        frames.size == 1 && frames.single().let { it.isHome && it.homeSection == HomeSection.HOME }

    fun back(frames: MutableList<NavFrame>): Boolean {
        if (frames.size > 1) {
            frames.removeLast()
            return true
        }
        val top = frames.lastOrNull() ?: return false
        if (top.isHome && top.homeSection != null && top.homeSection != HomeSection.HOME) {
            frames[frames.lastIndex] = top.copy(homeSection = HomeSection.HOME)
            return true
        }
        return false
    }

    fun push(frames: MutableList<NavFrame>, frame: NavFrame) {
        if (frames.lastOrNull() == frame) return
        frames.add(frame)
    }

    fun switchHomeSection(frames: MutableList<NavFrame>, section: HomeSection) {
        while (frames.size > 1 && !frames.last().isHome) frames.removeLast()
        if (frames.lastOrNull()?.isHome == true) frames.removeLast()
        frames.add(NavFrame(isHome = true, homeSection = section, routeKey = "home:${section.name}"))
    }

    fun homeFrame(section: HomeSection): NavFrame =
        NavFrame(isHome = true, homeSection = section, routeKey = "home:${section.name}")

    fun detailFrame(itemId: String, episodeId: String? = null): NavFrame =
        NavFrame(routeKey = if (episodeId != null) "detail:$itemId:$episodeId" else "detail:$itemId")
}