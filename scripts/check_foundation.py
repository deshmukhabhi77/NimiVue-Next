#!/usr/bin/env python3
from pathlib import Path
import xml.etree.ElementTree as ET
root = Path(__file__).resolve().parents[1]
app = root / "app" / "src" / "main"
manifest = ET.parse(app / "AndroidManifest.xml").getroot()
assert not manifest.findall("uses-permission"), "Phase 1 must not request permissions"
for path in (app / "res").rglob("*.xml"):
    ET.parse(path)
sources = list((app / "java").rglob("*.kt"))
assert len(sources) == 5
for path in sources:
    source = path.read_text()
    for forbidden in ["DexClassLoader", "PathClassLoader", "Class.forName(", "REQUEST_INSTALL_PACKAGES", "QUERY_ALL_PACKAGES"]:
        assert forbidden not in source, f"{path}: {forbidden}"
assert "Room.databaseBuilder" in "\n".join(p.read_text() for p in sources)
assert "testDebugUnitTest" in (root / ".github/workflows/verify.yml").read_text()
print(f"Static foundation checks passed: {len(sources)} Kotlin production files, valid XML, no declared permissions, no class loaders or package-install APIs. Not compilation or runtime tests.")
