# Part B2: my approach to iOS

I'm primarily an Android engineer, so I kept the shared logic in C# and added a small native iOS plug-in for two features.

## Checking our games

Instead of querying Android package names, iOS checks whether it can open a game's registered URL scheme, such as `gdgame2://`. A build script adds the schemes the host game can check.

Older games without a scheme won't be detected. Schemes aren't unique, and Apple limits how many can be queried, so the result is only a targeting hint. Adding a new scheme needs a host-game build.

## Opening the store

I used Apple's `SKStoreProductViewController` to show the product page inside the game, using a numeric `app_store_id`. It loads without blocking Unity and keeps the game paused until dismissed. If it fails, the plug-in opens an external App Store link.

## Testing and remaining work

I tested the Unity flow and fallback on the Simulator. The actual store screen and installed-game detection still need a real iPhone.

Before production, I'd ask an iOS engineer to review those flows, privacy disclosures, tracking consent and ad dismissal. Kids-category support needs a parental gate. That gate and Apple's install-attribution integration aren't implemented.

References: [URL-scheme checks](https://developer.apple.com/documentation/uikit/uiapplication/canopenurl(_:)), [privacy](https://developer.apple.com/app-store/user-privacy-and-data-use/), [App Review](https://developer.apple.com/app-store/review/guidelines/).
