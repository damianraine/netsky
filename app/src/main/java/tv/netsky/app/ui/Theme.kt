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

val Ink = Color(0xFF06101C)
val InkDeep = Color(0xFF03070E)
val Panel = Color(0xFF101C2E)
val Line = Color(0xFF2C4664)
val Sky = Color(0xFF5CE1FF)
val Gold = Color(0xFFF2C14E)
val Coral = Color(0xFFFF5A7A)
val Mist = Color(0xFFF6F3EA)
val Dim = Color(0xFF9AABC0)
val Good = Color(0xFF7DFFB3)
val Ember = Color(0xFFFF6A2A)
val Pine = Color(0xFF9DFFC8)

fun houseInk(look: tv.netsky.core.catalog.HouseLook): Color = when (look) {
    tv.netsky.core.catalog.HouseLook.HALLOWEEN -> Color(0xFF140810)
    tv.netsky.core.catalog.HouseLook.BONFIRE -> Color(0xFF1A0C06)
    tv.netsky.core.catalog.HouseLook.CHRISTMAS -> Color(0xFF07140E)
    tv.netsky.core.catalog.HouseLook.ORDINARY -> Ink
}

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
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier
            .scale(scale)
            .clip(shape)
            .border(if (focused) 4.dp else 2.dp, if (focused) Sky else Color.White.copy(alpha = 0.35f), shape)
            .background(if (focused) Color.White else if (primary) Mist else Color.White.copy(alpha = 0.16f))
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(label, color = if (focused || primary) Ink else Mist, fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
    val scale by animateFloatAsState(if (focused) 1.03f else 1f, label = "focus")
    Box(
        modifier
            .scale(scale)
            .clip(shape)
            .border(if (focused) 4.dp else 2.dp, if (focused) Color.White else Line, shape)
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
