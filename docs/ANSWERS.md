# Part C: written answers

## 1. Packaging for 40–60 games on Unity 2020–2023 without clashes

- **Delivery.** Ship one UPM package from a private Git repository or a scoped registry, with a tag per release. A game adds one line to `manifest.json` and pins the tag. Teams that cannot use UPM get the same files as a `.unitypackage` built by CI.
- **Unity versions.** The package targets the oldest version (2020.3) and uses `#if UNITY_20XX_OR_NEWER` only where APIs differ. CI builds the sample on 2020.3, 2021.3, 2022.3 and Unity 6 before every release.
- **Avoiding clashes with ad and analytics SDKs**, which is where integrations usually take days:
  - **No dependencies:**
    - The native code is plain Java, so there is no Kotlin stdlib.
    - No AndroidX, no Play Services and no OkHttp. These are the libraries that cause duplicate-class and version conflicts.
    - No External Dependency Manager resolution step.
    - Nothing to ask of other SDKs.
  - **Unique names everywhere:**
    - The `GameDistrict.Promo` assembly and namespace.
    - The `com.gamedistrict.promo` Java package.
    - The `gdpromo.` prefix on `PlayerPrefs` keys, and its own folder in `persistentDataPath`.
    - No `Plugins/Android/AndroidManifest.xml` and no custom Gradle templates, so the plug-in never overwrites a game's own files. The manifest change arrives through the `.aar` and is merged.
  - **It stays out of the way at runtime:**
    - No `UnitySendMessage` and no global input or `Time` changes.
    - It does not touch the game's `EventSystem` if one exists.
    - It uses its own canvas with a fixed sorting order.
- **Under a day.** A one-page guide, a 3-line integration, and a checklist the team runs against the shared test server. A small editor validator could warn about a missing `Init` or `OnPromoOpened` handler before they ship.

## 2. A bug after 30 games have shipped it: the first hour

1. **Stop the harm without a release (minutes).** Turn the plug-in off from the server: answer `enabled: false`, or for a crash `show: false`. Do it only for the affected SDK version, platform or games. This is why the promo request should also send `sdk_version`, and I would add that. Because every config value is remote, most bugs can be switched off or around without any game being rebuilt.
2. **Size it (15–30 min).**
   - Check crash dashboards (Crashlytics or Unity Cloud Diagnostics) and server metrics by SDK version, game and OS.
   - Answer: does it crash, freeze, or just misbehave? Which versions are affected?
   - Reproduce it with the fake server.
3. **Tell people.** Post a short status to the game teams: what is affected, that it is switched off, what they need to do (nothing yet), and when the next update comes.
4. **Ship the fix.**
   - Write a regression test first.
   - Patch on a release branch from the shipped tag (`0.1.1`), not from `main`, so the fix carries nothing else.
   - CI runs on every supported Unity version.
   - Every game bumps one line in `manifest.json`. Games with the most players go first, using staged rollouts in Play Console and App Store phased release.
   - Re-enable the feature per game, only once that game's fixed build is live.
5. **Afterwards.** A short blameless write-up, and whatever check would have caught it added to CI.

## 3. Proving the install came from our promo

The promo opens the store; the tracking company (Adjust) does the attribution. We give it a click it can match.

- **On Install tap:** the plug-in calls Adjust's server-to-server click endpoint, or opens an Adjust tracker link. It sends our `event_id` as the click id, plus campaign = source game, adgroup = experiment and variant, and creative = item id. Then it opens the store.
- **Android:** open the Play Store with a `referrer` parameter (`market://details?id=...&referrer=adjust_reftag%3D...`). When the new game first opens, its Adjust SDK reads the Play Install Referrer API and gets that exact referrer back. This is deterministic and needs no device ids.
- **iPhone:** there is no install referrer. Adjust matches the click to the first open using its own methods, IDFA only if the player allowed ATT in both apps, and SKAdNetwork or AdAttributionKit for aggregated, privacy-safe credit. Because all our games belong to the same developer account, the **IDFV is identical** in both apps. Sending the IDFV with the click gives an exact match for our own cross-promotion, with no ATT prompt.
- **Proof:** Adjust reports the install against our click. We join its install callback to our `tapped` event by `event_id` or IDFV. That gives installs per promo, per variant and per item.
