# Phase 6 — Extension identity and controlled source host
Development version: 0.1.0-alpha06 (6).

## Implemented
- Verify a private, bounded snapshot of a user-selected local APK using apksig 8.9.2, requiring successful v2/v3 verification for minimum supported API 26. Failed verification or unavailable verifier fails closed.
- Cross-check cryptographic signer evidence against Android-reported current signers before matching.
- Compare against the current repository preview: exact package, version code, SHA-256 of the APK, and publisher fingerprint. Missing digest, duplicate package, missing evidence, and different signers do not match. A fingerprint is a user-supplied pin, not a trust grant.
- Route imported local catalogs through a first-party compiled factory and source host. No external APK code is executed.
- Add JVM tests for authentic debug APK signature verification, tampered/malformed APK rejection, repository identity match/mismatch, and source host routing. The app unit-test task builds the debug fixture first. Existing host verifier and manifest checks stay enabled.

## Boundaries
No package installation, external class loading, auto-update, production signing or distribution. No change to development package identity, other apps, or Android protections. A verified signature is not a malware/safety verdict. Exact index comparison is not execution authorization. A repository without a published artifact hash cannot produce an exact match. The app does not persist an approval decision. The JVM tests are not Android hardware or runtime verification; device-level verifier compatibility and real extension ABI/dependency testing remain open.
