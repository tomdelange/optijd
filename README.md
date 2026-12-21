# Optijd

Android-app die je opsta-lijstje terugrekent vanaf "hoe laat moet ik waar zijn", met je eigen
sjabloon en de NS-treinen. Zie [PLAN.md](PLAN.md) voor keuzes en voortgang.

## Installeren op je telefoon

1. Open op je telefoon github.com in de browser en log in.
2. Ga naar deze repo → **Releases** → nieuwste versie → tik op `Optijd-vX.Y.Z.apk`.
3. Open het gedownloade bestand en sta "installeren uit onbekende bron" toe voor je browser.
4. Update: zelfde stappen; je gegevens blijven bewaard.

## Lokaal bouwen

```sh
export JAVA_HOME=~/.local/share/jdk/21 ANDROID_HOME=~/Android/Sdk
./gradlew testReleaseUnitTest assembleRelease   # → app/build/outputs/apk/release/app-release.apk
```

De ondertekensleutel staat in `.signing/` (niet in git). **Kwijt = updates niet meer mogelijk**
zonder de app te verwijderen, dus bewaar een kopie.
