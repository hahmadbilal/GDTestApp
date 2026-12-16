Proof for: spike criterion 1 on the Unity 6000.3.6f1 sample: arm64 device build, option A vs B1, unsigned (no App Thinning report: no signing identity on this Mac)
Date: 2026-12-16 14:29   Commit/build: c318d69d80045f7634434bdda185a2a1785d808d   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout c318d69d8004 && bash native/tools/unity/ios_size.sh /private/tmp/claude-501/s/375464240862/scratchpad/size 6000.3.6f1

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | chore/spike-kmp-core |
| Working tree | clean |
| Duration | 376.0s |

## Output
```
UNITY optionA: exit 0 [GDPromo] size build ios kmp=False ok=True
XCODE optionA: exit 0 ** BUILD SUCCEEDED **
UNITY kmp: exit 0 [GDPromo] size build ios kmp=True ok=True
XCODE kmp: exit 0 ** BUILD SUCCEEDED **
app bundle bytes: optionA 100508063, kmp 102072667, ADDED_APP_BYTES=1564604
UnityFramework bytes: optionA 89359184, kmp 90921152, ADDED_FRAMEWORK_BYTES=1561968
UnityFramework stripped (strip -x): optionA 53464816, kmp 54544120, ADDED_STRIPPED_BYTES=1079304
architectures: arm64
deployment target: minos 15.0
```
