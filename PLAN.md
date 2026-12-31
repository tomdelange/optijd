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
| Dichterbij station (v0.7.1) | Transitous weegt alleen "later weg" en "minder overstappen" en laat "zelfde trein vanaf een dichter station, 1 min eerder weg" weg. Daarom: heeft de beste reis ≥ 6 min fietsen/lopen aan begin of eind, dan extra zoekvragen met hooguit ½ en ¾ daarvan — **apart** voor begin en eind (v0.7.2: samen beperken gaf vaak 0 reizen). Gelijke score → minder fietsen/lopen wint. Reizen die > 2 uur te vroeg zijn of > 2× de snelste + 30 min duren vallen af. v0.8.1: ook voor de **andere keuzes van ‹ ›** (max 3 zoekvragen, ½ van hun fietsen/lopen, elk tot hun eigen aankomst) |
| Fietsen weegt mee (v0.8.2) | **schuif** in Instellingen, 0× – 3× in stappen van ½ (standaard 1×), voor fietsen **én** lopen: bij 2× telt 1 min fietsen als 2 min eerder weg. Voorbeeldzin beweegt mee ("2 min fietsen wint van 17 min als je er hooguit 30 min eerder voor weg moet"). Test rond Alkmaar Noord → UvA: bij 1× wint Alkmaar op 3 van 4 tijden, bij 1½× overal Noord |
| Instellingen (v0.8.2) | werken **meteen**, ook voor het huidige lijstje (de reizen zijn bewaard, geen nieuwe zoekvraag); je eigen ‹ ›-keuze gaat dan terug naar het voorstel |
| Experimenteel (v0.8.2) | schakelaar **"Meer keuzes bij weinig treinen"** (standaard uit): minder dan 4 zinnige keuzes → de beste weggefilterde treinen (1 variant per trein) vullen aan tot 4 |
| ‹ › (v0.8.1) | alleen **zinnige keuzes**: ‹ = eerder aan (en eerder op), › = langer slapen (en later aan). Per trein waar je instapt telt alleen de beste variant; een reis die later aankomt én slechter scoort valt weg (bv. 17 min naar Alkmaar als 2 min naar Alkmaar Noord eerder aankomt). Grijs aan het eind |
| Per keer aanpassen | ja, los van het sjabloon |
| Wekker (v0.10) | **eigen wekker** in optijd. Android laat een app de wekkers van de klok-app niet bekijken of uitzetten, en daar kan geen datum bij; met een eigen wekker kan alles: aan/uit met één schakelaar, verder dan 24 uur vooruit, en meeschuiven. Klinkt met het wekkergeluid van de telefoon, ook op Niet storen; stopt vanzelf na 10 min. **Test over 10 sec** staat in Instellingen |
| Belletjes (v0.10) | in ✏ heeft elke stap een 🔔: brandt hij (themakleur), dan gaat er een wekker af als die stap begint. **Wekker toevoegen** hangt een losse wekker onder een stap ("10 min na Opstaan"); die kost geen tijd in je lijstje. Sla je de stap over die je wakker maakt, dan maakt de eerstvolgende stap je wakker |
| Wekker schuift mee (v0.10) | verander je zelf iets, dan gaan de wekkers mee, eerder én later. Verandert de trein vanzelf, dan **alleen eerder, nooit later**; had je al op moeten zijn, dan gaat hij binnen een minuut. Kan het later, dan staat er een regel met **Aanpassen** |
| Sjabloon en wekkers (v0.14) | een wijziging in ✏ geldt voor **alle** wekkers die met dat sjabloon aan staan, ook als er intussen een andere planning op het scherm staat |
| Wekkerscherm (v0.10) | **Stop** = alleen deze. **Ik ben wakker** = ook de losse wekkers van die stap gaan niet meer; belletjes van andere stappen wel |
| Wekker zeker weten | Android krijgt **alle** wekkers meteen (`setAlarmClock`, elk een eigen nummer), zodat een losse wekker niet afhangt van de vorige (tot v0.13 alleen de eerstvolgende). Ze staan ook in `wekkers.json`, in opslag die ook vóór het ontgrendelen leesbaar is. Na een herstart, update of klokwijziging worden ze opnieuw gezet; stond de telefoon uit, dan gaat hij tot 15 min later alsnog |
| Herinneringen (v0.10) | bij elke tussenstap en bij vertrekken een herinnering; niet bij opstaan, aankomen, of waar al een wekker gaat. Alleen als de wekkers van dat lijstje aan staan. Standaard aan, met een korte toon; onder de schakelaar los te kiezen: geluid, trillen, scherm inschakelen, stap voorlezen. Op stil of Niet storen geen geluid en stem, wel trilling en licht |
| Herinnering op tijd | een exacte tijd, maar geen `setAlarmClock`: anders toont het vergrendelscherm elke stap als wekker. Android 17 dempt achtergrondgeluid, behalve dat van een wekker; daarom klinkt het als wekker, teruggebracht tot het meldingsvolume. De stem is er een die op de telefoon zelf werkt; ontbreekt die, dan staat er **Installeren** |
| Geluid kiezen (v0.10.1) | wekker en herinnering hebben elk een keuzelijst met de geluiden van de telefoon (wekkergeluiden, meldingstonen); bij de herinnering een kleine, direct onder **Geluid**. Aantikken = meteen horen, de lijst blijft open om te vergelijken. optijd bewaart een kopie in de opslag die ook vóór het ontgrendelen leesbaar is, zodat de wekker na een herstart goed klinkt. Bij herinneringen alleen tonen tot 1,5 s: de meldingstonen van Android bevatten ook hele deuntjes. Een herinnering speelt hooguit 8 s |
| Bronvermelding (v0.10.1) | één klein regeltje onderaan het hoofdscherm, niet meer in de planning. Helemaal weg kan niet: Transitous vraagt een link "in a visible place" en OpenStreetMap een vermelding zonder dat je ervoor moet tikken. De rest staat in **Over optijd**, ingeklapt |
| Volgorde Instellingen (v0.11) | **Updates** bovenaan; **Herinneringen** en **Over optijd** zijn ingeklapte balken (`FoldSection`), zonder tik-effect |
| Waar je bent (v0.10.1) | `youAreAt` in `lang/`: "Je bent thuis", "op school", "bij oma Riet". Onbekende naam: **"Huidige plek: Sanne"**, dat klopt altijd. Bestemming Thuis: "Lopen naar **huis**" |
| Talen (v0.11) | Nederlands, Engels, Duits, Frans, Spaans en Pools. optijd volgt de taal van de telefoon (andere taal = Engels); in **Instellingen → Taal** kies je zelf. Geen taalscherm bij de start. Alle teksten staan per taal in één bestand in `lang/`; ontbreekt er een, dan bouwt de app niet. Zelf ingevulde namen (stappen, plekken) worden niet vertaald. De keuze staat in de opslag die ook vóór het ontgrendelen leesbaar is, voor het wekkerscherm. De voorleesstem volgt de taal |
| Woorden (v0.10.1) | in de app staat **planning** (niet lijstje) en **herinnering** (niet seintje of melding). Kort en zakelijk, zonder verkleinwoorden; wel "je" |
| Te laat (v0.8.3) | kies je met › een reis die te laat aankomt, dan staat bij de bestemming je tijd **doorgestreept** met daaronder de verwachte aankomst, allebei rood |
| Auto (v0.8.3) | twee knoppen boven het maak-vak: **Trein** (al het OV, zoals het was) en **Auto** (de hele weg). Geen eigen kaart of navigatie: alleen de rijtijd en een knop **Google Maps** met de route ingevuld |
| Rijtijd auto | rustige weg (Valhalla, OpenStreetMap) + **gewone files** op die weekdag en dat halfuur (een jaar filedata van Rijkswaterstaat, per 2 km snelweg de lengte die op 80% van de dagen genoeg was) + 5% spits op snelwegen + **werkzaamheden** (NDW, elke dag). De snelste van max. 3 routes wint; is er een weg dicht als je er rijdt, dan zoekt hij eromheen. Liever te vroeg dan te laat, maar **nooit een garantie**: ongelukken van vandaag kent hij niet |
| Rijtijd getest | op 1500 stukken over een jaar was de filetijd op **90%** van de echte dagen genoeg (gewoon gemiddelde: 64%). Tegen gemeten tijden (NDW, di 22 dec 2026 17:19, rustige kerstweek): genoeg op **92%** van 1571 stukken snelweg. Zonder file is Valhalla zelf al voorzichtig: snelweg +6%, stad +36% |
| Fiets (v0.18) | derde knop naast Trein en Auto: de hele weg fietsen. Eronder kies je **Gewoon** of **E-bike**; voor allebei staat in Instellingen een schuif met je eigen snelheid (12 – 30 km/u; begint op 18 en 24). Net als bij de auto geen eigen kaart, wel een knop **Google Maps** met de fietsroute |
| Fietstijd | route (Valhalla) op jouw snelheid + **6 tellen per bocht** + **tegenwind** (Open-Meteo), stuk voor stuk teruggerekend vanaf je aankomst: het telt welke kant je op gaat en hoe hard het dat uur waait. Je verliest ongeveer een kwart van de wind die je raakt, zoals gemeten door Belikhov e.a. (2025, doi 10.1016/j.jcmr.2025.100083). Voorbeeld: een halfuur fietsen wordt recht tegen de wind in 35 min bij 15 km/u wind, 40 bij 30 km/u en 44 bij 40 km/u. Wind mee telt niet als winst: gaat hij liggen, dan kwam je te laat |
| Fietstijd getest | 17 ritten van 1 tot 12 km naast Google Maps (31 dec 2026), gewone fiets, zonder wind: **nooit eerder** dan Google, meestal gelijk tot 3 min later. Uitschieters: Domplein – Slot Zeist +4 en Rotterdam CS – Erasmus +6. Met een pont (Amsterdam CS – NDSM) +8. Zonder de tellen per bocht zat optijd er in de stad bij 5 van de 17 ritten 1 min onder |
| Wind kwijt | de wind telt zoals verwacht op het moment dat je de planning maakt, tot 15 dagen vooruit. Is er geen verwachting, dan staat er een gele regel bij dat de wind ontbreekt |
| Files bijwerken | 1× per jaar `python3 tools/jams.py <map met 12 maanden>`. Werkzaamheden gaan vanzelf: `.github/workflows/roads.yml` → branch `data` |
| Snelheid (v0.8.4) | Transitous staat ± **11 vragen** ineens toe, daarna 3 s wachten per vraag (gemeten); één lijstje kost er tot 9. Daarom: lijstje tonen zodra de beste reis bekend is, extra keuzes voor ‹ › daarna (dun streepje boven het lijstje) en alleen als er genoeg "budget" over is; antwoorden 2 min onthouden. Auto: route 1 uur onthouden (andere tijd = geen nieuwe vraag), files en werkzaamheden laden zodra je Auto kiest, werkzaamheden per vak van 10 km. Verbinding gaat open bij het starten; een hangende verbinding krijgt na 3 s een tweede poging |
| Reservekopie | elke start met een goed bestand maakt `optijd.json.bak`. Is het bestand kapot, dan komt de kopie terug (met melding) en blijft het kapotte bewaard als `.kapot` |
| Losse plek (v0.9) | bewaren hoeft niet: **Adres of plek zoeken…** in "Waar moet je zijn?" en "Vanaf" kiest een adres voor alleen deze keer; eronder staat **Bewaren**. Een naam is altijd optioneel (leeg = het adres). Recente adressen staan alleen in het zoekscherm |
| Vertraging (v0.9) | het lijstje **blijft bij jouw trein** en werkt zichzelf bij: elke minuut als de app open is, en vanaf 3 uur voor vertrek ongeveer elk kwartier op de achtergrond (`AlarmManager`; Android mag dat iets uitstellen). Rijdt je trein niet of mis je een overstap, dan komt er een andere reis in: op tijd als dat nog kan, anders de eerste die er is. **Melding** alleen als het ertoe doet: 5 min of meer verschil, ineens te laat (of juist weer op tijd), of een andere reis. Eén vraag per rit (`/v6/trip`); geen antwoord = lijstje blijft staan en hij probeert het opnieuw |
| Elke week (v0.9) | **↻** in het lijstje: kies de dagen. Vanaf 18:00 de avond ervoor (of als je optijd opent) staat het lijstje klaar, **zonder melding**; de wekker zet je zelf aan. Een lijstje dat je zelf maakte en nog moet komen wordt nooit vervangen. Weghalen: Instellingen → Elke week |
| Agenda (v0.9) | de eerstvolgende afspraken staan als knopjes in het maak-vak; één tik vult plek, tijd en dag in. Uit tot je het aanzet. Herkent een bewaarde plek in de titel; "Lokaal 3.12" of een Teams-link is geen adres → dan opent het zoekscherm |
| Tijd naar Transitous | altijd op hele seconden: met cijfers achter de komma zoekt de server stilletjes dagen terug |
| Reistijden | **geen** vaste reistijden meer: plek en bestemming hebben alleen een **locatie**; Transitous rekent fietsen/lopen + OV van deur tot deur (v0.7) |
| Fiets, lopen of bus | per plek (Thuis = Fiets), per keer te wisselen met de chips op het planscherm; laatste stuk naar de bestemming = lopen |
| Bus naar de trein (v0.14) | **lopen naar de halte → bus → trein**; bus en trein staan elk op een eigen regel. "Bus" is ook tram, metro of pont. Transitous kun je niet vragen om met de bus te beginnen, maar wel hoe ver je hooguit loopt: 15 min, en is het station dichterbij, dan 1 min minder dan dat. Dan blijven alleen reizen met een bus over. Liever één bus en dan de trein (of één bus helemaal) dan een reis met alleen bussen en overstappen. Rijdt er geen bus op tijd, dan een reis met lopen, met een regel erboven die dat zegt |
| Pijltjes bij de bus (v0.14) | ‹ › bij de bus kiest een andere bus, en **de trein blijft** zolang je hem haalt (en niet meer dan 90 min wacht); anders de eerste trein erna. Terugdrukken geeft weer je oude trein. ‹ › bij de trein kiest een andere trein, met de beste bus daarvoor. De eerdere bussen komen van Transitous (`numLegAlternatives=4`); een bus van de ene reis en de trein van een andere maakt de app zelf. Geen halte die net zoveel verder lopen is als je later weg kunt |
| Sjablonen | meerdere (Ochtend, Middag, …) + per keer stappen overslaan. Sinds v0.8 **geen tab meer**: ✏ rechtsboven in het lijstje-vak maakt van datzelfde vak de editor — chips om te wisselen, **+ Nieuw** = kopie van het huidige ("Ochtend 2"), tik op naam = hernoemen, 🗑 (als er > 1 is) |
| Sjabloon of per keer (v0.8) | in ✏-stand verandert het **sjabloon** (blijft) en het huidige lijstje rekent meteen mee; buiten ✏ tik je op een stap voor ± en Overslaan **alleen deze keer** |
| Zonder OV | vanzelf: als alleen fietsen/lopen het laatst vertrekken is, wordt dat de reis |
| Weergave stap | begintijd + naam + duur (`06:30  Aankleden  25 min`) |
| Marge | per bestemming, aanpasbaar in het bestemming-venster (standaard 0). Telt voor de **reiskeuze**, niet als "te laat" (v0.8.1) |
| Aankomst (v0.8.1) | geen extra zin: de **tijd bij de bestemming** kleurt — blauw = op tijd, **geel** = krap (≤ 5 min over, of binnen je marge), **rood** = na de tijd zelf. Alles in hele minuten (live-tijden met seconden tellen niet als te laat) |
| Navigatie (v0.8) | **geen onderbalk** meer: één hoofdscherm, **⚙** rechtsboven opent Instellingen (← terug); stip op ⚙ bij een update |
| Planscherm | boven: groot vak met lijstje van vorige keer + **✏** + knop **⏰ Wekker**; daaronder vak met Waar (uitklap), tijd, dag, vanaf; rechts **⟳** maakt nieuw lijstje |
| Plekken (v0.8) | **geen tab** meer: in de keuzelijsten "Waar moet je zijn?" en "Vanaf" heeft elke plek **✏** (naam, locatie, marge of fiets/lopen) en 🗑, plus "Nieuwe…". Maak zonder locatie → het ✏-venster gaat vanzelf open |
| Eerste keer (v0.8) | **welkomscherm** "Waar woon je?" zolang er geen plek met locatie is: zoeken of **Gebruik mijn locatie**, Fiets/Lopen, Klaar (→ plek Thuis). **Later** mag; dan vraagt hij het de volgende keer dat je de app opent weer |
| Laatste stuk | eigen regel in het lijstje: `08:51  Lopen naar School  4 min` |
| Minuten | − / + knoppen: **5 min** per tik (v0.17; van 22 naar 20 of 25), precies = tik op het getal en typ het |
| Volgorde stappen | slepen aan handvat ≡ |
| Tijd kiezen | snelkeuze (laatst gebruikte tijden) + klok; dag: Vandaag / Morgen / 📅 |
| Vervoer | alle OV (trein, bus, tram, metro, pont), **onbeperkt** overstappen |
| Zoeken | eigen **zoekscherm**; **PDOK** (overheid: elk adres, postcode, straat) + **Transitous/OpenStreetMap** (scholen, winkels, haltes) tegelijk; met een cijfer erin eerst adressen; recente keuzes (max 8) meteen zichtbaar; verbinding blijft open, 150 ms wachten na typen |
| Locatie van een plek | knop **"Ik ben nu hier"** (GPS + adres via PDOK; adres alleen als het binnen 1 km ligt) én **zoeken** |
| Extra op het station | instelbaar (standaard 3 min: fiets stallen, naar perron/halte), geldt voor alle reizen met OV |
| Updates | knop in Instellingen: **Bijwerken** downloadt de APK van GitHub en Android installeert hem; 1× per dag stil checken → stip op ⚙ + melding. Eerste keer: "installeren van onbekende apps" toestaan |
| GPS | gewone LocationManager (geen Google-bibliotheken); toestemming gevraagd bij eerste keer openen |
| Treinregel | standaard `1 overstap · +3 min` (of `op tijd` / `nog geen live-info`) + pijltje ⌄; uitgeklapt per rit: naam + spoor, vertraging, overstap (station + minuten), richting |
| Veilig rekenen | vertrek volgens dienstregeling (vertraging kan inlopen), aankomst = de laatste van dienstregeling/live |
| Uiterlijk (v0.12) | Instellingen → **Uiterlijk**: Standaard (zoals het was), Modern, Minimalistisch, Retro, Cyberpunk, Natuur. Een uiterlijk mag alles tekenen en ruimte geven, maar **nooit de volgorde** van planning of knoppen veranderen |
| Natuur (v0.12) | oerwoud, poolgebied, bos, oceaan, woestijn, met één foto per gebied; **Afwisselen** kiest elke keer dat je de app opent een ander gebied |
| Dieren (v0.13) | foto's van echte dieren, uitgeknipt; overdag andere dan 's nachts. Ze **staan stil** (in v0.12 liepen er silhouetten). Eén of twee op de rand van de planning, **hooguit twee ín de planning** (één bij je doel; de andere waar je nu bent, en anders bij de extra wekkers of achter een stap), de rest op het veld "Van" en op de grote knop. Past een dier niet, dan staat het er niet |
| Achtergrond (v0.13) | Modern: zes kleurcombinaties. Minimalistisch: schuifbalk van zwart naar wit (of automatisch, net als de telefoon); de tekst en het vlak van een blok rekenen mee, zodat alles op elke tint leesbaar is en je de blokken uit elkaar houdt |
| Vegen (v0.13) | naar links = Instellingen (daar zit ook ⚙), naar rechts = terug. De pagina's volgen je vinger; na een derde (of een snelle veeg) gaat hij vanzelf verder. Wat zelf opzij schuift (tijden, schuifbalken) houdt zijn eigen veeg |
| Galaxy (v0.16) | altijd donker en blauw. Onder de keuze staat **Achtergrond**: **Foto** (Arp 273, staat stil) of **Live** (NGC 1232, draait in 2 minuten rond, met de armen achteraan zoals in het echt). Details: een kleine astronaut aan een lijn boven de planning, je dag als sterrenbeeld (een ster per stap, stippen voor de reis, een planeet als doel), bij het maken vlieg je langs de sterren, op het wekkerscherm komt de zon op achter de aarde. Alleen echte foto's waarvan de licentie vaststaat |
| Custom (v0.17) | Modern met je eigen achtergrond. **Van je telefoon** (Android): de app mag die achtergrond laten zien maar niet bekijken, dus helder glas; de kleuren komen van Android. **Eigen foto**: zelf schuiven en zoomen, matglas. De foto staat alleen in de opslag van de app (schermgroot, plus een kleine wazige), de kleuren en licht/donker worden uit de foto berekend, en het glas dekt net genoeg af om elke tekst leesbaar te houden. Op een iPhone kan alleen een eigen foto |
| Transparantie (v0.17) | schuif bovenaan Uiterlijk, 0 … 100%, één stand voor alle uiterlijken, verandert mee met je vinger. Niet aangeraakt = elk uiterlijk zoals het ontworpen is. De rand van een blok verdwijnt als laatste; op een foto komt vanaf 55% een zachte gloed achter de tekst, zodat die ook op 100% leesbaar blijft |
| Beweging (v0.12) | rustig, altijd iets; stil bij batterijbesparing of animaties uit. Los bij het maken van een planning |
| Licht/donker (v0.12) | alles volgt de telefoon, behalve Retro, Cyberpunk en Galaxy: die zijn altijd donker. Een eigen foto beslist zelf (licht of donker), en wordt 's nachts gedimd |
| Batterij (v0.12) | meetlat: een uiterlijk dat stilstaat kost minder dan Standaard terwijl je scrolt. Standaard tekent stilstaand niets. Daarom: 12 beelden/s (Modern, Minimalistisch, Retro) of 20–24 (Cyberpunk, Natuur, Galaxy); zacht licht wordt klein getekend en uitgerekt (`Soft`); schaduwen zijn plaatjes die één keer gemaakt worden, dieren staan stil; wat beweegt heeft een eigen laag. Op de achtergrond beweegt er niets |

