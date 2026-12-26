# optijd op je iPhone

[English](iphone.en.md)

optijd staat niet in de App Store. Je installeert de app gratis met **SideStore**. Voor de beste ervaring heb je
SideStore ook daarna nodig: die houdt optijd werkend, en alleen dan zet optijd je wekkers automatisch.

> **De iPhone-versie is nieuw en nog een test.** Hij is getest in de iPhone-simulator, nog niet op een echte iPhone. Zet er de
> eerste tijd ook een wekker in de app Klok naast. Werkt er iets niet? [Meld het hier](https://github.com/tomdelange/optijd/issues).

| | Met deze handleiding | Zonder |
|---|---|---|
| Wekkers van je planning | optijd zet ze zelf | Je zet ze zelf in de app Klok |
| Je trein gaat eerder | De wekker schuift mee | Je past hem zelf aan |
| Na 7 dagen | optijd blijft werken | optijd opent niet meer |

**Waarom 7 dagen?** Apple laat een app die je zelf installeert maar 7 dagen werken. SideStore zet die teller telkens terug
op 7. Je gegevens blijven gewoon staan.

![Vernieuwt SideStore elke 5 dagen, dan opent optijd altijd. Zonder vernieuwen opent optijd vanaf dag 8 niet meer.](iphone-week.svg)

## Wat heb je nodig?

- Een iPhone met **iOS 26 of nieuwer**. Vanaf iOS 16 werkt optijd ook, maar dan zet je de wekkers zelf.
- **Eén keer** een computer (Windows, Mac of Linux) en een kabel.
- Een Apple Account. Een gratis account is genoeg.
- Wifi. SideStore kan je apps niet altijd vernieuwen via mobiel internet.

## Stap 1. SideStore installeren

SideStore heeft een VPN-app nodig om apps op je eigen iPhone te kunnen zetten. Je internetverkeer gaat daar niet doorheen.
Welke app je kiest, hangt hiervan af:

> **Let op.** De VPN-app die SideStore altijd gebruikte, LocalDevVPN, is in december 2026 door Apple uit de App Store
> gehaald. Heb je hem ooit gedownload? Dan vind je hem nog in de App Store bij je aankopen. Anders gebruik je de gratis
> app **WireGuard**. Dat werkt nog niet bij iedereen; lukt het niet, kijk dan bij [Lukt SideStore niet?](#lukt-sidestore-niet)

1. Installeer [iloader](https://iloader.app) op je computer. Op Windows heb je ook iTunes nodig.
2. Sluit je iPhone aan met de kabel en kies op je iPhone **Vertrouw**.
3. Log in iloader in met je Apple Account, kies je iPhone en klik op **Install SideStore (Stable)**.
4. Op je iPhone: **Instellingen → Algemeen → VPN- en apparaatbeheer**. Tik op je Apple Account en kies **Vertrouw**.
   Je iPhone kan hierna opnieuw starten.
5. Zet onderaan **Instellingen → Privacy en beveiliging** de **Ontwikkelaarsmodus** aan. Je iPhone start opnieuw.
6. Verbind de VPN:
   - **LocalDevVPN:** open de app en tik op **Connect**.
   - **WireGuard:** open in SideStore **Settings → User Customizations → Export WireGuard Config** en open dat bestand in
     WireGuard. Zet daarna in SideStore **EMProxy (WireGuard) Server** aan, tik op **Restart Now**, open SideStore weer en
     zet in WireGuard de verbinding aan.
7. Log in SideStore in met hetzelfde Apple Account. Open **My Apps** en tik bij SideStore op **7 DAYS**. Komt er een vraag
   over een certificaat, kies dan **Yes**.

Staat er weer **7 DAYS**, dan werkt het. Uitgebreider staat het in de
[handleiding van SideStore](https://docs.sidestore.io/docs/installation/prerequisites) (Engels).

## Stap 2. optijd installeren

1. Open in SideStore het tabblad **Sources**, tik op **+** en plak dit adres:

   ```
   https://github.com/tomdelange/optijd/releases/latest/download/optijd-iphone.json
   ```

2. Open de bron **optijd** en tik op **Free**.
3. Open optijd en tik bij *Wekkers toegestaan* op **Toestaan**.
4. Test het: **⚙ → Wekker → Test over 10 sec**. Vergrendel je iPhone; na 10 seconden gaat de wekker af.

![Links de melding met Toestaan, in het midden een planning met drie wekkers aan, rechts de wekker op een vergrendelde iPhone.](iphone-app.webp)

*Links: tik op Toestaan. Midden: zet de wekkers van je planning aan. Rechts: zo gaat de wekker af.*

Nieuwe versies zie je in SideStore bij **My Apps**, en in optijd bij **⚙ → Updates**.

## Stap 3. Elke week automatisch vernieuwen

Doe dit allebei. Het eerste gaat vanzelf, maar je iPhone bepaalt wanneer. Het tweede is een vast moment.

**A. SideStore op de achtergrond**

- Controleer of in SideStore bij **Settings** de schakelaar **Background Refresh** aan staat.
- Open SideStore af en toe. Dan geeft je iPhone de app vaker de kans om te vernieuwen.

**B. Een vast moment met de app Opdrachten** (iOS 17 of nieuwer)

1. Open **Opdrachten → Automatisering → +** en kies **Tijd van de dag**.
2. Kies een tijd waarop je thuis bent met wifi, bijvoorbeeld 20:00. Laat hem **wekelijks** herhalen en kies **twee dagen**,
   bijvoorbeeld maandag en donderdag. Mislukt het een keer, dan heb je nog een kans.
3. Kies **Direct uitvoeren**, zodat je iPhone niets vraagt.
4. Voeg deze drie taken toe:
   1. De VPN aan: zoek op **LocalDevVPN** en kies *Enable*, of zoek op **VPN** en kies je WireGuard-verbinding.
   2. **Wacht** 5 seconden.
   3. **Refresh All Apps** van SideStore.

Zo zie je of het werkt: in SideStore staat bij **My Apps** hoeveel dagen elke app nog heeft. Na een vernieuwing is dat weer 7.

## Doe je dit niet?

Dan kan optijd je wekkers niet automatisch zetten. Je ziet in optijd wel hoe laat ze moeten staan, zolang de app nog opent.
Zet die tijden zelf in de app **Klok**.

Opent optijd niet meer? Open SideStore, verbind de VPN en tik op **Refresh All**. Verwijder optijd niet, want dan ben je
je gegevens kwijt. Werkt SideStore zelf ook niet meer, installeer die dan opnieuw met iloader, over de oude heen.

Reken er niet op dat een wekker die al stond nog afgaat als de 7 dagen voorbij zijn.

## Lukt SideStore niet?

| | Wat heb je nodig? | Vernieuwen |
|---|---|---|
| **[AltStore Classic](https://altstore.io)** | Een Windows-pc of Mac met AltServer | Automatisch, als de computer aan staat op dezelfde wifi |
| **[iloader](https://iloader.app)** | Een computer en een kabel | Zelf, elke week: kies **Import IPA** en het bestand `optijd-….ipa` van [de nieuwste versie](https://github.com/tomdelange/optijd/releases/latest) |

Bij AltStore gebruik je hetzelfde adres als in stap 2.

## Goed om te weten

- **Gratis account:** je kunt hooguit 3 apps tegelijk zo installeren. SideStore telt mee.
- **Je Apple Account:** je logt in bij iloader en SideStore, niet bij optijd. Wil je je eigen account niet gebruiken, maak
  dan een tweede aan.
- **Na een iOS-update** kan SideStore een nieuw *pairing file* nodig hebben. Dat maak je
  [met iloader](https://docs.sidestore.io/docs/advanced/pairing-file).
- **Geluid:** de wekker gaat ook af als je iPhone op stil staat of een focus aan heeft. Het geluid is dat van iOS. Een
  herinnering per stap is een gewone melding, en die hoor je niet als je iPhone op stil staat.
- **Verberg of vergrendel optijd niet** met Face ID of een code. Een app die verborgen of vergrendeld is, mag van iOS geen
  wekkers zetten, en daar [zie je niets van](https://developer.apple.com/forums/thread/797158).
- **Vertraging:** is optijd dicht, dan bepaalt je iPhone hoe vaak optijd mag kijken of je trein op tijd rijdt. Open optijd
  voor je vertrekt om zeker te zijn.
