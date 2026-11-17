package tv.netsky.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tv.netsky.app.AppContainer
import tv.netsky.app.data.explain
import tv.netsky.core.model.DiscoveredServer
import tv.netsky.core.model.ServerKind

@Composable
fun BootScreen(container: AppContainer, navigator: Navigator) {
    var line by remember { mutableStateOf("warming the aerial") }
    LaunchedEffect(Unit) {
        val vault = container.session.vault.value
        delay(700)
        when {
            vault.jellyfin?.accessToken != null || vault.tvheadend != null -> navigator.replace(Route.Home(Section.HOME))
            vault.offline || vault.preview -> navigator.replace(Route.Home(Section.HOME))
            else -> navigator.replace(Route.Arrival)
        }
    }
    Column(
        Modifier.fillMaxSize().background(Ink).padding(72.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Wordmark()
        Spacer(Modifier.height(18.dp))
        Text(line, color = Dim, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
    }
}

@Composable
fun ArrivalScreen(container: AppContainer, navigator: Navigator) {
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 720
    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(if (wide) 72.dp else 24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Wordmark(if (wide) 64.sp else 42.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            "Online uses Jellyfin and TVHeadend. Offline plays what is already saved on this device.",
            color = Dim,
            fontSize = if (wide) 18.sp else 16.sp,
            modifier = Modifier.fillMaxWidth(if (wide) 0.6f else 1f),
        )
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Pill("Online") { navigator.replace(Route.Setup) }
            Pill("Offline") {
                container.session.update { it.copy(offline = true, preview = false) }
                navigator.replace(Route.Home(Section.HOME))
            }
        }
    }
}

@Composable
fun SetupScreen(container: AppContainer, navigator: Navigator) {
    val vault by container.session.vault.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("looking around the living room") }
    var servers by remember { mutableStateOf<List<DiscoveredServer>>(emptyList()) }
    var jellyUrl by remember { mutableStateOf(vault.jellyfin?.baseUrl.orEmpty()) }
    var jellyUser by remember { mutableStateOf(vault.jellyfin?.username.orEmpty()) }
    var jellyPassword by remember { mutableStateOf("") }
    var jellyRemember by remember { mutableStateOf(true) }
    var jellyBusy by remember { mutableStateOf(false) }
    var jellyError by remember { mutableStateOf<String?>(null) }
    var tvhUrl by remember { mutableStateOf(vault.tvheadend?.baseUrl.orEmpty()) }
    var tvhUser by remember { mutableStateOf(vault.tvheadend?.username.orEmpty()) }
    var tvhPassword by remember { mutableStateOf(vault.tvheadend?.password.orEmpty()) }
    var tvhRemember by remember { mutableStateOf(true) }
    var tvhBusy by remember { mutableStateOf(false) }
    var tvhError by remember { mutableStateOf<String?>(null) }
    val jellyIn = !vault.jellyfin?.accessToken.isNullOrBlank()
    val tvhIn = vault.tvheadend != null

    LaunchedEffect(Unit) {
        val remembered = container.backend.remembered()
        if (remembered.isNotEmpty()) {
            servers = remembered
            status = "servers from last time are listed. looking again."
        }
        runCatching { container.backend.discover { status = it } }
            .onSuccess { found ->
                servers = (remembered + found).distinctBy { it.kind to it.baseUrl }
                status = if (servers.isEmpty()) "nobody answered. type both addresses." else "found ${servers.size}. sign in, then you are in."
                if (jellyUrl.isBlank()) {
                    found.firstOrNull { it.kind == ServerKind.JELLYFIN }?.let { jellyUrl = it.baseUrl }
                }
                if (tvhUrl.isBlank()) {
                    found.firstOrNull { it.kind == ServerKind.TVHEADEND }?.let { tvhUrl = it.baseUrl }
                }
            }
            .onFailure { status = explain(it) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Wordmark(36.sp)
            Spacer(Modifier.width(16.dp))
            Text(status, color = Sky, fontFamily = FontFamily.Monospace, fontSize = 14.sp, modifier = Modifier.weight(1f))
            if (jellyIn || tvhIn) {
                Pill(if (jellyIn && tvhIn) "both signed in, come in" else "come in") {
                    navigator.replace(Route.Home(Section.HOME))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 800
        if (wide) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ServerPanes(container, servers, jellyUrl, { jellyUrl = it }, jellyUser, { jellyUser = it }, jellyPassword, { jellyPassword = it }, jellyRemember, { jellyRemember = !jellyRemember }, jellyBusy, jellyError, { jellyBusy = true; jellyError = null; scope.launch { runCatching { container.backend.connectJellyfin(jellyUrl, jellyUser, jellyPassword, true) }.onFailure { jellyError = explain(it) }; jellyBusy = false } }, tvhUrl, { tvhUrl = it }, tvhUser, { tvhUser = it }, tvhPassword, { tvhPassword = it }, tvhRemember, { tvhRemember = !tvhRemember }, tvhBusy, tvhError, { tvhBusy = true; tvhError = null; scope.launch { runCatching { container.backend.connectTvHeadend(tvhUrl, tvhUser, tvhPassword, true) }.onFailure { tvhError = explain(it) }; tvhBusy = false } })
            }
        } else {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ServerPanesStacked(container, servers, jellyUrl, { jellyUrl = it }, jellyUser, { jellyUser = it }, jellyPassword, { jellyPassword = it }, jellyRemember, { jellyRemember = !jellyRemember }, jellyBusy, jellyError, { jellyBusy = true; jellyError = null; scope.launch { runCatching { container.backend.connectJellyfin(jellyUrl, jellyUser, jellyPassword, true) }.onFailure { jellyError = explain(it) }; jellyBusy = false } }, tvhUrl, { tvhUrl = it }, tvhUser, { tvhUser = it }, tvhPassword, { tvhPassword = it }, tvhRemember, { tvhRemember = !tvhRemember }, tvhBusy, tvhError, { tvhBusy = true; tvhError = null; scope.launch { runCatching { container.backend.connectTvHeadend(tvhUrl, tvhUser, tvhPassword, true) }.onFailure { tvhError = explain(it) }; tvhBusy = false } })
            }
        }
        Spacer(Modifier.height(8.dp))
        Pill("just show me the interface") {
            container.session.update { it.copy(preview = true, offline = false) }
            navigator.replace(Route.Home(Section.HOME))
        }
    }
}

