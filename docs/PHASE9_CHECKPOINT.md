# Phase 9 — Source configuration and parsed HTML catalog support
Development version: 0.1.0-alpha09 (9).

## Implemented
- Per-source NetworkHelper implemented independently. It passes every GET through scope validation, existing DNS/HTTPS restrictions, response bounds and cancellation. It intentionally has no raw client, global DI service, proxy override or cookie access.
- Reference-shaped ConfigurableAnimeSource and Android PreferenceScreen declaration; optional source preference accessor fails closed unless implemented by a source. No arbitrary preference key access or external preference screen execution.
- First-party CatalogProfile holds a normalized directory and JSON/HTML format. The Browse screen can explicitly save the most recently successfully loaded profile, reuse it or forget it. No saved query, credentials, or implicit network contact. This profile store is separate from the compatibility preference declaration.
- Original ParsedAnimeHttpSource selector-based adaptation and HtmlCatalogSource, for structured HTML metadata catalogs owned by or authorized for the user. Uses the same scoped paths as the JSON protocol; no scripts, followed links, video URLs or scraping of unrelated pages. Pagination, title IDs and episode identities are validated.
- Controlled tests for HTML parsing, malformed document, duplicate IDs, wrong title identities, nonfinite episode numbers, profile validation, scope rejection, preference contract and ABI. The DEX audit now expects NetworkHelper and ParsedAnimeHttpSource declarations but still detects missing legacy raw clients and the no-argument AnimeHttpSource constructor.

## HTML protocol
Identical GET endpoints to Phase 7: popular?page=1, search?q=example&page=1, titles/one, titles/one/episodes.
The compatible HTML format is illustrated in fixtures/html-catalog.example.html. A single main with data-catalog-version="1" contains direct article children with unique data-title-id and h2[data-title]. A detail/episode response contains exactly one article matching the requested ID. The episode route nests li[data-episode-id] under ul[data-episodes]; optional data-number must be finite. Optional main data-next-page is true or false. The parsed metadata is limited to 300 titles, 250 episodes and bounded text. Documents are UTF-8 and capped at 256 KiB.

## Boundaries
Full legacy Aniyomi ABI, Injekt, general HTTP client, external extension runtime and video streaming remain unimplemented. Android device tests and live authorized catalog tests remain outstanding. No APK or OTA published. Existing apps remain unchanged.
