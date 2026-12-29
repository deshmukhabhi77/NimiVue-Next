#!/usr/bin/env python3
"""Compile original ABI fixtures against independent stand-ins, then inspect real APK DEX."""
import json
import os
import subprocess
import tempfile
from pathlib import Path
from audit_extension_abi import audit

STUBS = {
    "eu/kanade/tachiyomi/animesource/model/SAnime.java": """
package eu.kanade.tachiyomi.animesource.model;
public interface SAnime { String getTitle(); void setTitle(String value); }
""",
    "eu/kanade/tachiyomi/animesource/model/SEpisode.java": """
package eu.kanade.tachiyomi.animesource.model;
public interface SEpisode { String getName(); }
""",
    "eu/kanade/tachiyomi/animesource/AnimeSource.java": """
package eu.kanade.tachiyomi.animesource;
public interface AnimeSource { long getId(); String getName(); }
""",
    "eu/kanade/tachiyomi/animesource/online/ResolvableAnimeSource.java": """
package eu.kanade.tachiyomi.animesource.online;
public interface ResolvableAnimeSource {
    UriType getUriType(String uri);
}
""",
    "eu/kanade/tachiyomi/animesource/online/UriType.java": """
package eu.kanade.tachiyomi.animesource.online;
public interface UriType {
    final class Anime implements UriType { public static final Anime INSTANCE = new Anime(); }
}
""",
    "eu/kanade/tachiyomi/animesource/online/AnimeHttpSource.java": """
package eu.kanade.tachiyomi.animesource.online;
public abstract class AnimeHttpSource {
    public AnimeHttpSource() {}
    public abstract okhttp3.OkHttpClient getClient();
    public abstract String getHomeUrl();
}
""",
    "eu/kanade/tachiyomi/network/NetworkHelper.java": """
package eu.kanade.tachiyomi.network;
public class NetworkHelper {
    public String getBaseUrl() { throw new UnsupportedOperationException(); }
    public okhttp3.OkHttpClient getClient() { throw new UnsupportedOperationException(); }
}
""",
    "eu/kanade/tachiyomi/network/RequestsKt.java": """
package eu.kanade.tachiyomi.network;
public class RequestsKt {
    public static okhttp3.Request POST(String url, okhttp3.Headers headers,
         okhttp3.RequestBody body, okhttp3.CacheControl cache) { throw new UnsupportedOperationException(); }
}
""",
    "eu/kanade/tachiyomi/animesource/ConfigurableAnimeSource.java": """
package eu.kanade.tachiyomi.animesource;
public interface ConfigurableAnimeSource extends AnimeSource {}
""",
    "eu/kanade/tachiyomi/animesource/ConfigurableAnimeSourceKt.java": """
package eu.kanade.tachiyomi.animesource;
public class ConfigurableAnimeSourceKt {
    public static String preferenceKey(ConfigurableAnimeSource source) { throw new UnsupportedOperationException(); }
}
""",
    "eu/kanade/tachiyomi/animesource/online/ParsedAnimeHttpSource.java": """
package eu.kanade.tachiyomi.animesource.online;
public abstract class ParsedAnimeHttpSource extends AnimeHttpSource {}
""",
    "org/jsoup/nodes/Element.java": "package org.jsoup.nodes; public class Element {}",
    "eu/kanade/tachiyomi/util/JsoupExtensionsKt.java": """
package eu.kanade.tachiyomi.util;
public class JsoupExtensionsKt {
    public static int selectInt(org.jsoup.nodes.Element element, String css, int fallback) {
        throw new UnsupportedOperationException();
    }
}
""",
    "kotlinx/serialization/json/Json.java": "package kotlinx.serialization.json; public class Json {}",
    "eu/kanade/tachiyomi/util/JsonExtensionsKt.java": """
package eu.kanade.tachiyomi.util;
public class JsonExtensionsKt {
    public static kotlinx.serialization.json.Json getDefaultJson() { throw new UnsupportedOperationException(); }
}
""",
}
for name in ("Request", "Headers", "RequestBody", "CacheControl", "OkHttpClient"):
    STUBS[f"okhttp3/{name}.java"] = f"package okhttp3; public class {name} {{}}"

