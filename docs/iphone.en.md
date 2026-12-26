# optijd on your iPhone

[Nederlands](iphone.md)

optijd is not in the App Store. You install it for free with **SideStore**. For the best experience you keep using
SideStore after that: it keeps optijd working, and only then can optijd set your alarms automatically.

> **The iPhone version is new and still a test.** It has been tested in the iPhone simulator, not yet on a real iPhone. For the
> first while, also set an alarm in the Clock app. Something not working? [Report it here](https://github.com/tomdelange/optijd/issues).

| | With this guide | Without |
|---|---|---|
| Alarms of your schedule | optijd sets them | You set them yourself in the Clock app |
| Your train leaves earlier | The alarm moves along | You change it yourself |
| After 7 days | optijd keeps working | optijd no longer opens |

**Why 7 days?** Apple only lets an app you install yourself run for 7 days. SideStore sets that counter back to 7 each time.
Your data stays in place.

![If SideStore refreshes every 5 days, optijd always opens. Without refreshing, optijd no longer opens from day 8.](iphone-week.en.svg)

## What do you need?

- An iPhone with **iOS 26 or later**. optijd also works from iOS 16, but then you set the alarms yourself.
- A computer (Windows, Mac or Linux) and a cable, **once**.
- An Apple Account. A free one is enough.
- Wi-Fi. SideStore can't always refresh your apps over mobile data.

## Step 1. Install SideStore

SideStore needs a VPN app to be able to put apps on your own iPhone. Your internet traffic does not go through it.
Which app you use depends on this:

> **Note.** Apple removed LocalDevVPN, the VPN app SideStore always used, from the App Store in December 2026. Did you ever
> download it? Then you can still find it in the App Store under your purchases. Otherwise use the free app **WireGuard**.
> That does not work for everyone yet; if it fails, see [SideStore doesn't work?](#sidestore-doesnt-work)

1. Install [iloader](https://iloader.app) on your computer. On Windows you also need iTunes.
2. Connect your iPhone with the cable and choose **Trust** on your iPhone.
3. In iloader, sign in with your Apple Account, choose your iPhone and click **Install SideStore (Stable)**.
4. On your iPhone: **Settings → General → VPN & Device Management**. Tap your Apple Account and choose **Trust**.
   Your iPhone may restart after this.
5. At the bottom of **Settings → Privacy & Security**, turn on **Developer Mode**. Your iPhone restarts.
6. Connect the VPN:
   - **LocalDevVPN:** open the app and tap **Connect**.
   - **WireGuard:** in SideStore, open **Settings → User Customizations → Export WireGuard Config** and open that file in
     WireGuard. Then turn on **EMProxy (WireGuard) Server** in SideStore, tap **Restart Now**, open SideStore again and turn
     on the connection in WireGuard.
7. Sign in to SideStore with the same Apple Account. Open **My Apps** and tap **7 DAYS** next to SideStore. If you are asked
   about a certificate, choose **Yes**.

If it says **7 DAYS** again, it works. There is more detail in
[SideStore's own guide](https://docs.sidestore.io/docs/installation/prerequisites).

## Step 2. Install optijd

1. In SideStore, open the **Sources** tab, tap **+** and paste this address:

   ```
   https://github.com/tomdelange/optijd/releases/latest/download/optijd-iphone.json
   ```

2. Open the source **optijd** and tap **Free**.
3. Open optijd and tap **Allow** next to *Alarms allowed*.
4. Test it: **⚙ → Alarm → Test in 10 sec**. Lock your iPhone; the alarm rings after 10 seconds.

![Left the notice with Allow, in the middle a schedule with three alarms on, right the alarm on a locked iPhone.](iphone-app.webp)

*Left: tap Allow ("Toestaan"). Middle: turn on the alarms of your schedule. Right: this is how the alarm rings. The pictures are
in Dutch; optijd also speaks English.*

New versions show up in SideStore under **My Apps**, and in optijd under **⚙ → Updates**.

## Step 3. Refresh automatically every week

Do both. The first one happens by itself, but your iPhone decides when. The second one is a fixed moment.

**A. SideStore in the background**

- Check in SideStore under **Settings** that **Background Refresh** is on.
- Open SideStore now and then. Your iPhone then gives it more chances to refresh.

**B. A fixed moment with the Shortcuts app** (iOS 17 or later)

1. Open **Shortcuts → Automation → +** and choose **Time of Day**.
2. Choose a time when you are at home on Wi-Fi, for example 20:00. Let it repeat **weekly** and choose **two days**, for
   example Monday and Thursday. If it fails once, you get another chance.
3. Choose **Run Immediately**, so your iPhone doesn't ask anything.
4. Add these three actions:
   1. The VPN on: search for **LocalDevVPN** and choose *Enable*, or search for **VPN** and choose your WireGuard connection.
   2. **Wait** 5 seconds.
   3. **Refresh All Apps** from SideStore.

This is how you see that it works: **My Apps** in SideStore shows how many days each app has left. After a refresh it is 7 again.

## If you don't do this

Then optijd can't set your alarms automatically. As long as the app still opens, optijd does show at what times they should
ring. Set those times yourself in the **Clock** app.

optijd no longer opens? Open SideStore, connect the VPN and tap **Refresh All**. Don't delete optijd, or you lose your data.
If SideStore itself no longer opens either, install it again with iloader, over the old one.

Don't count on an alarm that was already set still ringing once the 7 days are over.

## SideStore doesn't work?

| | What do you need? | Refreshing |
|---|---|---|
| **[AltStore Classic](https://altstore.io)** | A Windows PC or Mac with AltServer | Automatic, when the computer is on and on the same Wi-Fi |
| **[iloader](https://iloader.app)** | A computer and a cable | By hand, every week: choose **Import IPA** and the file `optijd-….ipa` of [the latest version](https://github.com/tomdelange/optijd/releases/latest) |

In AltStore you use the same address as in step 2.

## Good to know

- **Free account:** you can install at most 3 apps this way at the same time. SideStore is one of them.
- **Your Apple Account:** you sign in to iloader and SideStore, not to optijd. If you'd rather not use your own account,
  create a second one.
- **After an iOS update** SideStore may need a new *pairing file*. You make it
  [with iloader](https://docs.sidestore.io/docs/advanced/pairing-file).
- **Sound:** the alarm also rings when your iPhone is on silent or in a Focus. It uses the sound of iOS. A reminder for a step
  is an ordinary notification, and you don't hear it when your iPhone is on silent.
- **Don't hide or lock optijd** with Face ID or a passcode. iOS doesn't let an app that is hidden or locked set alarms, and
  [you don't get to see that](https://developer.apple.com/forums/thread/797158).
- **Delays:** when optijd is closed, your iPhone decides how often optijd may check whether your train is on time. Open optijd
  before you leave to be sure.
