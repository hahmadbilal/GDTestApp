# ADR-0007: Games need no dependency resolver (no EDM4U)

**Status:** Accepted (2026-12-16) · **Decider:** Ahmad Bilal · **Design:** [03-design.md](../03-design.md) §3.4b · answers SRS Q-8

## Context
A Kotlin library normally needs `kotlin-stdlib` resolved in the game's Gradle build, usually through EDM4U. The spike showed that adding the stdlib as a Gradle dependency costs up to +687 KB on Unity 2022.3 games without minify, and can clash with a game's own stdlib.

## Decision
The Unity package ships the pre-shrunk AAR: R8 runs at library build time over the core plus `kotlin-stdlib`, and the stdlib parts it keeps are renamed under `com.gamedistrict.promo.z`. The AAR declares no dependencies, so no resolver is needed. The plain AAR with a normal stdlib dependency is kept for a future native Android SDK on Maven.

## Consequences
- Measured +29–32 KB per APK on Unity 2022.3 and 6000.3 (spike evidence).
- The mapping file is kept per release for crash retrace.
- A game that already has EDM4U is unaffected.
