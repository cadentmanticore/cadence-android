package com.cadentelite.cadence.cloud

import com.cadentelite.cadence.settings.NetworkPolicy

object NetworkRules {
    private val optionalHosts = listOf("lrclib.net", "coverartarchive.org", "musicbrainz.org", "itunes.apple.com", "api.deezer.com", "mzstatic.com", "dzcdn.net")

    /** Returns why a request must not be sent, or null. The user's own Cadence server is always allowed. */
    fun blocked(policy: NetworkPolicy, host: String, cloudUrl: String): String? {
        val own = cloudUrl.substringAfter("://").substringBefore('/').substringBefore(':')
        if (own.isNotEmpty() && host == own) return null
        return when (policy) {
            NetworkPolicy.NORMAL -> null
            NetworkPolicy.OFFLINE -> "Offline mode is on"
            NetworkPolicy.SAVER -> if (optionalHosts.any { host == it || host.endsWith(".$it") }) "Skipped to save data" else null
        }
    }
}
