import UIKit

// Native iOS host without Unity, on the Swift facade. It draws only the icon; the SDK's own container
// shows the promo. Launch arguments: -auto taps the icon once it shows; -crash traps in the state callback
// so the stack runs through the core (criterion 10); -server <url> (default: the fake server on localhost).
let args = ProcessInfo.processInfo.arguments
let server = URL(string: args.firstIndex(of: "-server").flatMap { args.indices.contains($0 + 1) ? args[$0 + 1] : nil } ?? "http://localhost:9000")!
let games = #"[{"package":"com.example.game1","ios_scheme":"gdgame1"},{"package":"com.example.game2","ios_scheme":"gdgame2"},{"package":"com.example.game3","ios_scheme":"gdgame3"},{"package":"com.example.game4","ios_scheme":"gdgame4"}]"#
func log(_ s: String) { NSLog("GDPromoHost: %@", s) }

final class HostViewController: UIViewController {
    let status = UILabel(), icon = UIButton(type: .system)
    var tapped = false
    override func viewDidLoad() {
        view.backgroundColor = .white
        status.text = "loading…"; status.numberOfLines = 0
        icon.setTitle("Promo icon", for: .normal); icon.isEnabled = false
        icon.addTarget(self, action: #selector(tapIcon), for: .touchUpInside)
        let stack = UIStackView(arrangedSubviews: [status, icon]); stack.axis = .vertical; stack.spacing = 16
        stack.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(stack)
        NSLayoutConstraint.activate([stack.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor, constant: 24),
                                     stack.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 24),
                                     stack.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -24)])
        let promo = GDPromo.shared
        promo.onStateChanged = { [weak self] s in self?.render(s) }
        promo.onPromoOpened = { log("opened") }
        promo.onPromoClosed = { log("closed") }
        promo.setLevel(10)
        let ok = promo.start(appKey: "host-key", serverURL: server, promotedGamesJSON: games)
        log("load: version \(GDPromo.version) start \(ok)")
    }
    func render(_ s: GDPromoState) {
        if args.contains("-crash") { fatalError("forced host crash from the core's state callback") }
        log("state visible=\(s.iconVisible) variant=\(s.variant) item=\(s.itemId ?? 0) icon=\(s.iconPath ?? "")")
        icon.isEnabled = s.iconVisible
        status.text = s.iconVisible ? "icon visible: item \(s.itemId ?? 0)" : "icon hidden"
        if args.contains("-auto"), s.iconVisible, !tapped { tapped = true; DispatchQueue.main.asyncAfter(deadline: .now() + 1) { self.tapIcon() } }
    }
    @objc func tapIcon() {
        let shown = GDPromo.shared.iconTapped()
        log("show: iconTapped -> \(shown)")
    }
}

final class AppDelegate: UIResponder, UIApplicationDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?) -> Bool { true }
}

// iOS 27 requires the scene lifecycle; UIKit traps at launch without it.
final class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    var window: UIWindow?
    func scene(_ scene: UIScene, willConnectTo session: UISceneSession, options connectionOptions: UIScene.ConnectionOptions) {
        guard let windowScene = scene as? UIWindowScene else { return }
        let w = UIWindow(windowScene: windowScene)
        w.rootViewController = HostViewController()
        w.makeKeyAndVisible()
        window = w
    }
}

UIApplicationMain(CommandLine.argc, CommandLine.unsafeArgv, nil, NSStringFromClass(AppDelegate.self))
