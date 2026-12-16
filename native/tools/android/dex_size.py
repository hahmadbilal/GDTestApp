#!/usr/bin/env python3
"""Spike criterion 2: compare the R8-minified APKs of :sizeprobe with and without the core.

Prints the dex bytes each flavor carries and the difference, plus the APK size difference.
Run after :sizeprobe:assembleBaseRelease :sizeprobe:assembleWithsdkRelease (and the Unminified pair).
Usage: dex_size.py <native-dir> [release|unminified]
"""
import sys, zipfile
from pathlib import Path

root = Path(sys.argv[1] if len(sys.argv) > 1 else ".").resolve() / "sizeprobe/build/outputs/apk"
build_type = sys.argv[2] if len(sys.argv) > 2 else "release"  # or "unminified"
apks = {f: root / f / build_type / f"sizeprobe-{f}-{build_type}-unsigned.apk" for f in ("base", "withsdk")}
print(f"build type: {build_type}")
dex, size = {}, {}
for flavor, apk in apks.items():
    with zipfile.ZipFile(apk) as z:
        dex[flavor] = sum(i.file_size for i in z.infolist() if i.filename.endswith(".dex"))
        size[flavor] = apk.stat().st_size
        print(f"{flavor}: dex {dex[flavor]} bytes, apk {size[flavor]} bytes, dex files {[i.filename for i in z.infolist() if i.filename.endswith('.dex')]}")
print(f"ADDED_DEX_BYTES={dex['withsdk'] - dex['base']}")
print(f"ADDED_APK_BYTES={size['withsdk'] - size['base']}")
