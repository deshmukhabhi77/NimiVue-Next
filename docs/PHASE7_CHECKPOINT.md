# Phase 7 — Controlled HTTP metadata sources
Development version: 0.1.0-alpha07 (7).

## Scope
- Original partial AnimeHttpSource request/parse abstraction in the compatibility namespace. Supports suspend and cancellable legacy Rx calls for popular, search, detail and episode operations.
- First-party HttpCatalogSource routes through the built-in source host; the Browse screen offers local and HTTPS catalog modes.
- Dedicated source URL policy requires a user-entered HTTPS directory, same origin and path prefix, fixed query keys, limited page numbers and safe identifiers. Existing DNS restrictions, no redirects, no proxies and cancellation apply. Responses and decompression are capped at 256 KiB.
- Controlled tests cover request construction, paging, search, details, episodes, mismatched identities, unsafe URLs, oversized responses and Rx cancellation. Production network paths are not contacted by these fixtures.
- No public raw HTTP client, general dependency injection, arbitrary APK execution, streaming or external source compatibility claim.

## Catalog protocol
Host an authorized HTTPS directory (ending in /) with the following GET routes, returning UTF-8 JSON:
- popular?page=1
- search?q=example&page=1
- titles/one
- titles/one/episodes

Every response uses the existing version 1 catalog document envelope. List responses may include a boolean hasNextPage; detail and episode responses must contain exactly one title with the requested ID. The existing format limits 300 titles, 250 episodes per title, and bounded text. Example fixture (original metadata, not a live service):
```json
{"version":1,"hasNextPage":false,"titles":[{"id":"one","title":"Original fixture","description":"Example description","episodes":[{"id":"e1","name":"First episode","number":1}]}]}
```
No playback URLs or media are loaded. The user must host or have authorization for a compatible catalog server. Third-party Aniyomi extensions do not yet run: full ABI, dependencies and device-level execution design remain open. No production signing, APK release, or OTA.
