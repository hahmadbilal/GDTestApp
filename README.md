# GDPromo — cross-promotion plug-in for Unity

A Unity plug-in that asks a server what to promote, shows a small round icon over the game, and opens a full-screen promo with an Install button. It never blocks the game: every call returns immediately and every failure ends in "no promo".

| Folder | What it is |
| --- | --- |
| `android-plugin/` | Native Android library (Java, `.aar`): installed-game check and opening the Play Store |
| `unity/` | Unity sample project. The plug-in itself is the embedded package `unity/Packages/com.gamedistrict.promo` |
| `server/` | Fake server (Python 3, no dependencies) with switchable failure modes |
| `docs/` | Integration guide, decision note, iOS plan (Part B2), written answers (Part C) |
