#!/usr/bin/env python3
"""Host-side APK signature evidence. Never install, execute, or grant trust."""
import argparse
import hashlib
import json
import re
import subprocess
import tempfile
from pathlib import Path

MAX_BYTES = 64 * 1024 * 1024

def inspect_apk(apk: Path, build_tools: Path):
    # Verify a bounded snapshot, not a file that can change between hash and verification.
    with tempfile.TemporaryDirectory(prefix="nimivue-apk-review-") as temp:
        snapshot = Path(temp) / "artifact.apk"
        with apk.open("rb") as origin, snapshot.open("wb") as target:
            digest = hashlib.sha256()
            total = 0
            while True:
                block = origin.read(65536)
                if not block:
                    break
                total += len(block)
                if total > MAX_BYTES:
                    raise ValueError("APK exceeds 64 MiB review limit")
                digest.update(block)
                target.write(block)

        verified = subprocess.run(
            [str(build_tools / "apksigner"), "verify", "--min-sdk-version", "26",
             "--verbose", "--print-certs", str(snapshot)],
            text=True, capture_output=True, check=True, timeout=60,
        ).stdout
        if not re.search(r"^Verified using v[23] scheme .*: true\s*$", verified, re.MULTILINE):
            raise ValueError("APK does not report v2/v3 signature verification")
        signer_matches = re.findall(r"^Signer #([0-9]+) certificate SHA-256 digest: ([0-9a-fA-F]{64})\s*$",
                                    verified, re.MULTILINE)
        count_match = re.search(r"^Number of signers: ([0-9]+)\s*$", verified, re.MULTILINE)
        if not count_match or len(signer_matches) != int(count_match.group(1)) or not signer_matches:
            raise ValueError("Missing or incomplete signer evidence")
        if len({index for index, _ in signer_matches}) != len(signer_matches):
            raise ValueError("Duplicate signer evidence")
        badging = subprocess.run([str(build_tools / "aapt2"), "dump", "badging", str(snapshot)],
                                 text=True, capture_output=True, check=True, timeout=60).stdout
        metadata = re.search(r"^package: name='([A-Za-z][A-Za-z0-9_.]*)' versionCode='([0-9]+)'",
                             badging, re.MULTILINE)
        if not metadata or int(metadata.group(2)) <= 0:
            raise ValueError("Missing package name/version identity")
        return {
            "package": metadata.group(1),
            "versionCode": int(metadata.group(2)),
            "sha256": digest.hexdigest(),
            "signerSha256": sorted({value.lower() for _, value in signer_matches}),
            "signatureVerification": "VERIFIED",
            "trustGranted": False,
        }

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("apk", type=Path)
    p.add_argument("--build-tools", type=Path, required=True)
    args = p.parse_args()
    print(json.dumps(inspect_apk(args.apk, args.build_tools), sort_keys=True, indent=2))

if __name__ == "__main__":
    main()