| iPhone (v0.15) | **dezelfde app**, geen website: een website mag op een iPhone geen wekker zetten. Kotlin + Compose Multiplatform, dus één planner en één set schermen voor allebei; op Android zijn dat precies dezelfde onderdelen van Google als eerst |
| Gratis op iPhone | via **SideStore**: niet in de App Store, want dat kost $ 99 per jaar. De handleiding staat in `docs/iphone.md`. Apple laat zo'n app 7 dagen werken; SideStore vernieuwt hem. Later alsnog in de App Store kan met dezelfde code |
| Wekker op iPhone | **AlarmKit** (iOS 26): iOS laat hem zelf afgaan, ook op stil, met een focus aan of met optijd dicht. **Stop** en **Ik ben wakker** werken hetzelfde. Op een oudere iPhone, of zonder toestemming, laat optijd zien welke tijden je zelf in de app Klok zet |
| Melding op iPhone | bij de eerste start, tot je op **Begrepen** tikt, en altijd terug te vinden in Instellingen: drie punten met ✓ of ✕ (via SideStore, iOS 26, wekkers toegestaan) en wat er gebeurt als je de handleiding niet volgt. optijd ziet zelf of SideStore of AltStore hem heeft geïnstalleerd |
| Niet op iPhone | eigen geluid kiezen, trillen, scherm inschakelen en voorlezen: dat mag een app daar niet, dus die keuzes staan er niet. Vertraging bekijken met de app dicht doet iOS alleen als het uitkomt |

