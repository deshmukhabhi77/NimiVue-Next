# Reference audit — 2026-12-29

Reference snapshot: NimiVue development repository commit 9530b74e8a0d75ebc9859bdd845c1df7d365dc54, derived from Aniyomi. The complete tree was inventoried; selected interface, dependency, loader and licensing files were read. This is not a complete line-by-line audit.

| Reference subsystem | Findings | Next action |
|---|---|---|
| source-api / AnimeSource, AnimeCatalogueSource, AnimeSourceFactory | Binary API names and signatures; coroutine and RxJava bridges, source IDs and factory contract | Pin ABI, inventory all transitive types, compile licensed compatibility module |
| AnimeHttpSource | OkHttp, NetworkHelper, Injekt, request helpers, source ID calculation | Implement or reuse licensed host shims; verify linkage using a controlled fixture |
| AnimeExtensionLoader | Feature tachiyomi.animeextension; metadata tachiyomi.animeextension.class; aniyomix.extensionLib; reference supported APIs 14, 16, 17 | Inspect metadata only first; do not execute arbitrary APKs |
| Extension manager | Artifact-level trust and signing checks precede class loading | Independent verification, explicit review, fail closed; security design and tests required |
| Existing data | Inherited database, app preferences, backup/migrations | Independent Room DB; import only after format and consent checks |
| Playback | Separate player/lifecycle work needed | Media3 development and screen-off lifecycle tests on actual device |

The reference LICENSE identifies Apache 2.0. No upstream source implementation is copied into this initial project; extension metadata identifiers are used for interoperability. Preserve applicable upstream LICENSE/NOTICE and attribution if any code is incorporated in the future. Do not bundle third-party source extensions or copyrighted media without authorization.

The intended extension interface compatibility is a functional design goal, not a way to circumvent app security enforcement. Keep Play Protect enabled, do not bypass signatures or OS protections, and address any detection via genuine review and remediation.
