#!/usr/bin/env python3
from pathlib import Path
import xml.etree.ElementTree as ET

files = list(Path("app/build/intermediates/merged_manifests").glob("**/AndroidManifest.xml"))
single = list(Path("app/build/intermediates/merged_manifest").glob("**/AndroidManifest.xml"))
files = files or single
assert files, "Merged manifest not found; cannot verify permissions"
android = "{http://schemas.android.com/apk/res/android}"
for file in files:
    root = ET.parse(file).getroot()
    permissions = [p.get(android + "name") for p in root if p.tag.startswith("uses-permission")]
    # AndroidX can add an app-scoped signature permission for safe dynamic receiver registration.
    app_id = root.get("package")
    allowed = {"android.permission.INTERNET", "android.permission.REQUEST_INSTALL_PACKAGES", f"{app_id}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"}
    assert "android.permission.INTERNET" in permissions
    assert set(permissions) <= allowed, f"Unexpected requested permissions in {file}: {permissions}"
    player = [a for a in root.findall("./application/activity") if a.get(android + "name","").endswith(".LocalPlayerActivity")]
    assert len(player) == 1 and player[0].get(android + "exported") == "false", "Player must not be exported"
    print(file, "verified", permissions)
