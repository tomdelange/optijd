# optijd

App voor Android en iPhone die je ochtendplanning terugrekent vanaf "hoe laat moet ik waar zijn", met je eigen
sjabloon en de beste reis van deur tot deur (fiets, lopen of de bus naar de trein, of helemaal met de auto of de fiets). Heeft je trein
vertraging, dan werkt de planning zichzelf bij, krijg je een melding en gaat je wekker zo nodig eerder. Zie [PLAN.md](PLAN.md) voor keuzes en voortgang.

In het Nederlands, Engels, Duits, Frans, Spaans en Pools: optijd volgt de taal van je telefoon, of je kiest zelf
een taal in Instellingen. Verbetering van een vertaling? De teksten staan in `shared/src/commonMain/kotlin/app/optijd/lang/`.

## Uiterlijk

In **Instellingen → Uiterlijk** kies je hoe optijd eruitziet: Standaard, Modern, Minimalistisch, Retro, Cyberpunk,
Natuur (oerwoud, poolgebied, bos, oceaan of woestijn, of elke keer een ander gebied), Galaxy (een foto van de ruimte,
of een sterrenstelsel dat langzaam draait) of Custom: je eigen achtergrond. Bij Modern kies je uit zes
kleurcombinaties, bij Minimalistisch schuif je de achtergrond van zwart naar wit. De indeling blijft overal gelijk.
De bewegingen zijn rustig en staan stil als je batterijbesparing aanzet of animaties uitzet.

**Custom** laat de achtergrond van je telefoon zien (Android), of een foto die je zelf kiest, verschuift en zoomt
(Android en iPhone). De kleuren van optijd volgen je achtergrond. Je foto blijft op je telefoon.

Met de schuif **Transparantie** bovenaan maak je alle blokken doorzichtiger of juist dichter, in elk uiterlijk.
**Herstellen** zet ze terug zoals ze bij het uiterlijk horen.

Veeg op het beginscherm naar links voor de instellingen, en naar rechts om terug te gaan.

