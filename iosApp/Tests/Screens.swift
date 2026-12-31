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

    /// Well on the screen. (Not isHittable: that fails the test when half of it is still under the edge.)
    /// And a snapshot, because it can be gone for a moment: the examples of the looks appear one by one.
    private func shown(_ it: XCUIElement) -> Bool {
        guard let at = try? it.snapshot().frame else { return false }
        return app.frame.insetBy(dx: 0, dy: 60).contains(CGPoint(x: at.midX, y: at.midY))
    }

    /// Scrolls until you can tap it. First it looks when the page stands still: what is there while it rolls, can be gone a moment later.
    private func scroll(to it: XCUIElement) {
        for _ in 0 ..< 12 where !shown(it) {
            app.swipeUp(velocity: .slow)
            sleep(2)
        }
        sleep(1) // what unfolds next to it pushes it aside
    }
    private func scroll(to start: String) { scroll(to: text(start)) }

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

    /// The alarm rings: "Ik ben wakker", and then it is silent.
    private func wake(_ name: String) {
        let awake = phone.buttons.matching(NSPredicate(format: "label CONTAINS 'wakker'")).firstMatch
        let rings = awake.waitForExistence(timeout: 10)
        picture(name)
        guard rings else {
            XCTFail("No alarm to stop")
            phone.debugDescription.split(separator: "\n").filter { $0.contains("label:") }.forEach { print("    t = \($0)") }
            return
        }
        awake.tap()
        XCTAssert(awake.waitForNonExistence(timeout: 5))
    }

    private var tryAgain: XCUIElement { app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Test over 10' AND enabled == true")).firstMatch }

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
        scroll(to: "Maak planning")
        tap("Maak planning")
        XCTAssert(text("Opstaan").waitForExistence(timeout: 40))
        sleep(8)
        for _ in 0 ..< 3 { app.swipeDown() }
        picture("4-planning")
        let on = app.switches.firstMatch
        scroll(to: on)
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
            wake("9-wekker-gaat")
            app.activate()
            XCTAssert(tryAgain.waitForExistence(timeout: 10)) // the extra alarm a minute later is gone too
            picture("10-terug")

            // The same with a locked screen
            tap("Test over 10")
            XCUIDevice.shared.perform(NSSelectorFromString("pressLockButton"))
            sleep(12)
            wake("11-wekker-vergrendeld")
            app.activate()
            XCTAssert(tryAgain.waitForExistence(timeout: 10))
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
        scroll(to: "Galaxy")
        tap("Galaxy")
        scroll(to: "Live")
        tap("Live")
        sleep(2)
        picture("14-galaxy")
        for _ in 0 ..< 3 { app.swipeDown() }
        tap("Terug")
        sleep(2)
        picture("15-galaxy-planning")

        // A photo of your own, from the photos of iOS, and more transparent blocks
        tap("Instellingen")
        scroll(to: "Custom")
        tap("Custom")
        let photo = app.images["PXGGridLayout-Info"].firstMatch // the newest: the one phone.sh put there
        var there = photo.waitForExistence(timeout: 15)
        let close = app.buttons.matching(NSPredicate(format: "label IN {'Cancel', 'Annuleer', 'Close', 'Sluit'}")).firstMatch
        if !there, close.exists { // the simulator sometimes shows no photos the first time: once more
            picture("16-geen-fotos")
            close.tap()
            sleep(2)
            tap("Custom")
            there = photo.waitForExistence(timeout: 30)
        }
        picture("16-fotos")
        if there {
            photo.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap()
            XCTAssert(text("Versleep de foto").waitForExistence(timeout: 15))
            sleep(1)
            picture("17-foto-plaatsen")
            app.pinch(withScale: 2, velocity: 2)
            sleep(1)
            picture("17-foto-zoomen")
            tap("Klaar")
            sleep(3)
        } else {
            XCTFail("No photo to choose")
            app.debugDescription.split(separator: "\n").filter { $0.contains("Image") || $0.contains("Button") }.forEach { print("    t = \($0)") }
        }
        picture("18-custom")
        for _ in 0 ..< 6 { app.swipeDown() }
        sleep(1)
        let bar = text("Transparantie").frame.midY + 44
        func at(_ x: CGFloat) -> XCUICoordinate { app.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: app.frame.width * x, dy: bar)) }
        at(0.4).press(forDuration: 0.1, thenDragTo: at(0.8))
        sleep(1)
        picture("19-transparant")
        XCTAssert(text("Herstellen").exists)
        for _ in 0 ..< 3 { app.swipeDown() }
        tap("Terug")
        sleep(2)
        picture("20-custom-planning")

        tap("Instellingen")
        scroll(to: "Taal van je telefoon")
        tap("Taal van je telefoon")
        tap("English")
        sleep(2)
        picture("21-english")
    }
}
