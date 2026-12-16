Proof for: spike criteria confirmed before building (tech-spike step 1)
Date: 2026-12-16   Commit/build: spike.md as committed in 23b53c9   Produced by: Ahmad Bilal (owner), recorded in the working session
How to reproduce: read docs/spikes/2026-12-kmp-core/spike.md at 23b53c9

# Criteria sign-off: KMP core spike

- **Confirmed by:** Ahmad Bilal
- **Date:** 2026-12-16
- **Decision:** the 15 pass/fail criteria in `spike.md` are confirmed as written. Go = every Must passes; no-go = option C (Kotlin + Swift cores on the same fixtures).
- **Toolchain:** JDK 17 installed with Homebrew for Gradle (owner's choice).
- **Downloads allowed:** Gradle distribution, Kotlin and Android Gradle plugins, `kotlin-stdlib`, `kotlinx-coroutines-core`, `kotlinx-serialization-json` from Maven Central / Google Maven.
- **Not allowed for now:** the AppLovin MAX SDK. Criterion 7 (dependency conflicts with MAX) will be reported as **not measured**. Because it is a Must, a go decision would carry it as an open risk to close before the ad SDK feature, or the owner allows the download later.
