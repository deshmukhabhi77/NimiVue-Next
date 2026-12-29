package com.dhiyugata.nimivue.next.extensions

/** Metadata contract observed in the reference application. No class loading or trust grant. */
object ExtensionContract {
    const val FEATURE = "tachiyomi.animeextension"
    const val SOURCE_CLASS = "tachiyomi.animeextension.class"
    const val LIBRARY_VERSION = "aniyomix.extensionLib"
    private val referenceVersions = setOf(14, 16, 17)

    fun assess(feature: Boolean, sourceClass: String?, declaredVersion: Int?): Assessment {
        if (!feature) return Assessment.NOT_EXTENSION
        if (sourceClass.isNullOrBlank()) return Assessment.INCOMPLETE
        if (declaredVersion == null || declaredVersion !in referenceVersions) return Assessment.UNKNOWN_VERSION
        return Assessment.METADATA_MATCH
    }
}

enum class Assessment {
    NOT_EXTENSION, INCOMPLETE, UNKNOWN_VERSION, METADATA_MATCH
}
