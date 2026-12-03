# GDPromo integration guide

GDPromo shows a small round icon that promotes another of our games. Tapping it opens a full-screen promo with an Install button. The server decides what to show and when; your game only starts the plug-in, tells it the player's level, and pauses while the promo is open.

The plug-in never blocks your game. Every call returns at once, nothing waits on the network, and when anything goes wrong (no network, slow or broken server, missing pictures) the player simply sees no promo.

## 1. Add the package (5 minutes)

Unity 2020.3 or newer. In `Packages/manifest.json` add:

```json
"com.gamedistrict.promo": "https://github.com/hahmadbilal/GDTestApp.git?path=/unity/Packages/com.gamedistrict.promo#v0.1.0"
```

Or copy the `com.gamedistrict.promo` folder into your project's `Packages/` folder.

The package depends only on Unity's own uGUI and UnityWebRequest modules. It brings no third-party libraries, no Kotlin runtime, no AndroidX and no Google Play Services, so it does not clash with ad or analytics SDKs. Its Android part is a 4 KB `.aar` that adds one `<queries>` block to your manifest (see section 5).

## 2. Start it (3 lines)

Call `Init` once, as early as you like, for example in your first scene's `Start`:

```csharp
using GameDistrict.Promo;

GDPromo.Init("your-app-key", "https://promo.example.com");
```

Calling `Init` again is safe. The same values do nothing; a new key or URL switches to it.

## 3. Tell it the player's level

```csharp
GDPromo.SetLevel(currentLevel);   // whenever the level changes, also before Init
```

The icon only appears once the level reaches the server's `icon_after_level`.

## 4. Pause and resume your game

```csharp
GDPromo.OnPromoOpened += () => { Time.timeScale = 0f; AudioListener.pause = true; };
GDPromo.OnPromoClosed += () => { Time.timeScale = 1f; AudioListener.pause = false; };
```

`OnPromoClosed` is raised whenever the full-screen promo goes away: the player tapped Close or Install, or the server switched the plug-in off. The plug-in's own timers use real time, so pausing with `timeScale = 0` does not stop its countdown.

## 5. Things to know

| Topic | What happens |
| --- | --- |
| Threading | Call the API from the Unity main thread. |
| UI | The plug-in draws on its own overlay canvas (sorting order 30000), inside the screen's safe area. If your scene has no `EventSystem`, it creates one, and removes it again if you add your own. |
| Android manifest | The `.aar` declares `<queries>` for the promoted package names only. It does not use `QUERY_ALL_PACKAGES`. The Android Gradle plugin must understand `<queries>` (4.0.1+, which Unity 2020.3 already ships). |
| HTTP | Production servers must be HTTPS. Plain HTTP only works if your player settings allow it. |
| Storage | One `PlayerPrefs` key for a random player id (not the device or advertising id), two for the A/B variant, and `persistentDataPath/gdpromo/events.json` for unsent events. All keys start with `gdpromo.`. |
| Logs | Warnings only, prefixed `[GDPromo]`. Set `GDPromo.VerboseLogging = true` while integrating to see every request and event. |
| Android back button | Closes the promo once its Close button is showing. |
| iOS installed check | Each promoted game registers its URL scheme (`gdgame1`…`gdgame4` in this sample). A post-build step adds them to `LSApplicationQueriesSchemes` in your `Info.plist`; you edit nothing by hand. |
| iOS store | Install opens the App Store page as a sheet over your game. `OnPromoClosed` is raised only when the player dismisses the sheet, so your game stays paused while it is up. Items without an `app_store_id` are not shown on iOS. |
| iOS privacy | The package ships a `PrivacyInfo.xcprivacy` (product interaction and usage data, not linked, no tracking). Add the same answers to your App Privacy section in App Store Connect. |

## 6. Check your integration

1. Run the fake server from this repository: `python3 server/fake_server.py`.
2. `GDPromo.Init("test-key", "http://127.0.0.1:8080")`, turn on `VerboseLogging`, press Play.
3. Call `SetLevel(3)`. A round icon appears top right or top left (your A/B group).
4. Tap it: your game should pause. Wait for the countdown, tap Close: your game should resume.
5. On <http://localhost:8080/admin> you should see `seen` and `closed` events. Switch to `error500` or stop the server: the game keeps running and the icon disappears after the last good answer expires. With `error500` the events endpoint fails too, so the `error` event with reason `http_500` appears after you switch back to `normal`.
