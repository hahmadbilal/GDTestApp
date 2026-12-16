# ADR-0009: The Unity iOS shell is Objective-C++; the Swift facade is for native hosts

**Status:** Accepted (2026-12-16) · **Decider:** Ahmad Bilal · **Design:** [03-design.md](../03-design.md) §3.4

## Context
NFR-10 needs iOS 12.0 for Unity 2022.3 games. Swift code on iOS 12.0–12.1 needs the Swift runtime embedded in the app, and loading on iOS 12 is still unproven (ADR-0002 risk #4).

## Decision
The Unity plug-in's iOS shell (container view controller, `SKStoreProductViewController`, `canOpenURL`, lifecycle, bridge) is written in Objective-C++ as source in `Plugins/iOS`, calling `GDPCore` through the framework's ObjC header. The Swift facade (`GDPromo.swift`, accepted in ADR-0002 #9) is kept for native iOS apps (iOS 15+), a later deliverable.

## Consequences
- No Swift runtime or build setting in Unity games.
- Two iOS shells to keep in step, both small; behavior tests run against the core, which they share.
