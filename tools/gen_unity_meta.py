#!/usr/bin/env python3
"""Creates missing Unity .meta files with GUIDs derived from the asset path.

Unity cannot write .meta files inside a package installed from a git URL (it is
read-only), so they must be committed. Deriving the GUID from the path keeps it
stable no matter who runs this script.

Usage: python3 tools/gen_unity_meta.py unity/Packages/com.gamedistrict.promo unity/Assets
"""
import hashlib
import os
import sys

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SKIP = {".DS_Store"}

FOLDER = """fileFormatVersion: 2
guid: {guid}
folderAsset: yes
DefaultImporter:
  externalObjects: {{}}
  userData: 
  assetBundleName: 
  assetBundleVariant: 
"""

MONO = """fileFormatVersion: 2
guid: {guid}
MonoImporter:
  externalObjects: {{}}
  serializedVersion: 2
  defaultReferences: []
  executionOrder: 0
  icon: {{instanceID: 0}}
  userData: 
  assetBundleName: 
  assetBundleVariant: 
"""

ASMDEF = """fileFormatVersion: 2
guid: {guid}
AssemblyDefinitionImporter:
  externalObjects: {{}}
  userData: 
  assetBundleName: 
  assetBundleVariant: 
"""

TEXT = """fileFormatVersion: 2
guid: {guid}
TextScriptImporter:
  externalObjects: {{}}
  userData: 
  assetBundleName: 
  assetBundleVariant: 
"""

PACKAGE_JSON = """fileFormatVersion: 2
guid: {guid}
PackageManifestImporter:
  externalObjects: {{}}
  userData: 
  assetBundleName: 
  assetBundleVariant: 
"""

AAR = """fileFormatVersion: 2
guid: {guid}
PluginImporter:
  externalObjects: {{}}
  serializedVersion: 2
  iconMap: {{}}
  executionOrder: {{}}
  defineConstraints: []
  isPreloaded: 0
  isOverridable: 0
  isExplicitlyReferenced: 0
  validateReferences: 1
  platformData:
  - first:
      Android: Android
    second:
      enabled: 1
      settings: {{}}
  - first:
      Any: 
    second:
      enabled: 0
      settings: {{}}
  - first:
      Editor: Editor
    second:
      enabled: 0
      settings:
        DefaultValueInitialized: true
  userData: 
  assetBundleName: 
  assetBundleVariant: 
"""

IOS_SOURCE = """fileFormatVersion: 2
guid: {guid}
PluginImporter:
  externalObjects: {{}}
  serializedVersion: 2
  iconMap: {{}}
  executionOrder: {{}}
  defineConstraints: []
  isPreloaded: 0
  isOverridable: 0
  isExplicitlyReferenced: 0
  validateReferences: 1
  platformData:
  - first:
      Any: 
    second:
      enabled: 0
      settings: {{}}
  - first:
      Editor: Editor
    second:
      enabled: 0
      settings:
        DefaultValueInitialized: true
  - first:
      iPhone: iOS
    second:
      enabled: 1
      settings:
        AddToEmbeddedBinaries: false
        CPU: AnyCPU
        CompileFlags: -fobjc-arc
        FrameworkDependencies: StoreKit;
  userData: 
  assetBundleName: 
  assetBundleVariant: 
"""

DEFAULT = """fileFormatVersion: 2
guid: {guid}
DefaultImporter:
  externalObjects: {{}}
  userData: 
  assetBundleName: 
  assetBundleVariant: 
"""


def template_for(path):
    if os.path.isdir(path):
        return FOLDER
    name = os.path.basename(path)
    ext = os.path.splitext(name)[1].lower()
    if name == "package.json":
        return PACKAGE_JSON
    if ext == ".cs":
        return MONO
    if ext == ".asmdef":
        return ASMDEF
    if ext in (".md", ".txt", ".json"):
        return TEXT
    if ext == ".aar":
        return AAR
    if ext in (".m", ".mm"):
        return IOS_SOURCE
    return DEFAULT


def guid_for(path):
    rel = os.path.relpath(path, REPO).replace(os.sep, "/")
    return hashlib.md5(rel.encode("utf-8")).hexdigest()


def ensure_meta(path, created):
    meta = path + ".meta"
    if os.path.exists(meta):
        return
    with open(meta, "w", newline="\n") as f:
        f.write(template_for(path).format(guid=guid_for(path)))
    created.append(os.path.relpath(meta, REPO))


def walk(root, created):
    for current, dirs, files in os.walk(root):
        dirs[:] = sorted(d for d in dirs if not d.startswith("."))
        if current != root:
            ensure_meta(current, created)
        for name in sorted(files):
            if name in SKIP or name.endswith(".meta") or name.startswith("."):
                continue
            ensure_meta(os.path.join(current, name), created)


def main(roots):
    created = []
    for root in roots:
        walk(os.path.join(REPO, root), created)
    for path in created:
        print("created", path)


if __name__ == "__main__":
    main(sys.argv[1:])
