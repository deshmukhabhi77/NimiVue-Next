package eu.kanade.tachiyomi.animesource

import android.content.SharedPreferences

typealias PreferenceScreen = androidx.preference.PreferenceScreen

/**
 * Optional reference-shaped configuration contract. Implementations must supply
 * their own scoped preferences; no global application context or arbitrary key access.
 */
interface ConfigurableAnimeSource : AnimeSource {
    fun getSourcePreferences(): SharedPreferences =
        throw UnsupportedOperationException("Source preferences must be explicitly supplied")
    fun setupPreferenceScreen(screen: PreferenceScreen)
}

fun ConfigurableAnimeSource.preferenceKey(): String {
    require(id > 0)
    return "source_$id"
}

fun ConfigurableAnimeSource.sourcePreferences(): SharedPreferences = getSourcePreferences()
