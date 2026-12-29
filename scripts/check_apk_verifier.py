#!/usr/bin/env python3
from pathlib import Path
import os
import tempfile
from verify_apk_identity import inspect_apk
import subprocess

build_tools = Path(os.environ["ANDROID_HOME"]) / "build-tools" / "35.0.0"
apk = Path("app/build/outputs/apk/debug/app-debug.apk")
evidence = inspect_apk(apk, build_tools)
assert evidence["package"] == "com.dhiyugata.nimivue.next.dev"
assert evidence["signatureVerification"] == "VERIFIED" and not evidence["trustGranted"]
assert len(evidence["sha256"]) == 64 and evidence["signerSha256"]
with tempfile.TemporaryDirectory(prefix="nimivue-verifier-test-") as temp:
    damaged = Path(temp) / "tampered.apk"
    data = bytearray(apk.read_bytes())
    # Alter a signed region while keeping the ZIP central directory intact.
    data[0] ^= 1
    damaged.write_bytes(data)
    try:
        inspect_apk(damaged, build_tools)
    except (ValueError, subprocess.CalledProcessError):
        pass
    else:
        raise AssertionError("Tampered artifact was not rejected")
print("APK verifier: own debug APK verified; tampered artifact rejected; no trust granted")
