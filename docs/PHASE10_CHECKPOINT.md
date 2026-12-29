# Phase 10 — Catalog player integration and private debug artifact
Version 0.1.0-alpha10 (10).

- Both catalog modes let the user choose a local video for an episode. Remote catalog episodes can opt in to direct MP4 with JSON "mp4": true or HTML data-video="mp4".
- The player never accepts a catalog-selected remote URL. It constructs an exact same-origin HTTPS route: titles/<title-id>/episodes/<episode-id>/video.mp4, with safe identifiers only. The user confirms the endpoint before opening the player.
- Media3 uses a per-player scoped OkHttp call factory, same public DNS restrictions, no proxy, redirects, credentials or alternate URL, only GET; success responses must be 200/206 with video/mp4 and identity encoding. Progressive MP4 extractors only. No HLS/DASH, playback headers from extensions, torrents, DRM or arbitrary third-party execution.
- Remote player remains idle until Play; release cancels network calls and releases the player on pause/stop/destroy. Smaller load-control buffer durations; no automatic retry policy for remote media. Android runtime and reboot behavior are not proven.
- Phase 10 CI prepares a private debug APK, SHA-256 checksum, signer evidence and test plan after all checks. No GitHub release or OTA, no changes to signing identity or existing apps.
- Tests cover advertised targets, malformed identifiers, exact URL/method/header restrictions, MP4 response checks, cancellation after close and JSON/HTML hints. No live streaming server was contacted in these tests.

## Remaining gaps
The host still has only a partial reference ABI. Full legacy AnimeHttpSource, raw client and global dependency injection, external extension runtime, preference screen execution, video resolution and other formats remain open. The APK does not load third-party extension code. Physical device validation and actual authorized network media playback remain required.
