package com.dhiyugata.nimivue.next.compat

import com.dhiyugata.nimivue.next.network.SourceUrlPolicy

enum class CatalogFormat { JSON, HTML }

/** Explicit user-owned catalog endpoint, with no authentication secrets or query parameters. */
data class CatalogProfile private constructor(val baseUrl: String, val format: CatalogFormat) {
    companion object {
        fun create(base: String, format: CatalogFormat) = CatalogProfile(SourceUrlPolicy.base(base.trim()).toString(), format)
    }
}
