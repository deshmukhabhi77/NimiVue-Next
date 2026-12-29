# Phase 3 initial catalog and compatibility models

Phase 2 CI run 52459334267 succeeded: Kotlin compile, lint, unit tests, merged manifest permission policy. Physical device testing remains pending.

## Implemented in source
- Independent Kotlin/JVM source-api module: initial reference-shaped anime, episode, paging, update and relation models under the required API namespace, with model factories and exact enum identifiers.
- Independent NimiCatalog interface and bounded local JSON metadata parser. App Browse tab supports import, title search, episode listing and saving titles to the independent Room library. Imported catalogs are session-only; saved titles are persistent.
- Offline artifact-review policy demands an independently verified signature plus an exact package, version, certificate set and APK SHA-256 match. The policy is tested separately and does not grant installation or code execution. Android-reported archive metadata is not independent verification.
- Six new JVM tests: catalog search, model copying, malformed version, duplicate IDs, model fields/default semantics and artifact identity.
- Reference license and provenance files included. No complete upstream app or third-party extension is bundled.

## Still required
- Remaining ABI: AnimeSource/AnimeCatalogueSource and factory interfaces, Rx bridge, AnimeFilter, Video/Hoster and legacy constructors, AnimeHttpSource and host networking/dependency adapters.
- Binary linkage testing using controlled fixture extensions, actual cryptographic APK verification, containment review, and signed extension test on device. No third-party runtime loading.
- The model slice is not a compatibility certification; compile/lint/JVM tests for phase 3 are pending CI. All production release signing/OTA work remains pending.

## Fixture
fixtures/local-catalog.example.json is a synthetic example, not a real service or streaming source. Import it using the Browse tab. No URLs or executable code are read by the local catalog.
