package tv.netsky.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import tv.netsky.app.AppContainer
import tv.netsky.core.model.Credit
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.PersonProfile

@Composable
fun PersonScreen(container: AppContainer, navigator: Navigator, personId: String, fallbackName: String, tmdbPersonId: String? = null) {
    var profile by remember(personId) { mutableStateOf<PersonProfile?>(null) }
    var movies by remember(personId) { mutableStateOf<List<MediaItem>>(emptyList()) }
    var shows by remember(personId) { mutableStateOf<List<MediaItem>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(personId, tmdbPersonId, fallbackName) {
        error = null
        coroutineScope {
            val profileJob = async {
                runCatching { container.backend.fetchPersonProfile(personId, fallbackName, tmdbPersonId) }.getOrNull()
            }
            val resolved = profileJob.await() ?: PersonProfile(id = personId.ifBlank { "tmdb:$tmdbPersonId" }, name = fallbackName)
            profile = resolved
            val jellyId = resolved.id.takeIf { it.isNotBlank() && !tv.netsky.core.tmdb.CreditsMerge.isTmdbOnly(it) }
                ?: runCatching { container.backend.resolveJellyfinPersonId(resolved.name) }.getOrNull()
            val moviesJob = async {
                if (jellyId != null) {
                    runCatching { container.backend.itemsFeaturingPerson(jellyId, movies = true) }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
            }
            val showsJob = async {
                if (jellyId != null) {
                    runCatching { container.backend.itemsFeaturingPerson(jellyId, movies = false) }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
            }
            movies = moviesJob.await()
            shows = showsJob.await()
            container.cache.remember(movies + shows)
        }
    }
    val person = profile ?: PersonProfile(personId, fallbackName)
    val face = Credit(person.id, person.name, imageTag = person.imageTag, tmdbPersonId = person.tmdbPersonId, imageUrl = person.imageUrl)
    val stacked = LocalConfiguration.current.screenWidthDp < 600
    LazyColumn(
        Modifier.fillMaxSize().background(Ink).padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ActionButton("Back") { navigator.back() }
                Spacer(Modifier.width(12.dp))
                Text(person.name, color = Mist, fontSize = 28.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        item {
            if (stacked) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    val urls = container.backend.personUrls(face)
                    ServerImage(urls, person.name.hashCode(), person.name, Modifier.size(140.dp).clip(CircleShape))
                    PersonDetails(person, Modifier.fillMaxWidth().padding(top = 16.dp))
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    val urls = container.backend.personUrls(face)
                    ServerImage(urls, person.name.hashCode(), person.name, Modifier.size(140.dp).clip(CircleShape))
                    PersonDetails(person, Modifier.padding(start = 20.dp).weight(1f))
                }
            }
        }
        if (error != null) {
            item { Text(error!!, color = Ember) }
        }
        if (movies.isNotEmpty()) {
            item {
                Text("Movies", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
            }
            items(movies, key = { it.id }) { item ->
                PersonTitleRow(item, container) {
                    container.cache.remember(listOf(item))
                    navigator.push(Route.Detail(item.id))
                }
            }
        }
        if (shows.isNotEmpty()) {
            item {
                Text("Shows", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
            }
            items(shows, key = { it.id }) { item ->
                PersonTitleRow(item, container) {
                    container.cache.remember(listOf(item))
                    navigator.push(Route.Detail(item.id))
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun PersonDetails(person: PersonProfile, modifier: Modifier = Modifier) {
    var expanded by remember(person.id) { mutableStateOf(false) }
    val moreInteraction = remember { MutableInteractionSource() }
    val moreFocused by moreInteraction.collectIsFocusedAsState()
    Column(modifier) {
        person.birthDate?.let { Text("Born $it${person.birthPlace?.let { p -> " · $p" } ?: ""}", color = Dim, fontSize = 14.sp) }
        person.deathDate?.let { Text("Died $it", color = Dim, fontSize = 14.sp) }
        val bio = person.overview?.trim().orEmpty()
        if (bio.isNotEmpty()) {
            Text(
                bio,
                color = Mist,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 6,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 10.dp),
            )
            if (bio.lineCount() > 6 || bio.length > 320) {
                Text(
                    if (expanded) "Less" else "More",
                    color = if (moreFocused) Color.White else FocusRing,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clickable(moreInteraction, indication = null) { expanded = !expanded }
                        .padding(vertical = 4.dp),
                )
            }
        }
    }
}

private fun String.lineCount(): Int = lines().size

@Composable
private fun PersonTitleRow(item: MediaItem, container: AppContainer, onOpen: () -> Unit) {
    FocusCard(onClick = onOpen, modifier = Modifier.fillMaxWidth().height(72.dp), shape = RoundedCornerShape(8.dp)) {
        Row(Modifier.fillMaxSize().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ServerImage(container.backend.posterUrls(item), item.artworkSeed, item.title, Modifier.size(48.dp))
            Text(item.title, color = Mist, fontSize = 16.sp, modifier = Modifier.padding(start = 12.dp))
        }
    }
}