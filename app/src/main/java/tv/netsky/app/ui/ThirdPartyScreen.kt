package tv.netsky.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import tv.netsky.app.AppContainer
import tv.netsky.app.data.ThirdPartyLaunch
import tv.netsky.app.data.ThirdPartyOpenResult
import tv.netsky.core.thirdparty.ThirdPartyCatalogSnapshot
import tv.netsky.core.thirdparty.ThirdPartyProvider
import tv.netsky.core.thirdparty.ThirdPartyProviderCatalog
import tv.netsky.core.thirdparty.ThirdPartyRow
import tv.netsky.core.thirdparty.ThirdPartyShow

@Composable
private fun handheldLayout(): Boolean = LocalConfiguration.current.smallestScreenWidthDp < 600

@Composable
private fun ThirdPartyNavChip(label: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val lit = selected || focused
    Text(
        label,
        color = if (lit) Color.White else Color(0xFFE8E8E8),
        fontSize = 20.sp,
        fontWeight = if (lit) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(bottom = 8.dp)
            .drawBehind {
                if (lit) {
                    drawRect(FocusRing, topLeft = Offset(0f, size.height - 3.dp.toPx()), size = Size(size.width, 3.dp.toPx()))
                }
            },
    )
}

private enum class ThirdPartyPane(val label: String) {
    ALL("All"),
    BBC("BBC iPlayer"),
    ITV("ITVX"),
    CHANNEL4("Channel 4"),
    MY5("My5"),
}

@Composable
fun ThirdPartyScreen(container: AppContainer) {
    val context = LocalContext.current
    val snapshot by container.thirdParty.snapshot.collectAsStateWithLifecycle()
    val loading by container.thirdParty.loading.collectAsStateWithLifecycle()
    var pane by remember { mutableStateOf(ThirdPartyPane.ALL) }
    var installPrompt by remember { mutableStateOf<ThirdPartyOpenResult.NeedsInstall?>(null) }

    LaunchedEffect(Unit) { container.thirdParty.warm() }

    if (installPrompt != null) {
        val prompt = installPrompt!!
        Notice(
            title = "${prompt.provider.displayName} not installed",
            body = "Install the official app to watch this programme, or open the store page.",
            confirm = "Open store",
            dismiss = "Cancel",
            onConfirm = {
                ThirdPartyLaunch.openStore(context, prompt.storeUri)
                installPrompt = null
            },
            onDismiss = { installPrompt = null },
        )
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = if (handheldLayout()) 16.dp else 36.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ThirdPartyPane.entries.forEach { entry ->
                NavChip(entry.label, selected = entry == pane) { pane = entry }
            }
            if (loading) {
                Text("Updating…", color = Dim, modifier = Modifier.padding(start = 12.dp, top = 10.dp))
            }
        }
        if (snapshot == null && loading) {
            ThirdPartyStatus("Loading catch-up catalogues…")
            return@Column
        }
        val data = snapshot
        when (pane) {
            ThirdPartyPane.ALL -> AllThirdPartyView(
                container,
                data,
                onOpen = { openShow(context, it) { installPrompt = it } },
            )
            ThirdPartyPane.BBC -> ProviderThirdPartyView(container, data, ThirdPartyProvider.BBC, onOpen = { openShow(context, it) { installPrompt = it } })
            ThirdPartyPane.ITV -> ProviderThirdPartyView(container, data, ThirdPartyProvider.ITV, onOpen = { openShow(context, it) { installPrompt = it } })
            ThirdPartyPane.CHANNEL4 -> ProviderThirdPartyView(container, data, ThirdPartyProvider.CHANNEL4, onOpen = { openShow(context, it) { installPrompt = it } })
            ThirdPartyPane.MY5 -> ProviderThirdPartyView(container, data, ThirdPartyProvider.MY5, onOpen = { openShow(context, it) { installPrompt = it } })
        }
    }
}