@Composable
private fun RowScope.ServerPanes(
    container: AppContainer,
    servers: List<DiscoveredServer>,
    jellyUrl: String,
    onJellyUrl: (String) -> Unit,
    jellyUser: String,
    onJellyUser: (String) -> Unit,
    jellyPassword: String,
    onJellyPassword: (String) -> Unit,
    jellyRemember: Boolean,
    onJellyRemember: () -> Unit,
    jellyBusy: Boolean,
    jellyError: String?,
    onJelly: () -> Unit,
    tvhUrl: String,
    onTvhUrl: (String) -> Unit,
    tvhUser: String,
    onTvhUser: (String) -> Unit,
    tvhPassword: String,
    onTvhPassword: (String) -> Unit,
    tvhRemember: Boolean,
    onTvhRemember: () -> Unit,
    tvhBusy: Boolean,
    tvhError: String?,
    onTvh: () -> Unit,
) {
    val vault by container.session.vault.collectAsStateWithLifecycle()
    val jellyIn = !vault.jellyfin?.accessToken.isNullOrBlank()
    val paneMod = Modifier.weight(1f).fillMaxHeight()
    LoginPane(
        title = "Jellyfin",
        detail = servers.firstOrNull { it.kind == ServerKind.JELLYFIN }?.name ?: "films and series",
        signedIn = jellyIn,
        signedInAs = vault.jellyfin?.let { "${it.username} at ${it.serverName}" },
        choices = servers.filter { it.kind == ServerKind.JELLYFIN },
        address = jellyUrl,
        onAddress = onJellyUrl,
        user = jellyUser,
        onUser = onJellyUser,
        password = jellyPassword,
        onPassword = onJellyPassword,
        remember = jellyRemember,
        onRemember = onJellyRemember,
        busy = jellyBusy,
        error = jellyError,
        onSubmit = onJelly,
        modifier = paneMod,
    )
    LoginPane(
        title = "TVHeadend",
        detail = servers.firstOrNull { it.kind == ServerKind.TVHEADEND }?.name ?: "live channels",
        signedIn = vault.tvheadend != null,
        signedInAs = vault.tvheadend?.serverName,
        choices = servers.filter { it.kind == ServerKind.TVHEADEND },
        address = tvhUrl,
        onAddress = onTvhUrl,
        user = tvhUser,
        onUser = onTvhUser,
        password = tvhPassword,
        onPassword = onTvhPassword,
        remember = tvhRemember,
        onRemember = onTvhRemember,
        busy = tvhBusy,
        error = tvhError,
        onSubmit = onTvh,
        modifier = paneMod,
    )
}

