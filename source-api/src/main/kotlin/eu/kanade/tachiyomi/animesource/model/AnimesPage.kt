package eu.kanade.tachiyomi.animesource.model

class AnimesPage(val animes: List<SAnime>, val hasNextPage: Boolean) {
    @Deprecated("Use animes")
    operator fun component1() = animes
    @Deprecated("Use hasNextPage")
    operator fun component2() = hasNextPage
    @Deprecated("Construct a page explicitly")
    fun copy(animes: List<SAnime> = this.animes, hasNextPage: Boolean = this.hasNextPage) =
        AnimesPage(animes, hasNextPage)
}
