#!/usr/bin/env python3
"""Sums JUnit XML results per module and test task (run from native/ after the Gradle test tasks)."""
import collections, glob, re

totals = collections.defaultdict(lambda: [0, 0, 0])
for f in glob.glob("*/build/test-results/*/*.xml"):
    module, task = f.split("/")[0], f.split("/")[3]
    a = re.search(r'tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"', open(f).read())
    totals[(module, task)][0] += int(a[1])
    totals[(module, task)][1] += int(a[3]) + int(a[4])
    totals[(module, task)][2] += int(a[2])
for (module, task), (tests, failed, skipped) in sorted(totals.items()):
    print(f"{module:7} {task:24} tests {tests:3}  failed {failed}  skipped {skipped}")
print("TOTAL tests", sum(t[0] for t in totals.values()), "failed", sum(t[1] for t in totals.values()))
