# Phase 2 local playback and extension review — 2026-12-29

Initial Phase 1 CI run 52456994360 failed before compilation: sdkmanager was not in PATH. Phase 2 uses the SDK manager's full path on Ubuntu 24.04, as in the earlier working build workflow.

## Implemented in source
- Media3/ExoPlayer 1.6.1 local document playback. Only content URIs from the Android document picker; no media fetching or network access.
- Non-exported player activity, controls, saved play position, and explicit play after resume.
- Player release on pause, stop and destruction. No automatic restart, foreground service, network playback, PiP or wake lock. This is a conservative initial behavior, not evidence of a reboot fix.
- Extension archive review now includes version code and Android-reported certificate SHA-256 hashes. These are inspection metadata only, not proof of trust; no third-party execution.
- Static source and merged-manifest checks, plus three unit tests of playback checkpoint behavior.
- Source API inventory: 54 Kotlin files in the reference source-api module, including 26 anime-specific files. The next compatibility milestone must reproduce the correct JVM ABI, dependency bridges, and model signatures or use properly licensed upstream components. Metadata matching alone cannot load extensions.

## Unverified
Android compilation, lint, unit test execution, playback, screen-off stability, and device behavior remain subject to CI/device tests. No APK distribution or OTA. No change to signing or development identifier. Existing apps remain untouched.

## Device test plan (after verified build)
Use a short local video you own. Verify play/pause/seek; press power during playback, wait, unlock; confirm no auto-play and resume position; repeat three times; test back/rotation and app switching. If the device reboots, stop testing and collect system diagnostics before retrying. Test extension report with a known authorized fixture, no execution. 
