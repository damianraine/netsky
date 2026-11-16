package tv.netsky.core.json

import kotlinx.serialization.json.Json

object NetSkyJson {
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        encodeDefaults = true
        coerceInputValues = true
    }
}
