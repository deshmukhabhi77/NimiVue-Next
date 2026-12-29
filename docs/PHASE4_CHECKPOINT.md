# Phase 4 — Source contracts and signature evidence

Phase 3 CI 52466399772 passed compilation, lint, JVM/application unit tests and merged manifest policy.

## Implemented in source
- Independent Android source-compat module: source and factory contracts, catalogue interface, filter/hoster/video/thumbnail data models and legacy constructor shapes. Retains names and signatures from the pinned reference rather than importing the inherited application.
- A controlled local catalogue source and factory; app's offline catalog now wraps its own adapter. RxJava 1 bridge accepts exactly one result, propagates error and unsubscribes on cancellation. Unsupported hoster/video defaults fail rather than recurse.
- Six compatibility tests including controlled source, no playback default, cancellation, multiple-value rejection, legacy model and JVM declaration checks.
- Host-side signature evidence tool checks a bounded APK snapshot through Android SDK apksigner (v2/v3) and aapt2; outputs package/version, signer and artifact SHA-256 without granting trust.
- CI will compile a private debug APK solely to verify the signature tool against a known valid file and a tampered copy. No upload, distribution, release signing, installer or OTA.

## Remaining
Not full compatibility: SerializableVideo/Hoster serializers, Android-specific preference/configuration contracts, network helper, Rx utility binary linkages, HTTP source classes and dependency injection are not implemented. Constructor/reflection tests are not a full ABI comparison or test against external APKs. No dynamic class loading; no Internet permission or code downloaded at runtime. Further ABI and containment review, independently verified extension artifacts and device tests are required. Reference notices remain in source-api/licenses.

The signature verifier is a development-side tool, not connected to the in-app metadata review; no execution decision is made from inspection data. Phase 4 CI and device stability not yet verified.
