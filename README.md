# Z4 Gauges

An Android app that turns a tablet or phone into an extra gauge screen for the BMW Z4 E89 and the 3 Series G20. It shows readings the car's own instruments do not, such as boost, intake air temperature and battery voltage.

![Daily screen](docs/screenshots/daily.webp)

## Who it is for

- **BMW Z4 E89 sDrive35i or 35is**, which have the N54 engine.
- **BMW 3 Series G20** with the B48 petrol engine, through standard OBD readings. Not tested on a car yet.
- N52 and N20 are listed in the app but do not work yet.
- An **OBDLink CX** (Bluetooth) or, for the N54 only, an **MHD Wi-Fi** adapter in the car's OBD port. Other adapters do not work.
- A tablet or phone with **Android 10 or newer**, used in landscape.

You can also try the app without a car, using a simulated drive.

## What it does

| Screen | Contents |
|---|---|
| **Car** | Connection status and a picture of your car |
| **Daily** | For calm driving: revs and speed, boost, engine oil, fuel and hybrid battery, and music buttons |
| **Sport** | For brisk driving: revs with speed and boost beside them, battery, fuel level, gear and engine oil |
| **Track** | Rev bar, boost, speed, G-force, oil, coolant and 0–100 km/h time |
| **Data** | Every reading with its lowest and highest value |

It also has:

- sixteen grid templates, including a triple gauge, with gauges you can swap, and your own dashboards saved by name
- gear and hybrid battery gauges for the G20 (not tested on a car yet)
- buttons for Spotify or whatever else plays on the same device
- metric, US and UK units
- a full-screen warning when the oil gets too hot, and a low-fuel warning
- drive time, distance, average speed and average fuel use
- an ice warning when it is 3 °C or colder outside

See every screen in the **[user guide](docs/user-guide.md)**.

| | |
|---|---|
| ![Car screen](docs/screenshots/car.webp) | ![Track screen](docs/screenshots/track.webp) |

## How it works

Car → adapter → Bluetooth LE (OBDLink CX) or Wi-Fi (MHD) → app. The app only sends read requests to the car: it does not change any settings or clear fault codes. Readings from the car stay on the device. The internet is used only for the weather, and only after you turn it on: your position is rounded to about 10 km and sent to Open-Meteo. Read more in the **[technical description](docs/technical.md)**.

## Installing

There is no ready-made install file in this repository, so you build the app yourself. You need JDK 17 and the Android SDK (API 35).

```bash
git clone https://github.com/juha-rajamaki/carconnect.git
cd carconnect/android
./gradlew assembleDebug        # on Windows: gradlew.bat assembleDebug
```

Then install `app/build/outputs/apk/debug/app-debug.apk` on your tablet or phone. You can also open the `android` folder in Android Studio.

## Status

The app has been tested in an emulator and with a virtual OBDLink CX, but **not yet in a real car**.

- The **MHD adapter** support is built from public descriptions of its protocol and tested only against a simulated adapter.
- It is not confirmed that the N54 gives oil temperature, outside temperature, fuel data and fuel pressures through standard OBD requests. A gauge shows "–" when there is no value.
- Gearbox oil temperature and cylinder timing spread are not read from the car yet. They only appear in the simulated drive.
- Temperature limits, such as the 130 °C oil warning, are provisional.

> **Safety:** mount the device so that it does not block your view, and change settings only when parked. The app does not replace the car's own instruments or warnings.

## Licences

The Chakra Petch and Rajdhani fonts are published under the SIL Open Font License ([android/licenses](android/licenses)). Weather data by [Open-Meteo.com](https://open-meteo.com/) under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). This is a hobby project with no connection to BMW or OBDLink.
