package tv.netsky.core.store

import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import tv.netsky.core.json.NetSkyJson
import tv.netsky.core.model.NetSkySettings
import tv.netsky.core.model.ServerVault

object SettingsCodec {
    fun encode(settings: NetSkySettings): String = NetSkyJson.json.encodeToString(settings)

    fun decode(raw: String?): NetSkySettings {
        if (raw.isNullOrBlank()) return NetSkySettings()
        return try {
            NetSkyJson.json.decodeFromString<NetSkySettings>(raw)
        } catch (_: SerializationException) {
            NetSkySettings()
        } catch (_: IllegalArgumentException) {
            NetSkySettings()
        }
    }
}

object VaultCodec {
    fun encode(vault: ServerVault): String = NetSkyJson.json.encodeToString(vault.withoutForgottenSecrets())

    fun decode(raw: String?): ServerVault {
        if (raw.isNullOrBlank()) return ServerVault()
        return try {
            NetSkyJson.json.decodeFromString<ServerVault>(raw).withoutForgottenSecrets()
        } catch (_: SerializationException) {
            ServerVault()
        } catch (_: IllegalArgumentException) {
            ServerVault()
        }
    }
}
