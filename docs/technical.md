# Technical description

Written in Kotlin with Jetpack Compose. AndroidX is the only external library it uses. Requires Android 10 (API 29) or newer.

## How the data flows

```mermaid
flowchart LR
    ECU[Engine computer] -->|CAN 500 kbit/s| CX[OBDLink CX]
    CX -->|Bluetooth LE| Link[CxLink]
    ECU -->|CAN 500 kbit/s| MHD[MHD adapter]
    MHD -->|Wi-Fi| MLink[MhdLink]
    MLink --> BReader[BmwReader]
    BReader --> VM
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
| `car/MhdLink.kt` | Wi-Fi connection to the MHD adapter |
| `car/BmwBus.kt` | BMW's message format, used with the MHD adapter |
| `car/BmwReader.kt` | What is asked from the car through the MHD adapter |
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
- **Car check** also sends three of BMW's own read requests (`300E01`, `301A01`, `303F01`), and only when the car is stopped. The B48 is not sent these.

## Engines

| Engine | Car | OBDLink CX | MHD adapter |
|---|---|---|---|
| N54 | Z4 E89 | Standard OBD | BMW's own requests |
| B48 | 3 Series G20 | Standard OBD | Not supported |

The MHD adapter talks to a G20 with another protocol than the one below, so the app refuses that choice. Both engines use the same rev scale (red from 7000) and the same oil limits, which are not confirmed for either.

## The MHD adapter

The adapter is a Wi-Fi network without internet. The app opens a TCP connection to its address (the network's gateway, normally `192.168.4.1`) on port 23 and sends BMW's own messages to the engine computer at address `12`, as a K+DCAN cable does.

- The app lists 16 values in a temporary record in the engine computer's working memory (`2C F0`) and then reads them all with one request (`21 F0`). The record is not saved in the car and disappears with the ignition.
- The codes and scales are from BMW's MSD80 description. Values that the car refuses are left out.
- If the computer refuses such records, the app falls back to the standard OBD readings above.
- **Throttle** is the accelerator pedal, **fuel level** is worked out from litres in a 55 l tank, and **average fuel use** from air mass.
- **Car check** lists each value with its code, and the raw record.

Sources: [EdiabasLib](https://github.com/uholeschak/ediabaslib), [EdiaHelper](https://github.com/Nahkasikari/EdiaHelper), [Klemme15](https://github.com/Expos-AI/Klemme15) and the [MSD80 reference](https://emdzej.github.io/ediabasx-docs-sgbd/sgbd/Kopie%20von%20msd80/). No code was copied from them.

## Principles

- **Read only.** No fault codes are cleared and nothing is programmed. With the MHD adapter, the list of wanted values is kept in the engine computer's working memory while the ignition is on.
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

The tests use simulated adapters and a simulated car, so no hardware is needed.

## Folders

- `android/`: the app
- `design/`: the original screen designs, partly out of date
- `docs/`: this documentation and the screenshots
