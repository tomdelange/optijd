import Shared
import UIKit
import UserNotifications

/// The app itself is Kotlin (shared/); this starts it and passes on what iOS tells.
let optijd = Optijd(clock: Clock())

@main
final class AppDelegate: UIResponder, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions options: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        optijd.start()
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    func application(_ application: UIApplication, configurationForConnecting session: UISceneSession, options: UIScene.ConnectionOptions) -> UISceneConfiguration {
        let scene = UISceneConfiguration(name: nil, sessionRole: session.role)
        scene.delegateClass = SceneDelegate.self
        return scene
    }

    /// A reminder also comes when you are looking at the app.
    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification) async -> UNNotificationPresentationOptions { [.banner, .list, .sound] }
}

final class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    var window: UIWindow?

    func scene(_ scene: UIScene, willConnectTo session: UISceneSession, options: UIScene.ConnectionOptions) {
        guard let scene = scene as? UIWindowScene else { return }
        window = UIWindow(windowScene: scene)
        window?.rootViewController = Root()
        window?.makeKeyAndVisible()
    }

    func sceneWillEnterForeground(_ scene: UIScene) { optijd.opened() }
    func sceneDidEnterBackground(_ scene: UIScene) { optijd.closed() }
}

/// Around the screen of Kotlin, because only a controller of our own may say whether the clock on top is white or black.
final class Root: UIViewController {
    private var white = false
    override var preferredStatusBarStyle: UIStatusBarStyle { white ? .lightContent : .darkContent }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(named: "Launch")
        let screen = optijd.screen { [weak self] white in
            self?.white = white.boolValue
            self?.setNeedsStatusBarAppearanceUpdate()
        }
        addChild(screen)
        screen.view.frame = view.bounds
        screen.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(screen.view)
        screen.didMove(toParent: self)
    }
}