## Code-opbouw

```
shared/src/commonMain/kotlin/app/optijd/      — Android en iPhone samen
 ├─ model/    Sjabloon, Stap, Plek, Plan       — alleen data
 ├─ engine/   Planner: rekent terug · Maker: zoekt reizen · Live: vertraging en elke week · Appointments: agenda · Alarms: welke wekker en welke herinnering wanneer
 │                                             — puur Kotlin, getest met de 3 papieren lijstjes
 ├─ data/     opslag (JSON), Transitous (OV), Valhalla (routes) met Car (auto: files, werkzaamheden) en Cycling (fiets: wind), PDOK (adressen), GitHub (updates) — geen extra libraries
 ├─ lang/     alle teksten, één bestand per taal
 ├─ phone/    wat een telefoon moet kunnen: Phone (toestemming, locatie, agenda), Ringer (wekkers), Keeper (houdt de planning bij), Updater
 └─ ui/       schermen + thema; look/ = de uiterlijken: `Style` zegt wat een uiterlijk kan tekenen, elk uiterlijk is één bestand (Natuur: `Land` + `Lands`; `Scene` = een foto als achtergrond met matglas erop, voor Natuur, Galaxy en Custom; `Own` = je eigen foto en de kleuren die erbij horen). `LocalStyle` = null is Standaard, gewoon Material
shared/src/androidMain, iosMain               — hetzelfde, maar op de manier van die telefoon: bestanden, internet, tekenen, tijd
           javaMain, skikoMain                — wat Android en de tests delen; wat iPhone en de tests delen
shared/assets/                                — foto's, letters, symbolen, files
app/src/main/kotlin/app/optijd/system/        — Android: RingService (wekker) + ChimeService + Voice (herinneringen), Sounds, GPS, meldingen, agenda
iosApp/                                       — iPhone: start de app (App.swift) en zet de wekkers (Alarms.swift); project.yml = het Xcode-project
```

