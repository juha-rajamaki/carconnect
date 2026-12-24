# Z4 Gauges

Android-sovellus, joka tekee tabletista tai puhelimesta lisämittariston BMW Z4 E89:ään. Se näyttää autosta tietoja, joita oma mittaristo ei näytä, kuten ahtopaineen, imuilman lämpötilan ja akun jännitteen.

![Daily-näkymä](docs/screenshots/daily.webp)

## Kenelle

- **BMW Z4 E89 sDrive35i tai 35is** eli N54-moottori. N52 ja N20 näkyvät valikossa, mutta ne eivät ole vielä käytössä.
- **OBDLink CX** -sovitin auton OBD-pistokkeessa. Muut sovittimet eivät toimi.
- **Android 10 tai uudempi** tabletti tai puhelin vaakasuunnassa.

Ilman autoa sovellusta voi kokeilla simuloidulla ajolla.

## Mitä se tekee

| Näkymä | Sisältö |
|---|---|
| **Car** | Yhteyden tila ja oman auton kuva |
| **Daily** | Viisi mittaria, jotka voit valita itse, ja moottorin tila sanoina |
| **Sport** | Kierrokset, ahtopaine, nopeus, G-voimat, 0–100 km/h -aika ja huippuarvot |
| **Data** | Kaikki lukemat sekä niiden pienin ja suurin arvo |

Lisäksi:

- omat mittaristot, jotka tallennetaan nimellä
- koko näytön varoitus, kun öljy kuumenee liikaa
- ajoaika, matka, keskinopeus ja keskikulutus
- liukkausvaroitus, kun ulkona on 3 °C tai kylmempää

Sovelluksen tekstit ovat englanniksi. Kaikki näkymät kuvineen: **[Käyttöohje](docs/kaytto.md)**.

| | |
|---|---|
| ![Auton näkymä](docs/screenshots/car.webp) | ![Sport](docs/screenshots/sport.webp) |

## Miten se toimii

Auto → OBDLink CX → Bluetooth LE → sovellus. Sovellus lähettää autolle vain lukupyyntöjä: se ei muuta auton asetuksia eikä poista vikakoodeja. Se ei käytä internetiä, ja tiedot pysyvät laitteessa. Tarkemmin: **[Tekninen kuvaus](docs/tekniikka.md)**.

## Asennus

Valmista asennustiedostoa ei ole repossa, joten sovellus rakennetaan itse. Tarvitset JDK 17:n ja Android SDK:n (API 35).

```bash
git clone https://github.com/juha-rajamaki/carconnect.git
cd carconnect/android
./gradlew assembleDebug        # Windowsissa gradlew.bat assembleDebug
```

Asenna tabletille tai puhelimelle tiedosto `app/build/outputs/apk/debug/app-debug.apk`. Voit myös avata `android`-kansion Android Studiossa.

## Tilanne

Sovellusta on testattu emulaattorissa ja virtuaalisella OBDLink CX:llä, **ei vielä oikeassa autossa**.

- Ei ole varmistettu, antaako N54 öljyn lämpötilan, ulkolämpötilan, polttoainetiedot ja polttoaineen paineet tavallisilla OBD-kyselyillä. Jos arvoa ei saada, mittarissa näkyy "–".
- Vaihteistoöljyä ja sylinterien sytytyseroa ei vielä lueta autosta. Ne näkyvät vain simuloidussa ajossa.
- Lämpötilarajat, kuten öljyvaroituksen 130 °C, ovat alustavia.

> **Turvallisuus:** kiinnitä laite niin, ettei se peitä näkyvyyttä, ja tee asetukset auton seistessä. Sovellus ei korvaa auton omia mittareita eikä varoituksia.

## Lisenssit

Fontit Chakra Petch ja Rajdhani on julkaistu SIL Open Font License -lisenssillä ([android/licenses](android/licenses)). Projekti on harrastustyö, eikä sillä ole yhteyttä BMW:hen tai OBDLinkiin.
