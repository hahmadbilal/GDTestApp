Proof for: Slice S6 Unity C#: all EditMode tests on Unity 6000.6.11f1 (backend selection, KMP bridge v1, build-time game list)
Date: 2026-12-16 18:13   Commit/build: ee6772d8b4b2a60ca8900073ba5c07a668cccc4b   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout ee6772d8b4b2 && bash -c ln -sfn $PWD/contracts /private/tmp/claude-501/s/375464240862/scratchpad/ut3/contracts && native/tools/unity/run_editmode_tests.sh /private/tmp/claude-501/s/375464240862/scratchpad/ut3 6000.6.11f1 | grep -E 'Failed|total='

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | HEAD |
| Working tree | clean |
| Duration | 17.2s |

## Output
```
Unity EditMode tests: total=145 passed=145 failed=0 skipped=0
```
