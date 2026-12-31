# NimiVue Next — Phase 11 development

An independent Android/Kotlin development project for Dhiyugata Systems. Existing NimiVue, NimiFlow and NimiFusion are not modified.

## Present functionality (source implementation, not yet device-verified)
- Original Compose navigation: Library, Extensions, Player, Browse, Settings.
- Room-backed manual watchlist, search, watched status and confirmed removal.
- Offline cryptographic verification (APK v2/v3), metadata and SHA-256 review of user-selected local APKs. Exact comparison with current repository metadata requires package, version, artifact digest and signer to match. Exact matches can be handed to Android’s package installer after the user enables installs for this app and confirms in Android. NimiVue never silently installs or executes extension code.
- Local Media3 playback and opt-in direct same-origin HTTPS MP4 catalog playback with foreground lifecycle release. Explicit HTTPS repository metadata review with bounded JSON/protobuf responses and user-supplied signer fingerprint comparison. The only normal Android permission requested is Internet; no updater or production signing.
- Independent initial family of Aniyomi-shaped data models and an offline JSON catalog browser. Additional Android source-compat module with reference-shaped source, RxJava, filter, hoster and video declarations; first-party local and HTTPS metadata adapters through a compiled source host. Phase 7 adds a limited HTTP request/parse contract for browsing, search, details and episode metadata on a user-authorized catalog endpoint. Phase 8 adds URI, JSON, HTML and request-building utility declarations and a static DEX symbol audit against the actual host APK. Phase 9 adds scoped network dependencies, optional configuration declarations, saved first-party catalog profiles and a structured HTML metadata source. Full external source ABI and third-party execution remain unavailable.
- Kotlin unit tests for the reference metadata contract, playback checkpoint, local catalog and exact-artifact review policy; CI configuration for compile, lint and tests.

## Run verification
Install JDK 17, Android SDK platform 35 and Gradle 8.11.1 (or use Android Studio with that Gradle distribution). Configure SDK via ANDROID_HOME or local.properties, then:
```sh
gradle --no-daemon :source-api:test :source-compat:testDebugUnitTest :app:lintDebug :app:testDebugUnitTest :app:compileDebugKotlin
```
The project does not include a generated Gradle wrapper. The provided CI workflow is intended to run in this private repository with Actions enabled. The Phase 10 CI workflow prepares a private, verified debug device-test artifact after passing checks. No production APK or OTA has been distributed. The dev package is for isolated development, not a response to Play Protect flags; production signing and release identity are undecided.

## Compatibility
See docs/REFERENCE_AUDIT.md and docs/PHASE_CHECKPOINT.md and docs/PHASE2_CHECKPOINT.md and docs/PHASE3_CHECKPOINT.md and docs/PHASE4_CHECKPOINT.md and docs/PHASE5_CHECKPOINT.md and docs/PHASE6_CHECKPOINT.md and docs/PHASE7_CHECKPOINT.md and docs/PHASE8_CHECKPOINT.md and docs/PHASE9_CHECKPOINT.md and docs/PHASE10_CHECKPOINT.md. Metadata matching is not proof of compatibility, authenticity, or safe execution. Actual extension loading is intentionally absent pending ABI/dependency and security testing.
