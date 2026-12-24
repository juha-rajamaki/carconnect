# Käyttöohje

Kuvat ovat simuloidusta ajosta.

## 1. Yhdistä autoon

1. Kytke OBDLink CX auton OBD-pistokkeeseen ja laita virta päälle.
2. Avaa sovellus ja paina **Connect**.
3. Salli Bluetooth, kun Android kysyy. Android 10 ja 11 vaativat myös sijaintiluvan ja sijainnin päälle, koska ne eivät muuten löydä Bluetooth-laitteita.
4. Hyväksy laitepari ensimmäisellä kerralla **5 minuutin kuluessa** sovittimen kytkemisestä. Jos pyyntöä ei näy, vedä ilmoitusvalikko alas.
5. Paina **Open gauges**.

![Moottorin valinta](screenshots/engine.webp)
![Yhteys](screenshots/car.webp)

**Simulated drive** käynnistää esittelyajon ilman autoa.

## 2. Vaihda auton kuva

Paina ratasta ja valitse auto listasta. Valinta muuttaa vain kuvan, ei mittareita.

![Asetukset](screenshots/settings.webp)
![Punainen auto](screenshots/car-red.webp)

## 3. Daily

Viisi mittaria ja moottorin tila: kylmä, lämpenee, valmis tai liian kuuma. Jos yhteys katkeaa, sama palkki kertoo syyn, ja sovellus yrittää yhdistää uudelleen.

![Daily](screenshots/daily.webp)

### Vaihda mittareita

1. Paina **Edit** ja napauta mittaria.
2. Valitse uusi mittari listasta. Listassa näkyy, minkä arvon auto antaa juuri nyt. Jos mittari on jo näkymässä, ne vaihtavat paikkaa.
3. Paina **Done**. **Reset all** palauttaa alkuperäiset mittarit.

![Muokkaus](screenshots/edit.webp)
![Mittarien lista](screenshots/picker.webp)

### Tallenna omia mittaristoja

Paina **Edit → Dashboards**.

- **Save as new** tallentaa näkyvät mittarit uudella nimellä. Vanha mittaristo ei muutu.
- **Use** ottaa mittariston käyttöön.
- **Edit**, **Rename** ja **Delete** muokkaavat, nimeävät uudelleen ja poistavat.

![Mittaristot](screenshots/dashboards.webp)

## 4. Sport

Kierrokset, ahtopaine, nopeus ja G-voimat. 0–100-ajanotto alkaa itsestään, kun auto lähtee liikkeelle paikaltaan. **Reset peaks** nollaa huippuarvot.

![Sport](screenshots/sport.webp)

## 5. Data

Kaikki lukemat yhdessä taulukossa. **Check on car** tarkoittaa, ettei ole vielä varmistettu, antaako auto tiedon.

![Data](screenshots/data.webp)

**Car check** kerää sovittimen raakavastaukset, joiden avulla BMW:n omia tietoja voi lisätä sovellukseen. Aja se auton seistessä virta päällä ja jaa tulos **Share**-napilla. Raportissa ei ole alustanumeroa. Simuloidussa ajossa napin tilalla on **Test alert**, jolla voi kokeilla öljyvaroitusta.

## 6. Öljyvaroitus

Varoitus tulee koko näytölle 130 °C:ssa. Se voi tulla uudelleen vasta, kun öljy on jäähtynyt alle 120 °C:een. Varoitus toimii vain, jos auto antaa öljyn lämpötilan.

![Öljyvaroitus](screenshots/alert.webp)

## Puhelimessa

Puhelimessa painikkeet ovat oikeassa reunassa.

![Puhelin](screenshots/phone.webp)

## Jos jokin ei toimi

| Viesti | Mitä teet |
|---|---|
| No OBDLink CX found | Tarkista, että sovitin on paikallaan eikä toinen sovellus käytä sitä |
| Pairing failed | Irrota sovitin, kytke se takaisin ja yritä 5 minuutin kuluessa |
| Turn the ignition on | Laita autoon virta päälle |
| Mittarissa näkyy "–" | Auto ei anna tätä arvoa, tai yhteys on poikki |
