package tv.netsky.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

const val TvFocusScale = 1.05f
const val TvPressScale = 0.97f
const val TvPressDurationMs = 80L

val ChipFocusFill: Color get() = Color.White.copy(alpha = 0.14f)
val ChipFocusCorner = 8.dp
val ChipUnderlineHeight = 3.dp

@Composable
fun rememberTvInteractionSource(): MutableInteractionSource = remember { MutableInteractionSource() }

@Composable
fun rememberTvScale(focused: Boolean, interactionSource: MutableInteractionSource): Float {
    var pressing by remember { mutableStateOf(false) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    pressing = true
                    delay(TvPressDurationMs)
                    pressing = false
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> pressing = false
            }
        }
    }
    val focusScale by animateFloatAsState(if (focused) TvFocusScale else 1f, label = "tvFocus")
    return focusScale * if (pressing) TvPressScale else 1f
}

fun Modifier.tvFocusRing(focused: Boolean, shape: Shape): Modifier =
    border(3.dp, if (focused) FocusRing else Color.Transparent, shape)

fun DrawScope.drawChipFocusFill(cornerRadius: Dp = ChipFocusCorner) {
    val r = cornerRadius.toPx()
    drawRoundRect(
        ChipFocusFill,
        cornerRadius = CornerRadius(r, r),
        size = size,
    )
}

fun DrawScope.drawChipSelectedUnderline(height: Dp = ChipUnderlineHeight) {
    val h = height.toPx()
    drawRect(
        FocusRing,
        topLeft = Offset(0f, size.height - h),
        size = Size(size.width, h),
    )
}