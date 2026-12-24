# Technical description

Written in Kotlin with Jetpack Compose. AndroidX is the only external library it uses. Requires Android 10 (API 29) or newer.

## How the data flows

```mermaid
flowchart LR
    ECU[Engine computer] -->|CAN 500 kbit/s| CX[OBDLink CX]
    CX -->|Bluetooth LE| Link[CxLink]
    Link --> Reader[CarReader]
    Sim[SimulatedDrive] --> VM[GaugeViewModel]
    Reader --> VM
    Motion[MotionSensor] --> Reader
    VM --> UI[Screens]
```

| File | What it does |
|---|---|
| `car/CxLink.kt` | Bluetooth connection, pairing and messages to the adapter |
| `car/CarReader.kt` | What is asked from the car, and how often |
| `car/Obd.kt` | Reads the answers |
| `car/MotionSensor.kt` | G-force from the device's own sensors |
| `data/Metric.kt` | All the gauges, with their scales and limits |
| `data/Dashboards.kt` | The gauges of Daily, Sport and Track, and saving and editing dashboards |
| `data/Weather.kt`, `WeatherSource.kt` | Reading and fetching the weather |
| `Music.kt` | Music buttons and the song's name |
| `data/Units.kt` | The choice of units. The app always counts in km/h, °C, bar and l/100 km, and converts only what is shown |
| `data/Trackers.kt` | Oil warning, 0–100 time, peak values and trip |
| `GaugeViewModel.kt` | Brings the data together and holds the app's state |
| `ui/` | Screens and drawn gauges |

The files are in `android/app/src/main/java/com/z4gauges/app/`.

## What is asked from the car

The app first asks which readings the car supports, and then requests only those.

| When | OBD readings (service 01) |
|---|---|
| All the time | Speed, revs, manifold pressure, throttle, load, ignition timing |
| Every 2 s | Coolant, intake air, oil, air pressure, outside temperature, fuel pressures, fuel level |
| Every 0.5 s, once fuel use has been shown | Fuel rate, or air flow to estimate it from |
| Every 5 s | Battery voltage, from the adapter |

- **Boost** = manifold pressure − air pressure. If the car does not give the air pressure, 101.3 kPa is used.
- **Average fuel use** appears after 0.5 km with fuel readings. When it is worked out from air flow, it is a rough estimate.
- **Car check** also sends three of BMW's own read requests (`300E01`, `301A01`, `303F01`), and only when the car is stopped.

## Principles

- **Read only.** No fault codes are cleared and nothing is programmed.
- **No old values.** When the car stops answering, a reading disappears instead of staying on screen.
- **The car can sleep.** After about a minute without answers, the app asks less often.
- **Car data stays on the device.** So do the car choice and dashboards. The internet is used only for the weather.

## Weather

Fetched from [Open-Meteo](https://open-meteo.com/en/docs) without an account, every 15 minutes and only while a weather gauge is on screen. Nothing is sent until the user has tapped the gauge and allowed the approximate location. Latitude and longitude are rounded to one decimal, about 10 km. The free service is for non-commercial use.

## Music

The buttons use Android's media sessions, or act like headset buttons when the app has no access to them. Android gives the song's name only to apps with notification access, so `SongAccess` is an empty notification listener. On Android 12 and newer the manifest turns off all notification types; on Android 10 and 11 the listener disconnects as soon as it is connected.

## Screen sizes

The screens are designed for 1280×800 (tablet) and 915×412 (phone) and scaled to fit the display. The layout is chosen by the shape of the screen.

## Tests

```bash
cd android
./gradlew testDebugUnitTest    # unit tests
./gradlew lintDebug            # Android's code check
```

The tests use a simulated adapter and car, so no hardware is needed.

## Folders

- `android/`: the app
- `design/`: the original screen designs, partly out of date
- `docs/`: this documentation and the screenshots
