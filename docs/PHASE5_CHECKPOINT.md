# Phase 5 — Network and repository review

Phase 4 CI 52474281345 passed Kotlin compilation, source/compatibility/application tests, lint, APK assembly, merged manifest checks and own-debug-APK signature verification/tamper rejection.

## Implemented
- Independent OkHttp transport for user-requested repository metadata with standard TLS verification, HTTPS port 443, no URL credentials/query/fragment, no automatic redirects, no proxy, bounded 4 MiB responses/decompression, timeouts and coroutine cancellation.
- Public IPv4-only DNS routing; private IPv4 and loopback/link-local inputs are rejected. IPv6-only endpoints are not supported in this milestone.
- Legacy repo.json plus index.min.json, modern JSON or protobuf index/list structure, bounded entries, same-origin secondary indexes, duplicate package detection, and an exact comparison with the independently supplied expected signer fingerprint. A cross-origin index must be entered directly and reviewed separately. Metadata is not signed evidence and does not grant execution trust.
- Extensions screen includes explicit metadata review, search, locally saved repository address/pin (up to 20), refresh and remove. No repository is seeded or fetched automatically.
- App now declares Internet permission, limited in the implementation to the repository transport; static and merged-manifest checks still prohibit package installer, broad storage, and other unnecessary permissions.
- Six additional tests use synthetic metadata; protobuf/legacy parsing, pin mismatch, cross-origin rejection, unsafe URLs/IPs and bounded gzip.
- GET request construction compatibility functions. Remaining upstream networking dependencies are not complete.

## Security and limitations
No third-party APK download, install, runtime loading, streaming or automatic trust. The host-side apksigner verifier remains independent of in-app index preview. An index's claimed fingerprint is untrusted metadata even when it matches the user's expected value; actual artifact signatures and digest must be verified independently before any future use. No actual external repositories were accessed for this implementation. Nonstandard formats, IPv6-only servers, redirects, URL queries, alternative ports and cross-origin lists are unsupported. Use a direct final HTTPS index URL. Physical playback and extension compatibility testing still pending; CI is required for Phase 5.

No OTA or APK distribution.