private fun openShow(
    context: android.content.Context,
    show: ThirdPartyShow,
    onNeedsInstall: (ThirdPartyOpenResult.NeedsInstall) -> Unit,
) {
    when (val result = ThirdPartyLaunch.open(context, show)) {
        ThirdPartyOpenResult.Launched -> Unit
        is ThirdPartyOpenResult.NeedsInstall -> {
            ThirdPartyLaunch.showInstallToast(context, result.provider)
            onNeedsInstall(result)
        }
        is ThirdPartyOpenResult.Failed -> Unit
    }
}

@Composable
private fun AllThirdPartyView(
    container: AppContainer,
    snapshot: ThirdPartyCatalogSnapshot?,
    onOpen: (ThirdPartyShow) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ProviderTilesRow(snapshot, onOpenApp = { provider, show -> onOpen(show ?: placeholderShow(provider)) })
        }
        val rows = snapshot?.combinedRows.orEmpty()
        if (rows.isEmpty()) {
            item {
                ProviderLoadFailure(
                    label = "catch-up catalogues",
                    detail = snapshot?.providers?.filter { !it.available }?.joinToString(" ") { catalog ->
                        "${catalog.provider.displayName}: ${catalog.errorMessage ?: "unavailable"}"
                    }?.takeIf { it.isNotBlank() },
                    onRetry = { container.thirdParty.refresh() },
                    onOpenApp = null,
                )
            }
        } else {
            items(rows, key = { it.title }) { row ->
                ThirdPartyPosterRow(row, onOpen)
            }
        }
    }
}

private fun placeholderShow(provider: ThirdPartyProvider): ThirdPartyShow = when (provider) {
    ThirdPartyProvider.BBC -> ThirdPartyShow(provider, "home", "BBC iPlayer", webUrl = "https://www.bbc.co.uk/iplayer")
    ThirdPartyProvider.ITV -> ThirdPartyShow(provider, "home", "ITVX", webUrl = "https://www.itv.com/watch")
    ThirdPartyProvider.CHANNEL4 -> ThirdPartyShow(provider, "home", "Channel 4", webUrl = "https://www.channel4.com")
    ThirdPartyProvider.MY5 -> ThirdPartyShow(provider, "home", "My5", webUrl = "https://www.my5.tv")
}

@Composable
private fun ProviderThirdPartyView(
    container: AppContainer,
    snapshot: ThirdPartyCatalogSnapshot?,
    provider: ThirdPartyProvider,
    onOpen: (ThirdPartyShow) -> Unit,
) {
    val catalog = snapshot?.forProvider(provider)
    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            ProviderHeader(provider, catalog, onOpenApp = { onOpen(placeholderShow(provider)) })
        }
        if (catalog == null || !catalog.available) {
            item {
                ProviderLoadFailure(
                    label = provider.displayName,
                    detail = catalog?.errorMessage,
                    onRetry = { container.thirdParty.refresh() },
                    onOpenApp = { onOpen(placeholderShow(provider)) },
                )
            }
        } else {
            items(catalog.rows, key = { it.title }) { row ->
                ThirdPartyPosterRow(row, onOpen)
            }
        }
    }
}

@Composable
private fun ProviderTilesRow(
    snapshot: ThirdPartyCatalogSnapshot?,
    onOpenApp: (ThirdPartyProvider, ThirdPartyShow?) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = if (handheldLayout()) 16.dp else 36.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ThirdPartyProvider.entries.forEach { provider ->
            val catalog = snapshot?.forProvider(provider)
            val dimmed = catalog != null && !catalog.available
            ProviderTile(provider, dimmed = dimmed) {
                onOpenApp(provider, null)
            }
        }
    }
}

@Composable
private fun ProviderHeader(
    provider: ThirdPartyProvider,
    catalog: ThirdPartyProviderCatalog?,
    onOpenApp: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = if (handheldLayout()) 16.dp else 36.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ProviderLogo(provider, Modifier.height(52.dp).width(140.dp))
        Column(Modifier.weight(1f)) {
            Text(provider.displayName, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
            if (catalog != null && !catalog.available) {
                Text("Browse in the app", color = Dim, fontSize = 14.sp)
            }
        }
        ActionButton("Open app") { onOpenApp() }
    }
}

