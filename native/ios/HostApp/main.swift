import UIKit

// Spike criterion 11 (iOS): a minimal native app without Unity. Load (start + state), show (icon tap ->
// core -> onShowPromo -> own full-screen view controller), close (dismiss -> promoClosed).
// Launch arguments: -auto taps the icon and closes the promo by itself; -crash traps in the state
// callback so the stack runs through the core (criterion 10).
let server = URL(string: "https://gdpromo-demo-ahmad.spiderbyte-s-5860.chatgpt.site")!
let games = #"[{"package":"com.example.game1","ios_scheme":"gdgame1"},{"package":"com.example.game2","ios_scheme":"gdgame2"},{"package":"com.example.game3","ios_scheme":"gdgame3"},{"package":"com.example.game4","ios_scheme":"gdgame4"}]"#
let args = ProcessInfo.processInfo.arguments
func log(_ s: String) { NSLog("GDPromoHost: %@", s) }

final class PromoViewController: UIViewController {
    let state: GDPromoState
    init(state: GDPromoState) { self.state = state; super.init(nibName: nil, bundle: nil); modalPresentationStyle = .fullScreen }
    required init?(coder: NSCoder) { fatalError() }
    override func viewDidLoad() {
        view.backgroundColor = UIColor(red: 0.08, green: 0.16, blue: 0.35, alpha: 1)
        let title = UILabel(); title.numberOfLines = 0; title.textAlignment = .center; title.textColor = .white
        title.font = .systemFont(ofSize: 28)
        title.text = "\(state.name ?? "")\n\(state.storeId ?? "")\n(native full-screen container)"
        let close = UIButton(type: .system); close.setTitle("Close", for: .normal); close.titleLabel?.font = .systemFont(ofSize: 24)
        close.addTarget(self, action: #selector(closeTapped), for: .touchUpInside)
        let stack = UIStackView(arrangedSubviews: [title, close]); stack.axis = .vertical; stack.spacing = 24
        stack.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(stack)
        NSLayoutConstraint.activate([stack.centerXAnchor.constraint(equalTo: view.centerXAnchor), stack.centerYAnchor.constraint(equalTo: view.centerYAnchor),
                                     stack.widthAnchor.constraint(equalTo: view.widthAnchor, multiplier: 0.9)])
    }
    @objc func closeTapped() {
        dismiss(animated: false) {
            GDPromo.shared.promoClosed()
            log("close: promoClosed, promoShowing \(GDPromo.shared.isPromoShowing)")
        }
    }
}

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
        promo.onShowPromo = { [weak self] s in
            log("show: renderer shows item \(s.itemId ?? 0) \(s.storeId ?? "")")
            let vc = PromoViewController(state: s)
            self?.present(vc, animated: false)
            if args.contains("-auto") { DispatchQueue.main.asyncAfter(deadline: .now() + 4) { vc.closeTapped() } }
        }
        promo.setLevel(10)
        let ok = promo.start(appKey: "host-key", serverURL: server, promotedGamesJSON: games)
        log("load: version \(GDPromo.version) start \(ok)")
    }
    func render(_ s: GDPromoState) {
        if args.contains("-crash") { fatalError("forced host crash from the core's state callback") }
        log("state visible=\(s.iconVisible) variant=\(s.variant) item=\(s.itemId ?? 0) store=\(s.storeId ?? "") error=\(s.lastError ?? "")")
        icon.isEnabled = s.iconVisible
        status.text = s.iconVisible ? "icon visible: \(s.name ?? "")" : "icon hidden"
        if args.contains("-auto"), s.iconVisible, !tapped { tapped = true; DispatchQueue.main.asyncAfter(deadline: .now() + 1) { self.tapIcon() } }
    }
    @objc func tapIcon() {
        let shown = GDPromo.shared.iconTapped()
        log("show: iconTapped -> \(shown), promoShowing \(GDPromo.shared.isPromoShowing)")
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
