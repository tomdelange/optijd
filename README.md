# optijd

Android-app die je opsta-lijstje terugrekent vanaf "hoe laat moet ik waar zijn", met je eigen
sjabloon en echte treintijden. Zie [PLAN.md](PLAN.md) voor keuzes en voortgang.

## Installeren op je telefoon

1. Open op je telefoon de [nieuwste release](https://github.com/tomdelange/optijd/releases/latest).
2. Tik op `optijd-vX.Y.Z.apk`.
3. Open het gedownloade bestand en sta "installeren uit onbekende bron" toe voor je browser.
4. Update: zelfde stappen; je gegevens blijven bewaard.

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
© [OpenStreetMap](https://www.openstreetmap.org/copyright)-bijdragers).

## Privacy

Alles wat je invult blijft op je telefoon. Naar Transitous gaan alleen de zoekvragen en de
stations (of, bij "Hier", je GPS-punt) die nodig zijn om reizen te vinden. Je locatie wordt
alleen gebruikt terwijl de app open is.

## Licentie

[GPL-3.0](LICENSE): je mag de code gebruiken en aanpassen, maar wie een eigen versie verspreidt,
moet die ook open-source maken.
