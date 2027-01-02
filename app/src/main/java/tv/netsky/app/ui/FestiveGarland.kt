package tv.netsky.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/** Christmas garland in the TV top safe band; non-focusable, must not cover hero text. */
@Composable
fun FestiveGarlandBand(modifier: Modifier = Modifier) {
    Box(
        modifier
            .zIndex(0f)
            .focusProperties { canFocus = false }
            .clipToBounds(),
    ) {
        Image(
            painterResource(tv.netsky.app.R.drawable.festive_garland),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun FestiveGarlandTouch(wide: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.clipToBounds()) {
        Image(
            painterResource(tv.netsky.app.R.drawable.festive_garland),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Image(
            painterResource(tv.netsky.app.R.drawable.festive_holly),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(48.dp).clip(CircleShape),
        )
        Image(
            painterResource(tv.netsky.app.R.drawable.festive_bauble),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp).size(44.dp).clip(CircleShape),
        )
        Image(
            painterResource(tv.netsky.app.R.drawable.festive_snowflake),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.align(Alignment.Center).size(36.dp).clip(CircleShape),
        )
    }
}