Uitgangspunten: weinig dependencies, release-build met R8 (APK ± 4,5 MB, ruim de helft foto's en letters), elk blok los uitbreidbaar.

## Fases

- [x] **0. Fundament** — tools, privé repo, lege app, GitHub bouwt + publiceert ondertekende APK
- [x] **1. Rekenhart** — model + planner + opslag; de 3 lijstjes als tests
- [x] **2. Schermen** — planscherm, sjabloon-editor (slepen, −/+), plekken + bestemmingen, wekker-knop
- [x] **3. Treinen** — Transitous: stations zoeken, treinen ophalen, beste trein + wisselen, bronvermelding, Instellingen-tab
- [x] **4. Locatie** — automatische suggestie vanaf waar, "Hier (GPS)" met fiets/lopen, locatie van plekken, nieuw zoekscherm
- [x] **4b. Deur tot deur** (v0.7) — alleen locaties, Transitous kiest zelf halte/station/bus; snel zoeken (PDOK + Transitous, recent); update-knop
- [x] **4c. Eén scherm** (v0.8) — sjabloon-editor in het lijstje-vak (✏), meerdere sjablonen met chips, plekken via ✏ in de keuzelijsten, welkomscherm, ⚙ rechtsboven, geen tabbalk
- [x] **4d. Fixes** — wekker-waarschuwing, geen wekker op de verkeerde dag, reservekopie
- [x] **4e. Auto** (v0.8.3) — knoppen Trein/Auto, rijtijd met gewone files en werkzaamheden, knop naar Google Maps
- [x] **4f. UI en animaties** (v0.8.5) — logo: het midden van de klok staat in het midden. Formulier in groepjes (dicht bij elkaar = hoort bij elkaar), tijden op één regel met "Anders" altijd rechts, "Maak planning" als brede knop onderaan; even hoog bij Trein en Auto, zodat er niets onder je vinger verspringt. Beweging staat in `ui/Motion.kt`; regel: een animatie laat alleen zien wat al gebeurd is, niets wacht erop. Schuifknop, rollende tijden, uitklappen, schermovergang, naar boven na Maak, en veren bij het scrollen (hele pixels: halve maakten het tekenen 70% trager)
- [x] **5. Extra's** (v0.9) — live vertraging met melding, elke week klaarzetten, afspraken uit de agenda, losse plekken zonder bewaren
- [x] **6. Eigen wekker** (v0.10) — belletjes per stap, losse wekkers, wekkerscherm, meeschuiven als je trein verandert, herinnering per stap
- [x] **7. Talen** (v0.11) — zes talen, korte herinneringstonen
- [x] **8. Uiterlijk** (v0.12) — zes uiterlijken, ook op het wekkerscherm (en vóór het ontgrendelen: de keuze staat in opslag die dan al open is). Tests bewaken dat alle tekst leesbaar is (contrast 4,5) en dat elk symbool in elke set bestaat
- [x] **9. Uiterlijk, deel 2** (v0.13) — echte dieren die stilstaan, verdeeld over het scherm; kleuren voor Modern en een schuifbalk voor Minimalistisch; vegen tussen planning en Instellingen
- [x] **10. Bus naar de trein** (v0.14) — derde keuze naast Fiets en Lopen; losse wekkers zekerder; namen en getallen typen vervangt wat er stond

- [x] **11. iPhone** (v0.15) — gedeelde code, wekkers met AlarmKit, melding en handleiding voor SideStore
- [x] **12. Galaxy** (v0.16) — zevende uiterlijk, met een stilstaande en een draaiende achtergrond
- [x] **13. Eigen achtergrond** (v0.17) — achtste uiterlijk Custom, schuif voor de transparantie, minuten in stappen van 5
- [ ] **14. Fiets** (v0.18) — de hele weg fietsen, gewoon of e-bike op je eigen snelheid, met tegenwind

## Release maken

```sh
git tag v0.10.0 && git push origin v0.10.0   # GitHub bouwt en zet de .apk (Android), de .ipa en optijd-iphone.json (iPhone, SideStore) bij Releases
```

De iPhone-app wordt maar één keer gebouwd en getest: na een push naar `ios`. Zijn die tests goed, voeg `ios` dan samen met `main` en zet het
label. GitHub herkent dat het precies dezelfde bestanden zijn (`tools/tested.sh`), neemt de geteste app over en zet er alleen het
versienummer in. Verandert er na de test nog iets, al is het één letter, dan bouwt en test hij opnieuw.

Wachten op een Mac van GitHub duurt lang. Daarom eerst hier testen (`WalkTest`, zie README, ongeveer een minuut) en pas aan het eind één keer
naar `ios`. Android wacht daar niet op: een label op `main` zet de .apk er in een paar minuten bij. Is de iPhone-test later klaar, start dan de
iPhone-taak van dat label opnieuw (`gh run rerun`); die zet de .ipa en `optijd-iphone.json` er alsnog bij.
