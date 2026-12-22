# optijd

Android-app die je opsta-lijstje terugrekent vanaf "hoe laat moet ik waar zijn", met je eigen
sjabloon en de beste reis van deur tot deur (fiets/lopen + trein, bus, tram). Zie [PLAN.md](PLAN.md) voor keuzes en voortgang.

## Installeren op je telefoon

1. Open op je telefoon de [nieuwste release](https://github.com/tomdelange/optijd/releases/latest).
2. Tik op `optijd-vX.Y.Z.apk`.
3. Open het gedownloade bestand en sta "installeren uit onbekende bron" toe voor je browser.
4. Updaten: in de app via **⚙ (rechtsboven) → Updates → Bijwerken** (de eerste keer vraagt Android
   of optijd apps mag installeren). Je gegevens blijven bewaard.

## Lokaal bouwen

```sh
export JAVA_HOME=~/.local/share/jdk/21 ANDROID_HOME=~/Android/Sdk
./gradlew test assembleRelease   # → app/build/outputs/apk/release/app-release.apk
```

De ondertekensleutel staat in `.signing/` (niet in git). **Kwijt = updates niet meer mogelijk**
zonder de app te verwijderen, dus bewaar een kopie.

## Bronnen

Reisinformatie komt van [Transitous](https://transitous.org), een gratis open reisplanner
van vrijwilligers. Zie [hun bronnen](https://transitous.org/sources/) (o.a. OpenOV/NDOV en
© [OpenStreetMap](https://www.openstreetmap.org/copyright)-bijdragers). Adressen komen van de
[PDOK Locatieserver](https://www.pdok.nl/) van de Nederlandse overheid.

## Privacy

Alles wat je invult blijft op je telefoon. Naar Transitous en PDOK gaan alleen je zoekvragen en
de twee punten (vertrek en bestemming) die nodig zijn om een reis te vinden. Naar GitHub gaat
alleen de vraag "wat is de nieuwste versie?" (1× per dag). Je locatie wordt alleen gebruikt
terwijl de app open is.

## Licentie

[GPL-3.0](LICENSE): je mag de code gebruiken en aanpassen, maar wie een eigen versie verspreidt,
moet die ook open-source maken.
