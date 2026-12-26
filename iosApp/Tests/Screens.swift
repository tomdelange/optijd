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
    private func tap(_ start: String) -> Bool {
        let it = text(start)
        guard it.waitForExistence(timeout: 10) else {
            XCTFail("\(start) is not there")
            picture("weg-\(start)")
            return false
        }
        it.tap()
        sleep(1)
        return true
    }

    /// Scrolls until you can tap it, and stands still: a tap while it still rolls only stops that.
    private func scroll(to start: String) {
        for _ in 0 ..< 12 where !text(start).isHittable { app.swipeUp(velocity: .slow) }
        sleep(2)
    }

    /// iOS asks something: yes. The buttons have the language of the simulator.
    private func allow() {
        let yes = phone.alerts.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Allow' OR label BEGINSWITH 'OK'")).firstMatch
        var n = 0
        while yes.waitForExistence(timeout: 4) {
            n += 1
            picture("2-vraag-\(n)")
            yes.tap()
        }
    }

    func testFirstTime() {
        continueAfterFailure = true
        app.launchArguments = ["-AppleLanguages", "(nl)"]
        app.launch()
        var alarms = false
        if #available(iOS 26, *) { alarms = true }

        // The notice about SideStore and the alarms, with the question of iOS
        XCTAssert(text("optijd op je iPhone").waitForExistence(timeout: 30))
        sleep(2)
        picture("1-melding")
        if alarms, tap("Toestaan") { allow() }
        picture("3-melding")
        tap("Begrepen")

        // A plan with its alarms
        tap("Maak planning")
        XCTAssert(text("Opstaan").waitForExistence(timeout: 40))
        sleep(8)
        picture("4-planning")
        let on = app.switches.firstMatch
        for _ in 0 ..< 5 where !on.isHittable { app.swipeUp(velocity: .slow) }
        sleep(2)
        picture("5-wekkers")
        on.tap()
        if !alarms { allow() }
        sleep(2)
        picture("6-wekkers-aan")

        // The settings: the same steps again, and trying the alarm
        for _ in 0 ..< 4 { app.swipeDown() }
        tap("Instellingen")
        tap("optijd op je iPhone")
        picture("7-stappen")
        tap("optijd op je iPhone")
        if alarms {
            scroll(to: "Test over 10")
            tap("Test over 10")
            picture("8-wekker-testen")
            XCUIDevice.shared.press(.home)
            sleep(12)
            picture("9-wekker-gaat")
            let awake = phone.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS 'wakker'")).firstMatch
            XCTAssert(awake.waitForExistence(timeout: 5))
            if awake.exists { awake.tap() }
            sleep(2)
            picture("10-wakker")
            app.activate()
            sleep(2)
            XCTAssert(text("Test over 10").exists) // the extra alarm a minute later is gone too
            picture("11-terug")
        } else {
            scroll(to: "Herinneringen")
            picture("8-wekker")
        }

        // Another look, and another language
        for _ in 0 ..< 6 { app.swipeDown() }
        sleep(1)
        tap("Uiterlijk")
        tap("Natuur")
        sleep(2)
        picture("12-natuur")
        for _ in 0 ..< 3 { app.swipeDown() }
        tap("Terug")
        sleep(2)
        picture("13-natuur-planning")
        tap("Instellingen")
        scroll(to: "Taal van je telefoon")
        tap("Taal van je telefoon")
        tap("English")
        sleep(2)
        picture("14-english")
    }
}
