import Foundation
import GDPromoCore

/// The icon state for the host to draw (bridge protocol v1 `state` message, design §3.5).
public struct GDPromoState: Decodable, Equatable {
    public let iconVisible: Bool
    public let iconPosition: String
    public let iconPath: String?
    public let itemId: Int64?
    public let experimentId: String
    public let variant: String

    enum CodingKeys: String, CodingKey {
        case iconVisible = "icon_visible", iconPosition = "icon_position", iconPath = "icon_path", itemId = "item_id"
        case experimentId = "experiment_id", variant
    }
}

/// Swift facade over the Kotlin core for native iOS apps (design §3.4; ADR-0009). Hand-written, no SKIE.
/// The SDK's own ObjC shell draws the full-screen promo and opens the store; the host draws only the icon.
/// Main thread only, like the core.
public final class GDPromo {
    public static let shared = GDPromo()

    private let shell = GDPromoShell()
    private let core: GDPCore
    private var listener: ListenerBridge?

    init() {
        core = shell.makeCore()
        let bridge = ListenerBridge { [weak self] json in self?.receive(json) }
        listener = bridge
        core.setListener(listener: bridge)
    }

    public static var version: String { GDPCore.companion.VERSION }

    public var verboseLogging: Bool {
        get { core.verboseLogging }
        set { core.verboseLogging = newValue }
    }

    public var level: Int { Int(core.level) }
    public var playerId: String? { core.playerId }
    public var state: GDPromoState? { Self.decode(core.stateJson) }

    public var onStateChanged: ((GDPromoState) -> Void)?
    public var onPromoOpened: (() -> Void)?
    public var onPromoClosed: (() -> Void)?

    /// Returns false for a blank app key or a server URL that is not http(s).
    @discardableResult
    public func start(appKey: String, serverURL: URL, promotedGamesJSON: String? = nil) -> Bool {
        let options = GDPOptions()
        options.host = "native"
        options.promotedGamesJson = promotedGamesJSON
        return core.start(appKey: appKey, serverUrl: serverURL.absoluteString, options: options)
    }

    public func setLevel(_ level: Int) { core.setLevel(level: Int32(clamping: level)) }

    /// The player tapped the icon. Returns true when the SDK's container is opening.
    @discardableResult
    public func iconTapped() -> Bool { core.iconTapped() }

    public func stop() { core.stop() }

    private func receive(_ json: String) {
        guard let type = (try? JSONSerialization.jsonObject(with: Data(json.utf8))) .flatMap({ ($0 as? [String: Any])?["type"] as? String }) else { return }
        switch type {
        case "state": if let s = Self.decode(json) { onStateChanged?(s) }
        case "opened": onPromoOpened?()
        case "closed": onPromoClosed?()
        default: break // unknown types are ignored (protocol v1)
        }
    }

    static func decode(_ json: String) -> GDPromoState? {
        try? JSONDecoder().decode(GDPromoState.self, from: Data(json.utf8))
    }
}

private final class ListenerBridge: NSObject, GDPListener {
    private let handler: (String) -> Void
    init(_ handler: @escaping (String) -> Void) { self.handler = handler }
    func onMessage(messageJson: String) { handler(messageJson) }
}
