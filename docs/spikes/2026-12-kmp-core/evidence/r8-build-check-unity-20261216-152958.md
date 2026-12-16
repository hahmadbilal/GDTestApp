Proof for: spike criterion 6: Unity IL2CPP + R8 release builds with the core (plain and pre-shrunk) on Unity 2022.3.62f2 and 6000.3.6f1: no duplicate-class or Kotlin-metadata messages
Date: 2026-12-16 15:29   Commit/build: 83c771e646270ef500d97ee94b472c6574962457   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 83c771e64627 && bash native/tools/unity/r8_build_check.sh /private/tmp/claude-501/s/375464240862/scratchpad

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | HEAD |
| Working tree | clean |
| Duration | 0.1s |

## Output
```
/private/tmp/claude-501/s/375464240862/scratchpad/size/size-logs-2022.3.62f2/kmp-minify.log
  [GDPromo] size build kmp=True minify=True ok=True | R8 mapping written: 1 (84181 bytes) | duplicate-class lines: 0 | kotlin-metadata lines: 0 | com.android.application' version '7.4.2'
/private/tmp/claude-501/s/375464240862/scratchpad/size/size-logs-6000.3.6f1/kmp-minify.log
  [GDPromo] size build kmp=True minify=True ok=True | R8 mapping written: 1 (4954262 bytes) | duplicate-class lines: 0 | kotlin-metadata lines: 0 | com.android.application' version '8.10.0'
/private/tmp/claude-501/s/375464240862/scratchpad/size-shrunk/size-logs-2022.3.62f2/kmp-minify.log
  [GDPromo] size build kmp=True minify=True ok=True | R8 mapping written: 1 (36489 bytes) | duplicate-class lines: 0 | kotlin-metadata lines: 0 | com.android.application' version '7.4.2'
/private/tmp/claude-501/s/375464240862/scratchpad/size-shrunk/size-logs-6000.3.6f1/kmp-minify.log
  [GDPromo] size build kmp=True minify=True ok=True | R8 mapping written: 1 (2825701 bytes) | duplicate-class lines: 0 | kotlin-metadata lines: 0 | com.android.application' version '8.10.0'
```
