package eu.kanade.tachiyomi.util

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

/** Independent parser configuration; no application-wide dependency injector required. */
@OptIn(ExperimentalSerializationApi::class)
val defaultJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}
