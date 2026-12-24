# Tekninen kuvaus

Kotlin ja Jetpack Compose, ei muita ulkoisia kirjastoja kuin AndroidX. Vähintään Android 10 (API 29).

## Tiedon kulku

```mermaid
flowchart LR
    ECU[Moottorinohjaus] -->|CAN 500 kbit/s| CX[OBDLink CX]
    CX -->|Bluetooth LE| Link[CxLink]
    Link --> Reader[CarReader]
    Sim[SimulatedDrive] --> VM[GaugeViewModel]
    Reader --> VM
    Motion[MotionSensor] --> Reader
    VM --> UI[Näkymät]
```

| Tiedosto | Tehtävä |
|---|---|
| `car/CxLink.kt` | Bluetooth-yhteys, laitepari ja viestit sovittimelle |
| `car/CarReader.kt` | Mitä autolta kysytään ja kuinka usein |
| `car/Obd.kt` | Vastausten tulkinta |
| `car/MotionSensor.kt` | G-voimat laitteen omista antureista |
| `data/Metric.kt` | Daily-näkymän mittarit, asteikot ja rajat |
| `data/Dashboards.kt` | Mittaristojen tallennus ja muokkaus |
| `data/Trackers.kt` | Öljyvaroitus, 0–100-aika, huippuarvot ja matka |
| `GaugeViewModel.kt` | Yhdistää tiedot ja pitää yllä sovelluksen tilaa |
| `ui/` | Näkymät ja piirretyt mittarit |

Polut ovat kansiossa `android/app/src/main/java/com/z4gauges/app/`.

## Mitä autolta kysytään

Sovellus kysyy ensin, mitä tietoja auto tukee, ja pyytää sitten vain niitä.

| Milloin | OBD-tiedot (palvelu 01) |
|---|---|
| Jatkuvasti | Nopeus, kierrokset, imusarjan paine, kaasu, kuorma, sytytysennakko |
| 2 s välein | Jäähdytysneste, imuilma, öljy, ilmanpaine, ulkolämpötila, polttoaineen paineet, tankin määrä |
| 0,5 s välein, jos kulutus on käytössä | Kulutus, tai ilmamassa, josta kulutus arvioidaan |
| 5 s välein | Akun jännite sovittimelta |

- **Ahtopaine** = imusarjan paine − ilmanpaine. Jos auto ei anna ilmanpainetta, käytetään arvoa 101,3 kPa.
- **Keskikulutus** näkyy, kun kulutustietoa on kertynyt 0,5 km:n matkalta. Ilmamassasta laskettu arvo on karkea arvio.
- **Car check** lähettää lisäksi kolme BMW:n omaa lukupyyntöä (`300E01`, `301A01`, `303F01`), ja vain auton seistessä.

## Periaatteet

- **Vain lukua.** Vikakoodeja ei poisteta eikä mitään ohjelmoida.
- **Ei vanhoja arvoja.** Kun auto lakkaa vastaamasta, lukema katoaa eikä jää näyttöön.
- **Auto saa nukkua.** Kun auto ei ole vastannut noin minuuttiin, kyselyjä harvennetaan.
- **Ei verkkoa.** Sovelluksella ei ole internet-lupaa. Auton valinta ja mittaristot tallentuvat vain laitteeseen.

## Näytön koko

Näkymät on suunniteltu kokoihin 1280×800 (tabletti) ja 915×412 (puhelin), ja ne skaalataan näyttöön. Asettelu valitaan näytön muodon mukaan.

## Testit

```bash
cd android
./gradlew testDebugUnitTest    # yksikkötestit
./gradlew lintDebug            # Androidin koodintarkistus
```

Testit käyttävät jäljiteltyä sovitinta ja autoa, joten laitteita ei tarvita.

## Kansiot

- `android/`: sovellus
- `design/`: alkuperäiset näyttösuunnitelmat (osin vanhentuneet)
- `docs/`: tämä dokumentaatio ja kuvakaappaukset
