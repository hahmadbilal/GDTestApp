# Part C: written answers

## 1. Rolling out to 40–60 games

I'd ship a UPM package with a pinned release tag, a sample and a short setup guide. Teams would add the package, call `Init` and `SetLevel`, and hook up pause/resume. I'd work through the first integration with one team so the next teams could finish within a day.

The Android library uses plain Java without Kotlin, AndroidX or Play Services. Separate namespaces, assemblies and storage, plus merged manifest entries, reduce conflicts with ad and analytics SDKs. Before rolling out widely, I'd test Unity 2020–2023 with those SDKs. So far, the sample has been built on Unity 6000.6.11f1.

## 2. A bug after 30 games have shipped

First, I'd disable promos for affected games using `enabled: false`. That helps only if the client can receive the setting; a startup crash may still need an app update.

During the first hour, I'd check crash reports, identify affected versions, reproduce the bug and give game teams a clear status update. I'd then patch the shipped release, add a regression test and publish a new package version. Teams would rebuild and roll out gradually while we watch crash rates. Promos would stay disabled until fixed builds are live. I'd also add `sdk_version` to requests to make future incidents easier to target.

## 3. Measuring installs from promos

I'd use Adjust to connect a promo click to the promoted game's first launch. Each click would carry the source game, experiment, variant, creative and our `event_id` through a supported callback parameter.

On Android, I'd use Adjust's tracked link and Play Install Referrer. On iOS, I'd use its cross-promotion setup: IDFV can help with same-vendor apps, but isn't a guaranteed match; IDFA needs ATT consent. Some results would only be available in aggregate.

I'd compare install callbacks with our `tapped` events where matching data is available, and report unmatched results separately. The current SDK records events and opens the store; Adjust integration is still proposed work.

References: [Adjust attribution](https://help.adjust.com/en/article/attribution-methods), [callback parameters](https://help.adjust.com/en/article/link-parameters), [Apple IDFV](https://developer.apple.com/documentation/uikit/uidevice/identifierforvendor).
