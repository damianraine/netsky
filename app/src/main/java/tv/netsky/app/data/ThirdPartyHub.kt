package tv.netsky.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import tv.netsky.core.thirdparty.BbcIblCatalogSource
import tv.netsky.core.thirdparty.Channel4CatalogSource
import tv.netsky.core.thirdparty.ItvxCatalogSource
import tv.netsky.core.thirdparty.My5CoronaCatalogSource
import tv.netsky.core.thirdparty.ThirdPartyCatalogService
import tv.netsky.core.thirdparty.ThirdPartyCatalogSnapshot

class ThirdPartyHub(
    private val scope: CoroutineScope,
    http: OkHttpClient,
    fireTv: Boolean,
) {
    private val fetcher = OkHttpThirdPartyFetcher(http)
    private val my5Platform = if (fireTv) "my5androidtv" else "my5android"
    private val service = ThirdPartyCatalogService(
        bbc = BbcIblCatalogSource(fetcher),
        itv = ItvxCatalogSource(fetcher, ItvxClientHeaders.html, ItvxClientHeaders.search),
        channel4 = Channel4CatalogSource(fetcher),
        my5 = My5CoronaCatalogSource(fetcher, my5Platform),
    )

    private val _snapshot = MutableStateFlow<ThirdPartyCatalogSnapshot?>(null)
    val snapshot: StateFlow<ThirdPartyCatalogSnapshot?> = _snapshot.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private var started = false

    fun warm() {
        if (started) return
        started = true
        scope.launch {
            _loading.value = true
            runCatching { service.snapshot(force = false) }.getOrNull()?.let { _snapshot.value = it }
            _loading.value = false
        }
    }

    fun refresh() {
        scope.launch {
            _loading.value = true
            runCatching { service.snapshot(force = true) }.getOrNull()?.let { _snapshot.value = it }
            _loading.value = false
        }
    }
}