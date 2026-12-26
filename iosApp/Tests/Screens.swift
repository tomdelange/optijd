import XCTest

/// Walks through the app the way you would the first time, in Dutch, and keeps a picture of every step. The alarm is a real one.
final class Screens: XCTestCase {
    private let app = XCUIApplication()
    private let phone = XCUIApplication(bundleIdentifier: "com.apple.springboard")

    private func picture(_ name: String) {
        let shot = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        shot.name = name
        shot.lifetime = .keepAlways
        add(shot)
    }

    private func text(_ start: String) -> XCUIElement { app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", start)).firstMatch }

    @discardableResult
    private func tap(_ start: String, wait: Double = 10) -> Bool {
        let it = text(start)
        guard it.waitForExistence(timeout: wait) else {
            XCTFail("\(start) is not there")
            picture("weg-\(start)")
            return false
        }
        it.tap()
        return true
    }

    /// iOS asks something: yes. The buttons have the language of the simulator.
    private func allow() {
        let yes = phone.alerts.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Allow' OR label BEGINSWITH 'OK'")).firstMatch
        while yes.waitForExistence(timeout: 4) {
            picture("vraag-\(Int(Date().timeIntervalSince1970) % 1000)")
            yes.tap()
        }
    }

    func testFirstTime() {
        continueAfterFailure = true
        app.launchArguments = ["-AppleLanguages", "(nl)"]
        app.launch()

        // The notice about SideStore and the alarms, with the question of iOS
        XCTAssert(text("optijd op je iPhone").waitForExistence(timeout: 30))
        sleep(2)
        picture("1-melding")
        if tap("Toestaan") { allow() }
        sleep(1)
        picture("2-melding-toegestaan")
        tap("Begrepen")
        sleep(1)
        picture("3-planning")

        // The alarms of the plan
        app.swipeUp()
        sleep(1)
        picture("4-wekkers")
        let set = app.switches.firstMatch
        if set.waitForExistence(timeout: 5) { set.tap() }
        sleep(2)
        picture("5-wekkers-aan")

        // The settings: the same steps, and trying the alarm
        app.swipeDown()
        app.swipeDown()
        tap("Instellingen")
        sleep(1)
        picture("6-instellingen")
        tap("optijd op je iPhone")
        sleep(1)
        picture("7-stappen")
        tap("optijd op je iPhone")
        for _ in 0 ..< 6 where !text("Test over 10").isHittable { app.swipeUp(velocity: .slow) }
        picture("8-wekker-testen")
        if tap("Test over 10") {
            XCUIDevice.shared.press(.home)
            sleep(14)
            picture("9-wekker-gaat")
            let awake = phone.buttons.matching(NSPredicate(format: "label CONTAINS 'wakker'")).firstMatch
            XCTAssert(awake.waitForExistence(timeout: 5))
            print(phone.debugDescription)
            if awake.exists { awake.tap() }
            sleep(2)
            picture("10-wakker")
            app.activate()
            sleep(2)
            picture("11-terug")
        }
    }
}
