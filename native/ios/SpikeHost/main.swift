// Swift host for spike criterion 9: uses only the Swift facade, never the Kotlin names.
import Foundation

let url = URL(string: CommandLine.arguments[1])!
let promo = GDPromo.shared
promo.onStateChanged = { s in print("STATE visible=\(s.iconVisible) position=\(s.iconPosition) variant=\(s.variant) item=\(s.itemId ?? -1) app_store_id=\(s.appStoreId ?? -1)") }
promo.setLevel(3)
print("START \(promo.start(appKey: "spike-key", serverURL: url, playerId: "player-3")) version=\(GDPromo.version)")
print("BAD_URL_REFUSED \(!GDPromo().start(appKey: "k", serverURL: URL(string: "ftp://x")!))")
RunLoop.main.run(until: Date(timeIntervalSinceNow: 4))
print("FINAL level=\(promo.level) player=\(promo.playerId ?? "nil") visible=\(promo.state?.iconVisible ?? false)")
promo.stop()