@Composable
private fun ServerPanesStacked(
    container: AppContainer,
    servers: List<DiscoveredServer>,
    jellyUrl: String,
    onJellyUrl: (String) -> Unit,
    jellyUser: String,
    onJellyUser: (String) -> Unit,
    jellyPassword: String,
    onJellyPassword: (String) -> Unit,
    jellyRemember: Boolean,
    onJellyRemember: () -> Unit,
    jellyBusy: Boolean,
    jellyError: String?,
    onJelly: () -> Unit,
    tvhUrl: String,
    onTvhUrl: (String) -> Unit,
    tvhUser: String,
    onTvhUser: (String) -> Unit,
    tvhPassword: String,
    onTvhPassword: (String) -> Unit,
    tvhRemember: Boolean,
    onTvhRemember: () -> Unit,
    tvhBusy: Boolean,
    tvhError: String?,
    onTvh: () -> Unit,
) {
    val vault by container.session.vault.collectAsStateWithLifecycle()
    LoginPane(
        title = "Jellyfin",
        detail = servers.firstOrNull { it.kind == ServerKind.JELLYFIN }?.name ?: "films and series",
        signedIn = !vault.jellyfin?.accessToken.isNullOrBlank(),
        signedInAs = vault.jellyfin?.let { "${it.username} at ${it.serverName}" },
        choices = servers.filter { it.kind == ServerKind.JELLYFIN },
        address = jellyUrl,
        onAddress = onJellyUrl,
        user = jellyUser,
        onUser = onJellyUser,
        password = jellyPassword,
        onPassword = onJellyPassword,
        remember = jellyRemember,
        onRemember = onJellyRemember,
        busy = jellyBusy,
        error = jellyError,
        onSubmit = onJelly,
        modifier = Modifier.fillMaxWidth(),
        scroll = false,
    )
    LoginPane(
        title = "TVHeadend",
        detail = servers.firstOrNull { it.kind == ServerKind.TVHEADEND }?.name ?: "live channels",
        signedIn = vault.tvheadend != null,
        signedInAs = vault.tvheadend?.serverName,
        choices = servers.filter { it.kind == ServerKind.TVHEADEND },
        address = tvhUrl,
        onAddress = onTvhUrl,
        user = tvhUser,
        onUser = onTvhUser,
        password = tvhPassword,
        onPassword = onTvhPassword,
        remember = tvhRemember,
        onRemember = onTvhRemember,
        busy = tvhBusy,
        error = tvhError,
        onSubmit = onTvh,
        modifier = Modifier.fillMaxWidth(),
        scroll = false,
    )
}

