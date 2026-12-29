# NimiVue Next 0.1.0-alpha10 — private device test

## Verify before installing
The GitHub Actions artifact is a development debug APK, not a production update. Package: com.dhiyugata.nimivue.next.dev; versionCode: 10. Check SHA256SUMS.txt and apk-identity.json against the exact downloaded file. Keep Android and Play Protect enabled. If installation is rejected, stop and report the exact warning; do not bypass it. A debug signature can differ from another CI build's signature. Do not uninstall existing apps or erase data merely to resolve an update error.

## Samsung Galaxy A15 5G test order
1. Install the exact verified debug artifact normally; check Settings shows 0.1.0-alpha10.
2. Test a short local video you own. Start manually, pause, seek, and exit.
3. With a short local video, press Power while playing. Verify playback stops; unlock and confirm no automatic playback. Repeat only if stable. If phone lags, heats unusually or reboots, stop testing, note the build/time/action and collect diagnostics if available.
4. Import a local metadata catalog and use Choose local video on an episode; verify the player opens the chosen file.
5. If an authorized compatible HTTPS catalog is available, select a marked direct MP4 episode. Confirm the URL shown; the player should stay idle until Play. Verify no playback resumes automatically after screen-off.
6. Try an unavailable or non-MP4 endpoint on an authorized test catalog. It should fail without repeated automatic retries. Verify leaving the player stops network activity.

No hardware result is implied by the build or unit tests. External extension execution remains disabled. In case of a reboot, discontinue playback tests and report the failure before proceeding.