@Composable
private fun ProviderTile(provider: ThirdPartyProvider, dimmed: Boolean, onClick: () -> Unit) {
    FocusCard(
        onClick = onClick,
        modifier = Modifier
            .width(if (handheldLayout()) 150.dp else 190.dp)
            .height(if (handheldLayout()) 96.dp else 112.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(providerColor(provider).copy(alpha = if (dimmed) 0.55f else 1f))
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            ProviderLogo(provider, Modifier.fillMaxWidth(0.85f).height(44.dp))
        }
    }
}

@Composable
private fun ProviderLogo(provider: ThirdPartyProvider, modifier: Modifier) {
    val res = when (provider) {
        ThirdPartyProvider.BBC -> tv.netsky.app.R.drawable.thirdparty_bbc
        ThirdPartyProvider.ITV -> tv.netsky.app.R.drawable.thirdparty_itv
        ThirdPartyProvider.CHANNEL4 -> tv.netsky.app.R.drawable.thirdparty_channel4
        ThirdPartyProvider.MY5 -> tv.netsky.app.R.drawable.thirdparty_my5
    }
    androidx.compose.foundation.Image(
        painter = painterResource(res),
        contentDescription = provider.displayName,
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}

private fun providerColor(provider: ThirdPartyProvider): Color = when (provider) {
    ThirdPartyProvider.BBC -> Color(0xFF111111)
    ThirdPartyProvider.ITV -> Color(0xFFDEEB52)
    ThirdPartyProvider.CHANNEL4 -> Color(0xFF6700BC)
    ThirdPartyProvider.MY5 -> Color(0xFF2A2A2A)
}

@Composable
private fun ThirdPartyPosterRow(row: ThirdPartyRow, onOpen: (ThirdPartyShow) -> Unit) {
    Column(Modifier.padding(start = if (handheldLayout()) 16.dp else 36.dp, top = 8.dp)) {
        Text(row.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(row.shows, key = { "${it.provider}:${it.id}" }) { show ->
                Column(Modifier.width(136.dp)) {
                    FocusCard(
                        onClick = { onOpen(show) },
                        modifier = Modifier.fillMaxWidth().height(200.dp),
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            ThirdPartyPosterImage(show)
                            ProviderBadge(show.provider, Modifier.align(Alignment.TopStart).padding(6.dp))
                        }
                    }
                    Text(show.title, color = Color.White, fontSize = 14.sp, maxLines = 2)
                    show.subtitle?.let {
                        Text(it, color = Dim, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ThirdPartyPosterImage(show: ThirdPartyShow) {
    val url = show.imageUrl
    if (!url.isNullOrBlank()) {
        AsyncImage(
            model = url,
            contentDescription = show.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        Box(
            Modifier
                .fillMaxSize()
                .background(plateBrush(show.title.hashCode())),
            contentAlignment = Alignment.Center,
        ) {
            Text(show.title.take(24), color = Color.White.copy(alpha = 0.9f), fontWeight = FontWeight.Bold, maxLines = 3)
        }
    }
}

@Composable
private fun ProviderBadge(provider: ThirdPartyProvider, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        Text(
            when (provider) {
                ThirdPartyProvider.BBC -> "BBC"
                ThirdPartyProvider.ITV -> "ITV"
                ThirdPartyProvider.CHANNEL4 -> "C4"
                ThirdPartyProvider.MY5 -> "5"
            },
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
@Composable
private fun ProviderLoadFailure(
    label: String,
    detail: String?,
    onRetry: () -> Unit,
    onOpenApp: (() -> Unit)?,
) {
    Column(Modifier.padding(horizontal = if (handheldLayout()) 16.dp else 36.dp, vertical = 16.dp)) {
        Text(
            "Couldn't load $label",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            detail ?: "Check your connection and try again.",
            color = Dim,
            fontSize = 15.sp,
            modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionButton("Retry", primary = true, onClick = onRetry)
            if (onOpenApp != null) {
                ActionButton("Open app", onClick = onOpenApp)
            }
        }
    }
}

@Composable
private fun ThirdPartyStatus(text: String) {
    Text(
        text,
        color = Dim,
        fontSize = 18.sp,
        modifier = Modifier.padding(
            horizontal = if (handheldLayout()) 16.dp else 36.dp,
            vertical = 24.dp,
        ),
    )
}