@Composable
private fun LoginPane(
    title: String,
    detail: String,
    signedIn: Boolean,
    signedInAs: String?,
    choices: List<DiscoveredServer>,
    address: String,
    onAddress: (String) -> Unit,
    user: String,
    onUser: (String) -> Unit,
    password: String,
    onPassword: (String) -> Unit,
    remember: Boolean,
    onRemember: () -> Unit,
    busy: Boolean,
    error: String?,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    scroll: Boolean = true,
) {
    var editing by remember { mutableStateOf(!signedIn) }
    LaunchedEffect(signedIn) { if (signedIn) editing = false }
    val scrolling = if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier
    Column(
        modifier
            .background(Panel, androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
            .then(scrolling)
            .padding(16.dp),
    ) {
        Text(title, color = Mist, fontWeight = FontWeight.Black, fontSize = 26.sp)
        Text(detail, color = Dim, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
        if (signedIn && !editing) {
            Spacer(Modifier.height(12.dp))
            Text("signed in", color = Good, fontFamily = FontFamily.Monospace)
            signedInAs?.let { Text(it, color = Mist, fontSize = 16.sp) }
            Spacer(Modifier.height(12.dp))
            Pill("sign in again") { editing = true }
            return@Column
        }
        if (choices.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                choices.forEach { server ->
                    Pill(server.name) { onAddress(server.baseUrl) }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Field("address", address, onChange = onAddress)
        Field("name", user, onChange = onUser)
        Field("password", password, secret = true, onChange = onPassword)
        Text("kept on this device", color = Dim, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Pill(if (busy) "signing in" else "sign in", onClick = { if (!busy) onSubmit() })
        error?.let {
            Text(it, color = Coral, fontSize = 16.sp, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
fun Wordmark(size: androidx.compose.ui.unit.TextUnit = 64.sp) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text("NET", color = Mist, fontWeight = FontWeight.Black, fontSize = size, letterSpacing = 1.sp)
        Text("SKY", color = Sky, fontWeight = FontWeight.Black, fontSize = size, letterSpacing = 1.sp)
    }
}

@Composable
fun Pill(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusCard(onClick = onClick, modifier = modifier, shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp)) {
        Text(label, color = Mist, modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp), fontSize = 18.sp)
    }
}

@Composable
fun Field(label: String, value: String, secret: Boolean = false, onChange: (String) -> Unit) {
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    var editing by remember { mutableStateOf(false) }
    val requester = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.activity.compose.BackHandler(enabled = editing) {
        editing = false
        keyboard?.hide()
        focus.clearFocus()
    }
    if (!editing) {
        val shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
        var focused by remember { mutableStateOf(false) }
        Column(
            Modifier
                .padding(bottom = 10.dp)
                .fillMaxWidth()
                .clip(shape)
                .border(if (focused) 4.dp else 2.dp, if (focused) Sky else Line, shape)
                .background(Panel)
                .onFocusChanged { focused = it.isFocused }
                .clickable { editing = true }
                .padding(16.dp),
        ) {
            Text(label, color = Dim, fontSize = 12.sp)
            Text(
                when {
                    value.isBlank() -> "tap to type"
                    secret -> "••••••"
                    else -> value
                },
                color = Mist,
                fontFamily = FontFamily.Monospace,
                fontSize = 18.sp,
            )
        }
    } else {
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = { onChange(it.replace("\n", "").replace("\r", "")) },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                keyboardType = if (secret) {
                    androidx.compose.ui.text.input.KeyboardType.Password
                } else {
                    androidx.compose.ui.text.input.KeyboardType.Uri
                },
            ),
            textStyle = androidx.compose.ui.text.TextStyle(color = Mist, fontSize = 20.sp, fontFamily = FontFamily.Monospace),
            visualTransformation = if (secret) {
                androidx.compose.ui.text.input.PasswordVisualTransformation()
            } else {
                androidx.compose.ui.text.input.VisualTransformation.None
            },
            modifier = Modifier
                .padding(bottom = 8.dp)
                .fillMaxWidth()
                .background(Panel, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                .padding(16.dp)
                .focusRequester(requester),
            decorationBox = { inner ->
                Column {
                    Text(label, color = Dim, fontSize = 12.sp)
                    inner()
                }
            },
        )
        LaunchedEffect(editing) {
            requester.requestFocus()
            keyboard?.show()
        }
        Pill("done, hide keyboard") {
            editing = false
            keyboard?.hide()
            focus.clearFocus()
        }
    }
}
