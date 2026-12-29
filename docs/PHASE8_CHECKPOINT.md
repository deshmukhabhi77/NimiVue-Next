# Phase 8 — Source utility compatibility and binary symbol inventory
Development version: 0.1.0-alpha08 (8).

## Implemented
- Independent reference-shaped URI resolution declarations (ResolvableAnimeSource and UriType).
- Independent configured JSON instance and Jsoup parsing helpers. HTML supplied to helpers is capped at 256 KiB; no HTML script execution, browsing or network fetching. Pinned Jsoup dependency.
- POST, PUT and DELETE request-construction helpers for API shape; they do not send requests or expand allowed catalog transport methods.
- A host-side static DEX audit of class, method and field references in selected extension-related namespaces, compared against actual definitions in the built host APK. It reports missing symbols and overlaps; no APK code runs.
- CI compiles original Java fixtures against independent minimal declarations, converts only the fixture bytecode to DEX with Android D8, then compares with the debug APK. Positive fixture checks model, URI, request, JSON and HTML symbols; negative fixture explicitly expects the unresolved no-argument AnimeHttpSource constructor, raw getClient and NetworkHelper. Fixtures do not include third-party material.
- Utility unit tests and existing Phase 1–7 checks remain active.

## Run an audit locally after building
```sh
python3 scripts/audit_extension_abi.py app/build/outputs/apk/debug/app-debug.apk /path/to/authorized-extension.apk
```
A raw DEX is accepted as well. The parser bounds ZIP size, number of DEX entries, member size and table indices; it does not verify signatures or execute instructions. Only selected dependency namespaces and references with a non-candidate-defined owner are checked. Inherited declarations found in the host are considered; Android platform, access flags, invocation type, reflection, runtime behavior, API edition semantics and other namespaces are outside scope. Missing entries are leads for investigation, not definitive runtime failures; zero missing symbols does not establish compatibility or trust. APK signatures are separately checked by the existing verifier.

## Remaining
External APK execution, general NetworkHelper/Injekt dependencies, full legacy AnimeHttpSource ABI, extension preference screens, parsed HTTP sources, real source fixtures and Android runtime validation remain pending. We deliberately do not provide arbitrary raw HTTP or dynamic execution as a workaround. No production signing, install, OTA or change to other projects.
