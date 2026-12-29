# NimiVue Next — Phase 1 foundation

An independent Android/Kotlin development project for Dhiyugata Systems. Existing NimiVue, NimiFlow and NimiFusion are not modified.

## Present functionality (source implementation, not yet device-verified)
- Original Compose navigation: Library, Extensions, Settings.
- Room-backed manual watchlist, search, watched status and confirmed removal.
- Offline review of user-selected local extension APK metadata and SHA-256. No installation, third-party class execution, or trust grant.
- Zero declared Android permissions. No network client, updater, player, or production signing.
- Kotlin unit tests for the reference metadata contract; CI configuration for compile, lint and tests.

## Run verification
Install JDK 17, Android SDK platform 35 and Gradle 8.11.1 (or use Android Studio with that Gradle distribution). Configure SDK via ANDROID_HOME or local.properties, then:
```sh
gradle --no-daemon :app:lintDebug :app:testDebugUnitTest :app:compileDebugKotlin
```
The project does not include a generated Gradle wrapper. The provided CI workflow is intended to run in this private repository with Actions enabled. No APK has been distributed. The dev package is for isolated development, not a response to Play Protect flags; production signing and release identity are undecided.

## Compatibility
See docs/REFERENCE_AUDIT.md and docs/PHASE_CHECKPOINT.md. Metadata matching is not proof of compatibility, authenticity, or safe execution. Actual extension loading is intentionally absent pending ABI/dependency and security testing.
