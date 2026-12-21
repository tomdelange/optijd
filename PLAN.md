# optijd — plan van aanpak

optijd maakt automatisch een opsta-/vertreklijstje: jij zegt **waar** je **hoe laat** moet zijn,
de app rekent terug via je eigen sjabloon (stappen + tussentijden) en de echte treinen (Transitous).

## Hoe het rekent (voorbeeld: je lijstje van school 09:00)

```
 Moet er zijn: School 09:00
   │  − laatste stuk (station → school) 30 min  (+ marge)
   ▼
 Trein moet aankomen vóór 08:30  ──►  Transitous: laatste trein die past = 07:20 → 08:28
   │  − 10 min   07:10  Fietsen
   │  −  5 min   07:05  Naar beneden
   │  − 10 min   06:55  Tanden/WC
   │  − 25 min   06:30  Aankleden
   │  − 20 min   06:10  Opstaan  ⏰
```

## Keuzes (gemaakt op 2026-12-21)

| Onderwerp | Keuze |
|---|---|
| Naam | **optijd** (icoon) · `app.optijd` (intern) |
| Techniek | Kotlin + Jetpack Compose, Material 3 |
| Kleuren | Material You (wallpaper), donker/licht volgt systeem |
| Bouwen | lokaal (JDK 21 + Android SDK in home-map) + GitHub Actions |
| Installeren | **openbare** repo → GitHub Releases → downloaden via telefoonbrowser (geen login nodig) |
| Licentie | GPL-3.0; commits met anoniem GitHub-adres |
| Treindata | **Transitous** (gratis, open, geen account; NS-portaal lukte niet). Voorwaarden: open-source, User-Agent met repo-URL, bronvermelding in de app, < 720 planverzoeken/dag |
| Projectmap | `SynologyDrive/project's/Plan app` |
| Vertrekpunt | **automatische suggestie** bij openen: opgeslagen plek waar je bent (binnen 300 m), anders **Hier (GPS)**; altijd zelf te wijzigen (blijft dan staan, link "Automatisch kiezen" terug) |
| Treinkeuze | automatisch laatste trein die past, knop ‹ › voor eerder/later; instelling **"Liever direct"**: trein zonder overstap als die hooguit N min (standaard 15) eerder gaat |
| Per keer aanpassen | ja, los van het sjabloon |
| Wekker | wekker zetten in de klok-app (één tik) |
| Later (fase 5) | live vertraging, terugkerende plannen, tijden uit agenda |
| Reistijden | bij **plek** (fietsen naar station) en **bestemming** (laatste stuk); sjabloon = alleen eigen stappen |
| Sjablonen | meerdere (Ochtend, Middag, …) + per keer stappen overslaan |
| Zonder trein | per bestemming "met trein" of "direct" (bijv. 15 min fietsen) |
| Weergave stap | begintijd + naam + duur (`06:30  Aankleden  25 min`) |
| Marge | per bestemming, aanpasbaar in het bestemming-scherm (standaard 0) |
| Navigatie | onderbalk: Plannen · Sjablonen · Plekken · Instellingen |
| Planscherm | boven: groot vak met lijstje van vorige keer + knop **⏰ Wekker**; daaronder vak met Waar (uitklap, toevoegen/verwijderen), tijd, dag, sjabloon, vanaf; rechts **⟳** maakt nieuw lijstje |
| Laatste stuk | eigen regel in het lijstje: `08:28  Naar School  30 min` |
| Minuten | − / + knoppen (5 min), tik op getal = typen |
| Volgorde stappen | slepen aan handvat ≡ |
| Tijd kiezen | snelkeuze (laatst gebruikte tijden) + klok; dag: Vandaag / Morgen / 📅 |
| Vervoer | alle OV (trein, bus, tram, metro, pont), **onbeperkt** overstappen |
| Station kiezen | eigen **zoekscherm** (zoekbalk boven, lijst direct eronder; 🚆 station / 🚌 halte; Enter = bovenste) — v0.5 verloor getypte namen |
| Locatie van een plek | knop **"Ik ben nu hier"** (GPS + adres erbij) én **adres zoeken** |
| Vanaf Hier | Transitous rekent fietsen/lopen en kiest zelf het station; per keer **Fiets / Lopen**; + instelbare extra tijd op het station (standaard 3 min: fiets stallen, naar perron) |
| GPS | gewone LocationManager (geen Google-bibliotheken); toestemming gevraagd bij eerste keer openen |
| Treinregel | standaard `1 overstap · +3 min` (of `op tijd` / `nog geen live-info`) + pijltje ⌄; uitgeklapt per rit: naam + spoor, vertraging, overstap (station + minuten), richting |
| Veilig rekenen | vertrek volgens dienstregeling (vertraging kan inlopen), aankomst = de laatste van dienstregeling/live |

## Code-opbouw

```
app/src/main/kotlin/app/optijd/
 ├─ model/    Sjabloon, Stap, Plek, Plan       — alleen data
 ├─ engine/   Planner: rekent terug            — puur Kotlin, getest met de 3 papieren lijstjes
 ├─ data/     opslag (JSON) + Transitous-client — geen extra libraries
 └─ ui/       schermen + thema
```

Uitgangspunten: weinig dependencies, release-build met R8 (APK ± 2 MB), elk blok los uitbreidbaar.

## Fases

- [x] **0. Fundament** — tools, privé repo, lege app, GitHub bouwt + publiceert ondertekende APK
- [x] **1. Rekenhart** — model + planner + opslag; de 3 lijstjes als tests
- [x] **2. Schermen** — planscherm, sjabloon-editor (slepen, −/+), plekken + bestemmingen, wekker-knop
- [x] **3. Treinen** — Transitous: stations zoeken, treinen ophalen, beste trein + wisselen, bronvermelding, Instellingen-tab
- [x] **4. Locatie** — automatische suggestie vanaf waar, "Hier (GPS)" met fiets/lopen, locatie van plekken, nieuw zoekscherm
- [ ] **5. Extra's** — live vertraging, terugkerende plannen, agenda

## Release maken

```sh
git tag v0.6.0 && git push origin v0.6.0   # GitHub bouwt en zet optijd-v0.6.0.apk bij Releases
```
