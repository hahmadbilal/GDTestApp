# Part B2: building the iPhone side

The C# side stays the same: requests, A/B, events, UI and failure handling are already platform-neutral. Only the two native calls change. On iOS they live in a small Objective-C/Swift file in `Plugins/iOS/`, called through `[DllImport("__Internal")]`.

## 1. Checking which of our games are installed

iOS has no package manager query. The only allowed way is URL schemes:

- Each promoted game registers a custom URL scheme in its `Info.plist` (for example `gdbubblepop://`). This is a change in **those** games, so it only works for games that ship it.
- The host game lists those schemes under `LSApplicationQueriesSchemes` in its own `Info.plist`. A Unity post-build step (`PostProcessBuild` + `PlistDocument`) adds them, so no game team edits the plist by hand.
- The plug-in calls `[[UIApplication sharedApplication] canOpenURL:]` for each scheme. It is fast and synchronous, but it must run on the main thread.

The plug-in sends the result in `installed` exactly as on Android, using the same store ids the server already knows.

**Limits**
- Since iOS 9, `canOpenURL` only answers for schemes declared in `LSApplicationQueriesSchemes`. Apple caps that list at 50 entries, so with 40–60 games the server must pick which ones each build declares.
- An older build of a promoted game without the scheme reads as "not installed".
- The answer is yes/no only. There is no version and no install date.
- Schemes are not owned. Another app could register the same one, so treat the result as a hint for targeting, not as proof.

## 2. Opening the store inside the game

Use `SKStoreProductViewController` from StoreKit. It shows the App Store page as a sheet over the game, so the player never leaves the game.

- Load it with `loadProductWithParameters:@{SKStoreProductParameterITunesItemIdentifier: @(appStoreId)}`. The promo answer needs an `app_store_id` per item: the numeric Apple id, not the bundle id.
- Present it from Unity's root view controller (`UnityGetGLViewController()`). The plug-in keeps `OnPromoOpened` active until the delegate's `productViewControllerDidFinish:` fires, so the game stays paused while the sheet is up.
- Loading is asynchronous. Present the sheet right away (it shows a spinner) and do not block. If loading fails, fall back to `openURL:` with the `https://apps.apple.com/app/id<id>` link.
- To credit the install to the promo (Part C3), pass the attribution parameters for SKAdNetwork or AdAttributionKit together with the product parameters.

## 3. What Apple's review might reject

| Risk | How to avoid it |
| --- | --- |
| **Guideline 5.1.1/5.1.2, privacy.** Using installed-app checks to profile users, or sending them off the device without saying so. | Only query our own games' schemes. Send only a random player id, never the IDFA. Declare "Product interaction" and "Other usage data" in the App Privacy section and in the `PrivacyInfo.xcprivacy` manifest the package ships. |
| **App Tracking Transparency.** Linking our player id across apps from different companies counts as tracking. | All the games are ours (same developer), so no ATT prompt is needed. Never combine our data with third-party data. |
| **Guideline 2.3.1, hidden or misleading behaviour.** Long lists in `LSApplicationQueriesSchemes` look like fingerprinting. | Keep the list to our own promoted games and explain it in the review notes. |
| **Guideline 4.0, design.** A full-screen promo the player cannot dismiss. | The Close button is always available after a short countdown, and the promo never shows during gameplay without a tap. |
| **Guideline 1.3, Kids category.** Kids apps may not link out or advertise without a parental gate. | Kids games pass an `isChildDirected` flag, which turns the plug-in off or adds a parental gate before the store sheet. |
| **Private API use.** | Use only `canOpenURL`, `SKStoreProductViewController` and `openURL`. |

Testing needs a real iPhone: the simulator has no App Store, so `SKStoreProductViewController` cannot load there.

## 4. What is built

The plan above is implemented in the package:

| Part | File |
| --- | --- |
| `canOpenURL` installed check and the App Store sheet with the `apps.apple.com` fallback | `Plugins/iOS/GDPromoNative.mm` (links `StoreKit`) |
| C# calls through `DllImport("__Internal")`, the list of promoted games with their schemes | `Runtime/Platform/NativeBridge.cs` |
| The promo stays open (game paused) until the sheet is dismissed | `GDPromoRunner.OnInstall` / `OnStoreSheetClosed` |
| `LSApplicationQueriesSchemes` added after every iOS build, with a warning over 50 entries | `Editor/IosPostBuild.cs` |
| `app_store_id` per item; items without it are skipped on iOS | `Runtime/Core/ResponseParser.cs` |
| Privacy manifest | `Plugins/iOS/PrivacyInfo.xcprivacy` |

Not built: the Kids-category parental gate and the SKAdNetwork / AdAttributionKit parameters on the store sheet.