POSITIVE = """
package fixture;
import eu.kanade.tachiyomi.animesource.*;
import eu.kanade.tachiyomi.animesource.model.*;
import eu.kanade.tachiyomi.animesource.online.*;
import eu.kanade.tachiyomi.network.RequestsKt;
import eu.kanade.tachiyomi.util.*;
public class SupportedSymbols {
    public String metadata(AnimeSource source, SAnime anime, SEpisode episode) {
        anime.setTitle(source.getName());
        return anime.getTitle() + episode.getName() + source.getId();
    }
    public boolean uri(ResolvableAnimeSource source) {
        return source.getUriType("fixture:one") == UriType.Anime.INSTANCE;
    }
    public okhttp3.Request request(okhttp3.Headers headers, okhttp3.RequestBody body, okhttp3.CacheControl cache) {
        return RequestsKt.POST("https://example.org/fixture", headers, body, cache);
    }
    public int parse(org.jsoup.nodes.Element element) { return JsoupExtensionsKt.selectInt(element, ".number", 0); }
    public kotlinx.serialization.json.Json json() { return JsonExtensionsKt.getDefaultJson(); }
    public String config(ConfigurableAnimeSource source) { return ConfigurableAnimeSourceKt.preferenceKey(source); }
    public String parsed(ParsedAnimeHttpSource source) { return source.getHomeUrl(); }
    public String scoped(eu.kanade.tachiyomi.network.NetworkHelper helper) { return helper.getBaseUrl(); }
}
"""

NEGATIVE = """
package fixture;
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource;
import eu.kanade.tachiyomi.network.NetworkHelper;
public abstract class MissingSymbols extends AnimeHttpSource {
    public MissingSymbols() { super(); }
    public okhttp3.OkHttpClient rawClient(AnimeHttpSource s) { return s.getClient(); }
    public String existingHook(AnimeHttpSource s) { return s.getHomeUrl(); }
    public okhttp3.OkHttpClient rawHelper(NetworkHelper value) { return value.getClient(); }
}
"""


def run(*args):
    subprocess.run([str(a) for a in args], check=True)


def main():
    root = Path(__file__).resolve().parents[1]
    sdk = Path(os.environ["ANDROID_HOME"])
    d8 = sdk / "build-tools/35.0.0/d8"
    platform = sdk / "platforms/android-35/android.jar"
    host = root / "app/build/outputs/apk/debug/app-debug.apk"
    with tempfile.TemporaryDirectory(prefix="nimivue-abi-") as tmp:
        tmp = Path(tmp)
        sources = tmp / "stubs"
        classes = tmp / "stub_classes"
        classes.mkdir()
        for name, body in STUBS.items():
            p = sources / name
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(body)
        run("javac", "--release", "8", "-d", classes, *sorted(sources.rglob("*.java")))
        jar = tmp / "reference-declarations.jar"
        run("jar", "--create", "--file", jar, "-C", classes, ".")
        reports = {}
        for name, code in (("SupportedSymbols", POSITIVE), ("MissingSymbols", NEGATIVE)):
            source = tmp / (name + ".java")
            source.write_text(code)
            outputs = tmp / name
            outputs.mkdir()
            run("javac", "--release", "8", "-cp", jar, "-d", outputs, source)
            dex_dir = outputs / "dex"
            dex_dir.mkdir()
            run(d8, "--min-api", "26", "--lib", platform, "--classpath", jar,
                "--output", dex_dir, outputs / "fixture" / (name + ".class"))
            reports[name] = audit(host, dex_dir / "classes.dex")
        positive, negative = reports["SupportedSymbols"], reports["MissingSymbols"]
        assert positive["checked"]["methods"] >= 12, positive
        assert positive["checked"]["fields"] >= 1, positive
        assert not any(positive["unresolved"].values()), positive
        assert not positive["hostClassCollisions"], positive
        assert "Leu/kanade/tachiyomi/network/NetworkHelper;" not in negative["unresolved"]["classes"], negative
        assert "Leu/kanade/tachiyomi/network/NetworkHelper;->getClient()Lokhttp3/OkHttpClient;" in negative["unresolved"]["methods"], negative
        assert "Leu/kanade/tachiyomi/animesource/online/AnimeHttpSource;-><init>()V" in negative["unresolved"]["methods"], negative
        assert "Leu/kanade/tachiyomi/animesource/online/AnimeHttpSource;->getClient()Lokhttp3/OkHttpClient;" in negative["unresolved"]["methods"], negative
        assert not any("getHomeUrl" in method for method in negative["unresolved"]["methods"]), negative
        assert all(not report["executionAuthorized"] for report in reports.values())
        malformed = tmp / "malformed.dex"
        malformed.write_bytes(b"not a dex")
        try:
            audit(host, malformed)
        except ValueError:
            pass
        else:
            raise AssertionError("Malformed DEX accepted")
        print(json.dumps(reports, indent=2))
        print("DEX audit: independent supported and intentionally unresolved fixtures checked; no code executed.")


if __name__ == "__main__":
    main()
