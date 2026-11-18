package tv.netsky.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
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
import androidx.compose.animation.core.animateFloatAsState

val Ink = Color(0xFF141414)
val InkDeep = Color(0xFF000000)
val Panel = Color(0xFF1A1A1A)
val Line = Color(0xFF2A2A2A)
val Sky = Color(0xFFE5E5E5)
val Gold = Color(0xFFF2C14E)
val Coral = Color(0xFFE50914)
val Mist = Color(0xFFFFFFFF)
val Dim = Color(0xFFB3B3B3)
val Good = Color(0xFF7DFFB3)
val Ember = Color(0xFFFF6A2A)
val Pine = Color(0xFF9DFFC8)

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
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "action")
    val shape = RoundedCornerShape(4.dp)
    val fill = when {
        primary || focused -> Color.White
        else -> Color(0xFF333333)
    }
    Box(
        modifier
            .scale(scale)
            .clip(shape)
            .background(fill)
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 22.dp, vertical = 10.dp),
    ) {
        Text(label, color = if (primary || focused) Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "focus")
    Box(
        modifier
            .scale(scale)
            .clip(shape)
            .border(if (focused) 3.dp else 0.dp, Color.White, shape)
            .background(Panel)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocus()
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        content = content,
    )
}
