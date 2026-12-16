#!/usr/bin/env python3
"""Merge the release AARs of :sdk, :data, :domain and :model into one AAR for Unity's Plugins/Android.

AGP does not put project dependencies inside a library AAR, and Unity cannot resolve Gradle project
dependencies, so the classes of all four layers go into the :sdk AAR's classes.jar. kotlin-stdlib is
NOT bundled: Unity gets it through EDM4U (ADR-0007), so two SDKs never ship two copies.

Usage: pack_unity_aar.py <native-dir> <out.aar>
"""
import io, sys, zipfile
from pathlib import Path

LAYERS = ["sdk", "data", "domain", "model"]  # sdk first: its manifest, R.txt and proguard rules are kept


def classes_entries(aar: Path):
    with zipfile.ZipFile(aar) as z, zipfile.ZipFile(io.BytesIO(z.read("classes.jar"))) as jar:
        for info in jar.infolist():
            if not info.is_dir():
                yield info.filename, jar.read(info)


def main(native: Path, out: Path) -> None:
    aars = {m: native / m / "build/outputs/aar" / f"{m}-release.aar" for m in LAYERS}
    missing = [str(p) for p in aars.values() if not p.exists()]
    if missing:
        sys.exit("missing AARs, run assembleRelease first: " + ", ".join(missing))
    merged, owners = {}, {}
    for m in LAYERS:
        for name, data in classes_entries(aars[m]):
            if name.startswith("META-INF/") and name.endswith(".kotlin_module"):
                name = f"META-INF/gdpromo-{m}.kotlin_module"  # keep each module's metadata, avoid a clash
            if name in merged and merged[name] != data:
                sys.exit(f"conflict: {name} differs between {owners[name]} and {m}")
            merged[name], owners[name] = data, m
    jar_bytes = io.BytesIO()
    with zipfile.ZipFile(jar_bytes, "w", zipfile.ZIP_DEFLATED) as jar:
        for name in sorted(merged):
            jar.writestr(zipfile.ZipInfo(name, date_time=(2026, 1, 1, 0, 0, 0)), merged[name])
    out.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(aars["sdk"]) as src, zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as dst:
        for info in src.infolist():
            data = jar_bytes.getvalue() if info.filename == "classes.jar" else src.read(info)
            dst.writestr(zipfile.ZipInfo(info.filename, date_time=(2026, 1, 1, 0, 0, 0)), data)
    classes = sum(1 for n in merged if n.endswith(".class"))
    print(f"wrote {out} ({out.stat().st_size} bytes, {classes} classes from {', '.join(LAYERS)})")


if __name__ == "__main__":
    main(Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve())