![Standaard, Modern, Minimalistisch, Retro en Cyberpunk](docs/uiterlijk-1.webp)
![Natuur: oerwoud, poolgebied, bos, oceaan en woestijn](docs/uiterlijk-2.webp)
![Kleuren van Modern en tinten van Minimalistisch](docs/uiterlijk-3.webp)
![Galaxy: Foto, Live, een planning maken, de wekker en de keuze in Instellingen](docs/uiterlijk-4.webp)
![Custom: twee eigen foto's, een foto plaatsen, de achtergrond van de telefoon en de schuif Transparantie](docs/uiterlijk-5.webp)

De makers van de foto's, dieren, symbolen en letters staan in [CREDITS.md](CREDITS.md).

## Installeren op Android

1. Open op je telefoon de [nieuwste release](https://github.com/tomdelange/optijd/releases/latest).
2. Tik op `optijd-vX.Y.Z.apk`.
3. Open het gedownloade bestand en sta "installeren uit onbekende bron" toe voor je browser.
4. Updaten: in de app via **⚙ (rechtsboven) → Updates → Bijwerken** (de eerste keer vraagt Android
   of optijd apps mag installeren). Je gegevens blijven bewaard.

## Installeren op een iPhone

> De iPhone-versie is nieuw en nog een test: getest in de simulator, nog niet op een echte iPhone.

Gratis, maar niet via de App Store: je installeert optijd met **SideStore**. Volg de **[handleiding voor iPhone](docs/iphone.md)**
([English](docs/iphone.en.md)). SideStore heb je ook daarna nodig: die vernieuwt optijd elke week, en dat kan automatisch.

- **Met de handleiding** (iOS 26 of nieuwer): optijd zet je wekkers zelf.
- **Zonder:** na 7 dagen opent optijd niet meer, en je zet je wekkers zelf in de app Klok.

## Lokaal bouwen

```sh
export JAVA_HOME=~/.local/share/jdk/21 ANDROID_HOME=~/Android/Sdk
./gradlew test assembleRelease   # → app/build/outputs/apk/release/app-release.apk
```

De iPhone-app bouwen kan alleen op een Mac: `cd iosApp && xcodegen && open optijd.xcodeproj`. GitHub doet het bij elke push
([iphone.yml](.github/workflows/iphone.yml)) en bewaart plaatjes van de app in de simulator. Of de gedeelde code klopt voor
iPhone zie je ook op Linux: `./gradlew :shared:compileKotlinIosArm64`.

Hoe de app er op een iPhone uitziet, zie je zonder Mac in ongeveer een minuut: `./gradlew :shared:jvmTest --tests '*Walk*' --tests '*Looks*Test'`
([WalkTest.kt](shared/src/jvmTest/kotlin/app/optijd/ui/WalkTest.kt)). Die test loopt met een vinger door de hele app op een iPhone 17 en een
iPhone SE en bewaart de plaatjes in `shared/build/screens`. Alleen wat van iOS zelf is (de wekker, het fotoscherm) zit er niet in.

De ondertekensleutel staat in `.signing/` (niet in git). **Kwijt = updates niet meer mogelijk**
zonder de app te verwijderen, dus bewaar een kopie.

## Bronnen

Reisinformatie komt van [Transitous](https://transitous.org), een gratis open reisplanner
van vrijwilligers. Zie [hun bronnen](https://transitous.org/sources/) (o.a. OpenOV/NDOV en
© [OpenStreetMap](https://www.openstreetmap.org/copyright)-bijdragers). Adressen komen van de
[PDOK Locatieserver](https://www.pdok.nl/) van de Nederlandse overheid.

Auto- en fietsroutes komen van [Valhalla](https://github.com/valhalla/valhalla) op de server van
[FOSSGIS](https://www.fossgis.de/), gewone files uit de
[filedata van Rijkswaterstaat](https://downloads.rijkswaterstaatdata.nl/filedata/) en werkzaamheden uit de
[planning van NDW](https://opendata.ndw.nu/). `tools/jams.py` maakt van een jaar files `shared/assets/jams.bin`;
`tools/works.py` draait elke dag op GitHub en zet de werkzaamheden op de branch `data`.

De windverwachting voor de fiets komt van [Open-Meteo](https://open-meteo.com/)
([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)).

## Privacy

Alles wat je invult blijft op je telefoon. Naar Transitous (OV), Valhalla/FOSSGIS (auto en fiets)
en PDOK gaan alleen je zoekvragen en de twee punten (vertrek en bestemming) die nodig zijn om een reis
te vinden; bij de fiets ook hoe snel je fietst. Open-Meteo (wind) hoort alleen in welke streek je fietst, op
zo'n 10 km nauwkeurig: geen adres en geen tijd. Google krijgt die twee punten alleen als je op de knop **Google Maps** tikt. Naar GitHub gaat
alleen de vraag "wat is de nieuwste versie?" en "welke werkzaamheden zijn er in Nederland?" (1× per dag). Je locatie wordt alleen gebruikt
terwijl de app open is.

Je agenda leest optijd alleen als je dat aanzet, en die blijft op je telefoon. Tik je een afspraak aan, dan
gaat alleen het adres ervan als zoekvraag naar PDOK en Transitous. Vanaf 3 uur voor vertrek vraagt optijd ook op
de achtergrond aan Transitous of je trein op tijd rijdt (uit te zetten in Instellingen).

Laat je de stappen voorlezen, dan gebruikt optijd alleen een stem die op je telefoon zelf werkt, geen online stem.

## Licentie

[GPL-3.0](LICENSE): je mag de code gebruiken en aanpassen, maar wie een eigen versie verspreidt,
moet die ook open-source maken. Voor foto's, symbolen en letters gelden de licenties in
[CREDITS.md](CREDITS.md).
