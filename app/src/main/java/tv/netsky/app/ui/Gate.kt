package tv.netsky.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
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
            vault.preview -> navigator.replace(Route.Home(Section.ON_DEMAND))
            vault.jellyfin?.accessToken != null || vault.tvheadend != null -> navigator.replace(Route.Home(Section.ON_DEMAND))
            else -> navigator.replace(Route.Setup)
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
fun SetupScreen(container: AppContainer, navigator: Navigator) {
    var status by remember { mutableStateOf("looking around the living room") }
    var servers by remember { mutableStateOf<List<DiscoveredServer>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var manual by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf("http://") }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var rememberMe by remember { mutableStateOf(true) }
    var kind by remember { mutableStateOf(ServerKind.JELLYFIN) }
    val first = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { container.backend.discover { status = it } }
            .onSuccess { servers = it; status = if (it.isEmpty()) "nobody answered. type an address." else "found ${it.size}" }
            .onFailure { error = explain(it) }
        delay(200)
        runCatching { first.requestFocus() }
    }

    Row(Modifier.fillMaxSize().background(Ink).padding(48.dp)) {
        Column(Modifier.weight(1.1f).padding(end = 36.dp)) {
            Wordmark()
            Spacer(Modifier.height(16.dp))
            Text(
                "NetSky only talks to the servers you point it at. Posters come from your Jellyfin. Channel icons come from TVHeadend, or a logo folder you host.",
                color = Mist,
                fontSize = 20.sp,
                lineHeight = 28.sp,
            )
            Spacer(Modifier.height(22.dp))
            Text(status, color = Sky, fontFamily = FontFamily.Monospace)
            error?.let { Text(it, color = Coral, modifier = Modifier.padding(top = 10.dp)) }
            Spacer(Modifier.height(22.dp))
            Pill("just show me the interface", modifier = Modifier.focusRequester(first)) {
                container.session.update { it.copy(preview = true) }
                navigator.replace(Route.Home(Section.ON_DEMAND))
            }
            Spacer(Modifier.height(12.dp))
            Pill(if (manual) "hide the keyboard bit" else "type an address myself") { manual = !manual }
        }
        Column(Modifier.weight(1f)) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(servers, key = { it.id }) { server ->
                    FocusCard(onClick = {
                        address = server.baseUrl
                        kind = server.kind
                        manual = true
                    }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp)) {
                            Text(server.name, color = Mist, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                            Text(
                                "${if (server.kind == ServerKind.JELLYFIN) "Jellyfin" else "TVHeadend"}  ${server.baseUrl}",
                                color = Dim,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
            if (manual) {
                Spacer(Modifier.height(16.dp))
                Row {
                    Pill(if (kind == ServerKind.JELLYFIN) "Jellyfin" else "switch to Jellyfin") { kind = ServerKind.JELLYFIN }
                    Spacer(Modifier.width(10.dp))
                    Pill(if (kind == ServerKind.TVHEADEND) "TVHeadend" else "switch to TVHeadend") { kind = ServerKind.TVHEADEND }
                }
                Spacer(Modifier.height(12.dp))
                Field("address", address) { address = it }
                Field("name", user) { user = it }
                Field("password", password, secret = true) { password = it }
                Spacer(Modifier.height(8.dp))
                Pill(if (rememberMe) "remember this password" else "forget it when I leave") { rememberMe = !rememberMe }
                Spacer(Modifier.height(10.dp))
                Pill("connect") {
                    error = null
                    // launched below via state
                    status = "connecting"
                }
            }
        }
    }
    LaunchedEffect(status) {
        if (status != "connecting") return@LaunchedEffect
        val result = runCatching {
            if (kind == ServerKind.JELLYFIN) {
                container.backend.connectJellyfin(address, user, password, rememberMe)
            } else {
                container.backend.connectTvHeadend(address, user, password, rememberMe)
            }
        }
        result.onSuccess { navigator.replace(Route.Home(Section.ON_DEMAND)) }
            .onFailure { error = explain(it); status = "still here" }
    }
}

@Composable
fun Wordmark() {
    Row(verticalAlignment = Alignment.Bottom) {
        Text("NET", color = Mist, fontWeight = FontWeight.Black, fontSize = 64.sp, letterSpacing = 2.sp)
        Text("SKY", color = Sky, fontWeight = FontWeight.Black, fontSize = 64.sp, letterSpacing = 2.sp)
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
    androidx.compose.foundation.layout.Box(Modifier.padding(bottom = 10.dp)) {
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onChange,
            textStyle = androidx.compose.ui.text.TextStyle(color = Mist, fontSize = 20.sp, fontFamily = FontFamily.Monospace),
            visualTransformation = if (secret) {
                androidx.compose.ui.text.input.PasswordVisualTransformation()
            } else {
                androidx.compose.ui.text.input.VisualTransformation.None
            },
            modifier = Modifier
                .fillMaxWidth()
                .background(Panel, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                .padding(16.dp),
            decorationBox = { inner ->
                Column {
                    Text(label, color = Dim, fontSize = 12.sp)
                    inner()
                }
            },
        )
    }
}
