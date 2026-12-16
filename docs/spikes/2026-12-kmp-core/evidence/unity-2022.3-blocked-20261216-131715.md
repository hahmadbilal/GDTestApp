Proof for: spike criteria 5 and 6 on Unity 2022.3.62f2: environment blocker (not a result of the core)
Date: 2026-12-16 13:17   Commit/build: 873ab32f5eadf0e6e734749dc1adc7aaa30cb474   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 873ab32f5ead && bash -c B=/Applications/Unity/Hub/Editor/2022.3.62f2/Unity.app/Contents/Resources/PackageManager/Server/UnityPackageManager; echo "host arch: $(uname -m)"; file "$B"; if /usr/bin/pgrep -q oahd || [ -e /Library/Apple/usr/share/rosetta/rosetta ]; then echo "rosetta: installed"; else echo "rosetta: not installed"; fi; "$B" --version; echo "package manager exit: $?"; echo "Unity 2022.3 log at the hang: Launching external process: .../UnityPackageManager, then -[NSConcreteTask terminationStatus]: task not launched; editor idle at 0% CPU until stopped"; exit 1

| Field | Value |
|---|---|
| Result | **FAIL** (exit 1) |
| Branch | chore/spike-kmp-core |
| Working tree | clean |
| Duration | 0.0s |

## Output
```
host arch: arm64
/Applications/Unity/Hub/Editor/2022.3.62f2/Unity.app/Contents/Resources/PackageManager/Server/UnityPackageManager: Mach-O 64-bit executable x86_64
rosetta: not installed
package manager exit: 126
Unity 2022.3 log at the hang: Launching external process: .../UnityPackageManager, then -[NSConcreteTask terminationStatus]: task not launched; editor idle at 0% CPU until stopped

bash: /Applications/Unity/Hub/Editor/2022.3.62f2/Unity.app/Contents/Resources/PackageManager/Server/UnityPackageManager: Bad CPU type in executable
```
