#!/usr/bin/env python3
from pathlib import Path
import xml.etree.ElementTree as ET
root = Path(__file__).resolve().parents[1]
app = root / "app" / "src" / "main"
manifest = ET.parse(app / "AndroidManifest.xml").getroot()
requested = {p.get("{http://schemas.android.com/apk/res/android}name") for p in manifest.findall("uses-permission")
             if p.get("{http://schemas.android.com/tools}node") != "remove"}
assert requested == {"android.permission.INTERNET", "android.permission.REQUEST_INSTALL_PACKAGES"}, "Unexpected app-requested permissions"
for path in (app / "res").rglob("*.xml"):
    ET.parse(path)
sources = list((app / "java").rglob("*.kt")) + list((root / "source-api" / "src" / "main").rglob("*.kt"))
sources += list((root / "source-compat" / "src" / "main").rglob("*.kt"))
assert len(sources) == 45
for path in sources:
    source = path.read_text()
    for forbidden in ["DexClassLoader", "PathClassLoader", "Class.forName(", "REQUEST_INSTALL_PACKAGES", "QUERY_ALL_PACKAGES"]:
        assert forbidden not in source, f"{path}: {forbidden}"
assert "Room.databaseBuilder" in "\n".join(p.read_text() for p in sources)
assert "testDebugUnitTest" in (root / ".github/workflows/verify.yml").read_text()
print(f"Static foundation checks passed: {len(sources)} Kotlin production files, valid XML, only Internet and Android's user-confirmed install handoff permissions, no class loaders or package enumeration. Not compilation or runtime tests.")
