# optijd — plan van aanpak

optijd maakt automatisch een opsta-/vertreklijstje: jij zegt **waar** je **hoe laat** moet zijn,
de app rekent terug via je eigen sjabloon (stappen + tussentijden) en de beste reis van deur tot deur
(Transitous: fiets/lopen + trein, bus, tram, …).

## Hoe het rekent (voorbeeld: je lijstje van school 09:00)

```
 Moet er zijn: School 09:00  (− marge)
   ▼
 Transitous zoekt van deur tot deur:   Thuis ──fiets 5──► halte ──bus 203──► halte ──lopen 4──► School
 laatste reis die op tijd is            08:13            08:18     →     08:51          08:55 ✓
   │  −  8 min   08:10  Fietsen naar halte   (5 min fietsen + 3 min extra op het station)
   │  −  5 min   08:05  Naar beneden
   │  − 10 min   07:55  Tanden/WC
   │  − 25 min   07:30  Aankleden
   │  − 20 min   07:10  Opstaan  ⏰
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
| Treinkeuze | automatisch **zo lang mogelijk slapen, maar elke minuut fietsen/lopen telt als een minuut eerder weg** (naar de halte, aan het eind, of de hele reis); knop ‹ › voor eerder/later; instelling **"Liever direct"**: reis zonder overstap als die hooguit N min (standaard 15) eerder gaat |
| Dichterbij station (v0.7.1) | Transitous weegt alleen "later weg" en "minder overstappen" en laat "zelfde trein vanaf een dichter station, 1 min eerder weg" weg. Daarom: heeft de beste reis ≥ 6 min fietsen/lopen aan begin of eind, dan extra zoekvragen met hooguit ½ en ¾ daarvan — **apart** voor begin en eind (v0.7.2: samen beperken gaf vaak 0 reizen). Gelijke score → minder fietsen/lopen wint. Reizen die > 2 uur te vroeg zijn of > 2× de snelste + 30 min duren vallen af |
| Per keer aanpassen | ja, los van het sjabloon |
| Wekker | wekker zetten in de klok-app (één tik) |
| Later (fase 5) | live vertraging, terugkerende plannen, tijden uit agenda |
| Reistijden | **geen** vaste reistijden meer: plek en bestemming hebben alleen een **locatie**; Transitous rekent fietsen/lopen + OV van deur tot deur (v0.7) |
| Fiets of lopen | per plek (Thuis = Fiets), per keer te wisselen met de chips op het planscherm; laatste stuk naar de bestemming = lopen |
| Sjablonen | meerdere (Ochtend, Middag, …) + per keer stappen overslaan |
| Zonder OV | vanzelf: als alleen fietsen/lopen het laatst vertrekken is, wordt dat de reis |
| Weergave stap | begintijd + naam + duur (`06:30  Aankleden  25 min`) |
| Marge | per bestemming, aanpasbaar in het bestemming-scherm (standaard 0) |
| Navigatie | onderbalk: Plannen · Sjablonen · Plekken · Instellingen |
| Planscherm | boven: groot vak met lijstje van vorige keer + knop **⏰ Wekker**; daaronder vak met Waar (uitklap, toevoegen/verwijderen), tijd, dag, sjabloon, vanaf; rechts **⟳** maakt nieuw lijstje |
| Laatste stuk | eigen regel in het lijstje: `08:51  Lopen naar School  4 min` |
| Minuten | − / + knoppen (5 min), tik op getal = typen |
| Volgorde stappen | slepen aan handvat ≡ |
| Tijd kiezen | snelkeuze (laatst gebruikte tijden) + klok; dag: Vandaag / Morgen / 📅 |
| Vervoer | alle OV (trein, bus, tram, metro, pont), **onbeperkt** overstappen |
| Zoeken | eigen **zoekscherm**; **PDOK** (overheid: elk adres, postcode, straat) + **Transitous/OpenStreetMap** (scholen, winkels, haltes) tegelijk; met een cijfer erin eerst adressen; recente keuzes (max 8) meteen zichtbaar; verbinding blijft open, 150 ms wachten na typen |
| Locatie van een plek | knop **"Ik ben nu hier"** (GPS + adres via PDOK) én **zoeken** |
| Extra op het station | instelbaar (standaard 3 min: fiets stallen, naar perron/halte), geldt voor alle reizen met OV |
| Updates | knop in Instellingen: **Bijwerken** downloadt de APK van GitHub en Android installeert hem; 1× per dag stil checken → stip op Instellingen + melding. Eerste keer: "installeren van onbekende apps" toestaan |
| GPS | gewone LocationManager (geen Google-bibliotheken); toestemming gevraagd bij eerste keer openen |
| Treinregel | standaard `1 overstap · +3 min` (of `op tijd` / `nog geen live-info`) + pijltje ⌄; uitgeklapt per rit: naam + spoor, vertraging, overstap (station + minuten), richting |
| Veilig rekenen | vertrek volgens dienstregeling (vertraging kan inlopen), aankomst = de laatste van dienstregeling/live |

## Code-opbouw

```
app/src/main/kotlin/app/optijd/
 ├─ model/    Sjabloon, Stap, Plek, Plan       — alleen data
 ├─ engine/   Planner: rekent terug            — puur Kotlin, getest met de 3 papieren lijstjes
 ├─ data/     opslag (JSON), Transitous (reizen), PDOK (adressen), GitHub (updates) — geen extra libraries
 ├─ system/   wekker, GPS, updater
 └─ ui/       schermen + thema
```

Uitgangspunten: weinig dependencies, release-build met R8 (APK ± 2 MB), elk blok los uitbreidbaar.

## Fases

- [x] **0. Fundament** — tools, privé repo, lege app, GitHub bouwt + publiceert ondertekende APK
- [x] **1. Rekenhart** — model + planner + opslag; de 3 lijstjes als tests
- [x] **2. Schermen** — planscherm, sjabloon-editor (slepen, −/+), plekken + bestemmingen, wekker-knop
- [x] **3. Treinen** — Transitous: stations zoeken, treinen ophalen, beste trein + wisselen, bronvermelding, Instellingen-tab
- [x] **4. Locatie** — automatische suggestie vanaf waar, "Hier (GPS)" met fiets/lopen, locatie van plekken, nieuw zoekscherm
- [x] **4b. Deur tot deur** (v0.7) — alleen locaties, Transitous kiest zelf halte/station/bus; snel zoeken (PDOK + Transitous, recent); update-knop
- [ ] **5. Extra's** — live vertraging, terugkerende plannen, agenda

## Release maken

```sh
git tag v0.7.2 && git push origin v0.7.2   # GitHub bouwt en zet optijd-v0.7.2.apk bij Releases
```
