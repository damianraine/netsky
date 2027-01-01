package tv.netsky.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import tv.netsky.core.model.ThemeStyle

/** The chosen look. Composables read the colours below, so a change repaints the screens. */
object ThemeGate {
    val style = androidx.compose.runtime.mutableStateOf(ThemeStyle.CINEMA)
}

private fun <T> look(cinema: T, harbour: T, ember: T): T = when (ThemeGate.style.value) {
    ThemeStyle.HARBOUR -> harbour
    ThemeStyle.EMBER -> ember
    ThemeStyle.CINEMA -> cinema
}

val Ink: Color get() = look(Color(0xFF141414), Color(0xFF07111C), Color(0xFF16110E))
val InkDeep: Color get() = look(Color(0xFF000000), Color(0xFF03070E), Color(0xFF0C0907))
val Panel: Color get() = look(Color(0xFF1A1A1A), Color(0xFF102033), Color(0xFF261910))
val Line: Color get() = look(Color(0xFF2A2A2A), Color(0xFF2C4664), Color(0xFF4A3428))
val Sky: Color get() = look(Color(0xFFE5E5E5), Color(0xFF5CE1FF), Color(0xFFE8A54B))
val Gold = Color(0xFFF2C14E)
val Coral = Color(0xFFE50914)
val Mist: Color get() = look(Color(0xFFFFFFFF), Color(0xFFF4F7FB), Color(0xFFF8F1E7))
val Dim: Color get() = look(Color(0xFFB3B3B3), Color(0xFF9AABC0), Color(0xFFC4B5A2))
val Good = Color(0xFF7DFFB3)
val Ember = Color(0xFFFF6A2A)
val Pine = Color(0xFF9DFFC8)
val FocusRing: Color get() = look(Color.White, Color(0xFF5CE1FF), Color(0xFFE8A54B))
val ButtonFill: Color get() = FocusRing
val ButtonInk: Color get() = look(Color.Black, Color(0xFF07111C), Color(0xFF1A1008))
val ErrorTitle: Color get() = Color(0xFFFF6B6B)

fun houseInk(look: tv.netsky.core.catalog.HouseLook): Color = Ink

fun houseAccent(look: tv.netsky.core.catalog.HouseLook): Color = when (look) {
    tv.netsky.core.catalog.HouseLook.HALLOWEEN -> Ember
    tv.netsky.core.catalog.HouseLook.BONFIRE -> Ember
    tv.netsky.core.catalog.HouseLook.CHRISTMAS -> Gold
    tv.netsky.core.catalog.HouseLook.ORDINARY -> Sky
}

fun plateBrush(seed: Int): Brush {
    val hues = listOf(
        Color(0xFF12324A) to Color(0xFF5CE1FF),
        Color(0xFF3A1D2E) to Color(0xFFF2C14E),
        Color(0xFF1C2438) to Color(0xFFFF5A7A),
        Color(0xFF10281F) to Color(0xFF7DFFB3),
        Color(0xFF2A2140) to Color(0xFF8D7CFF),
    )
    val pair = hues[kotlin.math.abs(seed) % hues.size]
    return Brush.linearGradient(listOf(pair.first, Ink, pair.second.copy(alpha = 0.85f)))
}

@Composable
fun ActionButton(
    label: String,
    primary: Boolean = false,
    tabularFigures: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val keyboardFocus = keyboardFocusMode()
    val interactionSource = rememberTvInteractionSource()
    val scale = rememberTvScale(focused, interactionSource)
    val shape = RoundedCornerShape(4.dp)
    val focusedFill = primary || (focused && keyboardFocus)
    val fill = when {
        focusedFill -> ButtonFill
        else -> look(Color(0xFF333333), Color(0xFF163044), Color(0xFF3A2418))
    }
    val labelColor = if (focusedFill) ButtonInk else Color.White
    Box(
        modifier
            .handheldTouchTarget(handheldLayout())
            .scale(scale)
            .tvFocusRingWhenFocused(focused, shape)
            .clip(shape)
            .background(fill)
            .onFocusChanged { focused = it.isFocused }
            .focusable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 22.dp, vertical = 10.dp),
    ) {
        Text(
            label,
            color = labelColor,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            style = if (tabularFigures) TextStyle(fontFeatureSettings = "tnum") else TextStyle.Default,
        )
    }
}

@Composable
fun NetSkyTheme(content: @Composable () -> Unit) {
    Box(Modifier.background(Ink)) { content() }
}

@Composable
fun FocusCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    onFocus: () -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val interactionSource = rememberTvInteractionSource()
    val scale = rememberTvScale(focused, interactionSource)
    Box(
        modifier
            .scale(scale)
            .tvFocusRingWhenFocused(focused, shape)
            .clip(shape)
            .background(Panel)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocus()
            }
            .focusable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        content = content,
    )
}