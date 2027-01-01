package tv.netsky.app.data

import android.util.Log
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
import tv.netsky.core.thirdparty.ThirdPartyLog

class ThirdPartyHub(
    private val scope: CoroutineScope,
    http: OkHttpClient,
    private val fireTv: Boolean,
) {
    private val fetcher = OkHttpThirdPartyFetcher(http)
    private val platform = if (fireTv) "ctv" else "dotcom"
    private val log: ThirdPartyLog = { message -> Log.i("NetSkyThirdParty", message) }
    private val service = ThirdPartyCatalogService(
        bbc = BbcIblCatalogSource(fetcher, tvDevice = fireTv, log = log),
        itv = ItvxCatalogSource(fetcher, platform = platform, log = log),
        channel4 = Channel4CatalogSource(fetcher),
        my5 = My5CoronaCatalogSource(fetcher, if (fireTv) "my5androidtv" else "my5android"),
    )

    private val _snapshot = MutableStateFlow<ThirdPartyCatalogSnapshot?>(null)
    val snapshot: StateFlow<ThirdPartyCatalogSnapshot?> = _snapshot.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private var started = false

    fun warm() {
        if (started) return
        started = true
        refresh()
    }

    fun refresh() {
        scope.launch {
            _loading.value = true
            runCatching { service.snapshot(force = true) }
                .onSuccess { _snapshot.value = it }
                .onFailure { error ->
                    Log.w("NetSkyThirdParty", "catalog refresh failed", error)
                }
            _loading.value = false
        }
    }
}