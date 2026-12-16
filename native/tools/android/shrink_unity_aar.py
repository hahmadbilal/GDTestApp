#!/usr/bin/env python3
"""Spike (ADR-0002 §5, way out b): a pre-shrunk core AAR for Unity.

Runs R8 at library build time over the merged core classes plus kotlin-stdlib, keeping only what
Unity calls (UnityBridge's public statics). Everything else, the stdlib parts the core uses included,
is renamed into one package of ours (com.gamedistrict.promo.z), so it cannot clash with a game's own
kotlin-stdlib and the game no longer needs kotlin-stdlib at all. Only .class files are written:
kotlin/*.kotlin_builtins and META-INF files would collide with a game's stdlib during APK packaging.

Kotlin callers lose the core's Kotlin API this way (metadata and stdlib types are renamed); this AAR
is for Unity, which calls UnityBridge through JNI only.

Usage: shrink_unity_aar.py <in.aar> <kotlin-stdlib.jar> <android.jar> <out.aar> <mapping-out.txt>
"""
import io, os, subprocess, sys, tempfile, zipfile
from pathlib import Path

R8_JAR = Path.home() / "Library/Android/sdk/build-tools/36.0.0/lib/d8.jar"
PACKAGE = "com.gamedistrict.promo.z"
STAMP = (2026, 1, 1, 0, 0, 0)


def write_classes_only(src_bytes: bytes, dst: Path) -> int:
    count = 0
    with zipfile.ZipFile(io.BytesIO(src_bytes)) as src, zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as out:
        for info in src.infolist():
            name = info.filename
            if name.endswith(".class") and not name.startswith("META-INF/") and name != "module-info.class":
                out.writestr(zipfile.ZipInfo(name, date_time=STAMP), src.read(info))
                count += 1
    return count


def main(in_aar: Path, stdlib: Path, android_jar: Path, out_aar: Path, mapping: Path) -> None:
    with zipfile.ZipFile(in_aar) as aar:
        classes = aar.read("classes.jar")
        consumer_rules = aar.read("proguard.txt").decode() if "proguard.txt" in aar.namelist() else ""
    if "UnityBridge" not in consumer_rules:
        sys.exit("the AAR's consumer rules do not keep UnityBridge")
    with tempfile.TemporaryDirectory() as tmp:
        tmp = Path(tmp)
        core_jar, std_jar, out_jar, rules = tmp / "core.jar", tmp / "stdlib.jar", tmp / "out.jar", tmp / "rules.pro"
        core_jar.write_bytes(classes)
        write_classes_only(stdlib.read_bytes(), std_jar)
        rules.write_text(consumer_rules + f"""
# Library-time shrink: everything not kept is renamed into our own package.
-repackageclasses '{PACKAGE}'
-allowaccessmodification
# Line numbers stay, so a crash maps back through the mapping file.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-dontwarn org.jetbrains.annotations.**
-dontwarn kotlin.**
# invokedynamic targets (string concat, lambdas) are not in android.jar; the game's D8 desugars them.
-dontwarn java.lang.invoke.**
""")
        java = Path(os.environ.get("JAVA_HOME", "/opt/homebrew/opt/openjdk@17")) / "bin/java"
        cmd = [str(java), "-cp", str(R8_JAR), "com.android.tools.r8.R8", "--release", "--classfile",
               "--lib", str(android_jar), "--pg-conf", str(rules),
               "--pg-map-output", str(mapping), "--output", str(out_jar), str(core_jar), str(std_jar)]
        mapping.parent.mkdir(parents=True, exist_ok=True)
        run = subprocess.run(cmd, capture_output=True, text=True)
        if run.stdout.strip() or run.stderr.strip():
            print((run.stdout + run.stderr).strip())
        if run.returncode != 0:
            sys.exit(f"R8 failed ({run.returncode})")
        clean_jar = tmp / "clean.jar"
        kept = write_classes_only(out_jar.read_bytes(), clean_jar)
        clean_bytes = clean_jar.read_bytes()
    out_aar.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(in_aar) as src, zipfile.ZipFile(out_aar, "w", zipfile.ZIP_DEFLATED) as dst:
        for info in src.infolist():
            data = clean_bytes if info.filename == "classes.jar" else src.read(info)
            dst.writestr(zipfile.ZipInfo(info.filename, date_time=STAMP), data)
    with zipfile.ZipFile(io.BytesIO(clean_bytes)) as jar:
        names = [n for n in jar.namelist() if n.endswith(".class")]
    foreign = sorted({n.rsplit("/", 1)[0] for n in names if not n.startswith("com/gamedistrict/promo/")})
    print(f"wrote {out_aar} ({out_aar.stat().st_size} bytes, classes.jar {len(clean_bytes)} bytes, {kept} classes)")
    print("packages outside com/gamedistrict/promo: " + (", ".join(foreign) if foreign else "none"))
    print(f"mapping: {mapping}")


if __name__ == "__main__":
    main(*(Path(a).resolve() for a in sys.argv[1:6]))
