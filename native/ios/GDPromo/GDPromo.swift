import Foundation
import GDPromoCore

/// What the host should render now. Decoded from the core's bridge JSON (protocol v1).
public struct GDPromoState: Decodable, Equatable {
    public let iconVisible: Bool
    public let iconPosition: String
    public let experimentId: String
    public let variant: String
    public let closeDelayMs: Int
    public let lastError: String?
    public let itemId: Int64?
    public let storeId: String?
    public let appStoreId: Int64?
    public let iconUrl: String?
    public let creativeUrl: String?
    public let name: String?

    enum CodingKeys: String, CodingKey {
        case iconVisible = "icon_visible", iconPosition = "icon_position", experimentId = "experiment_id", variant
        case closeDelayMs = "close_delay_ms", lastError = "last_error", itemId = "item_id", storeId = "store_id"
        case appStoreId = "app_store_id", iconUrl = "icon_url", creativeUrl = "creative_url", name
    }
}

/// Swift facade over the Kotlin core. Hand-written (no SKIE) so the Swift API stays small and stable.
/// Main thread only, like the core.
public final class GDPromo {
    public static let shared = GDPromo()

    private let core: GDPCore
    private var listener: ListenerBridge?
    private var renderer: RendererBridge?

    init(core: GDPCore = GDPIos.shared.create()) { self.core = core }

    public static var version: String { GDPCore.companion.VERSION }

    public var verboseLogging: Bool {
        get { core.verboseLogging }
        set { core.verboseLogging = newValue }
    }

    public var level: Int { Int(core.level) }
    public var playerId: String? { core.playerId }
    public var state: GDPromoState? { Self.decode(core.stateJson) }

    /// Called on the main thread whenever the state changes.
    public var onStateChanged: ((GDPromoState) -> Void)? {
        didSet {
            guard let handler = onStateChanged else { listener = nil; core.setListener(listener: nil); return }
            let bridge = ListenerBridge { json in if let s = GDPromo.decode(json) { handler(s) } }
            listener = bridge
            core.setListener(listener: bridge)
        }
    }

    /// Returns false for a blank app key or a server URL that is not http(s).
    @discardableResult
    public func start(appKey: String, serverURL: URL, playerId: String? = nil, promotedGamesJSON: String? = nil) -> Bool {
        core.start(appKey: appKey, serverUrl: serverURL.absoluteString, playerId: playerId, host: "native", promotedGamesJson: promotedGamesJSON)
    }

    /// Called on the main thread when the core decides to show the full-screen promo. Present it in your
    /// own container and call `promoClosed()` when the player closes it.
    public var onShowPromo: ((GDPromoState) -> Void)? {
        didSet {
            guard let handler = onShowPromo else { renderer = nil; core.setRenderer(renderer: nil); return }
            let bridge = RendererBridge { json in if let s = GDPromo.decode(json) { handler(s) } }
            renderer = bridge
            core.setRenderer(renderer: bridge)
        }
    }

    /// The player tapped the promo icon. Returns true when `onShowPromo` was called.
    @discardableResult
    public func iconTapped() -> Bool { core.iconTapped() }

    /// The promo shown through `onShowPromo` was closed.
    public func promoClosed() { core.promoClosed() }

    public var isPromoShowing: Bool { core.promoShowing }

    public func setLevel(_ level: Int) { core.setLevel(level: Int32(clamping: level)) }

    public func stop() { core.stop() }

    static func decode(_ json: String) -> GDPromoState? {
        try? JSONDecoder().decode(GDPromoState.self, from: Data(json.utf8))
    }
}

private final class ListenerBridge: NSObject, GDPListener {
    private let handler: (String) -> Void
    init(_ handler: @escaping (String) -> Void) { self.handler = handler }
    func onStateChanged(stateJson: String) { handler(stateJson) }
}

private final class RendererBridge: NSObject, GDPRenderer {
    private let handler: (String) -> Void
    init(_ handler: @escaping (String) -> Void) { self.handler = handler }
    func showPromo(stateJson: String) { handler(stateJson) }
}
