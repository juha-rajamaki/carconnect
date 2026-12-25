# User guide

The pictures show the simulated drive.

## 1. Connect to the car

1. Plug the OBDLink CX into the car's OBD port and turn the ignition on.
2. Open the app and press **Connect** under your engine: N54 for the Z4, B48 for the 3 Series G20.
3. Allow Bluetooth when Android asks. Android 10 and 11 also need the location permission and location turned on, because they cannot find Bluetooth devices without them.
4. The first time, accept the pairing request **within 5 minutes** of plugging in the adapter. If you do not see the request, swipe down from the top of the screen.
5. Press **Open gauges**.

![Engine choice](screenshots/engine.webp)
![Connection](screenshots/car.webp)

**Simulated drive** starts a demo that needs no car.

## 2. Settings

Press the gear. The settings are on five tabs.

- **Gauges** shows the grid of Daily, Sport and Track. Tap one to edit it. See [Change the gauges](#change-the-gauges).
- **Theme** changes the background and all the colours of the app at once: **Race** (the original), **Orange**, **Green**, **Red**, **Purple**, **Black and white**, **Forged carbon** (blue) and **Rainbow**. In Rainbow the scales have all the colours and the background slowly changes colour. Warnings are red, or yellow in the Red theme, and the full-screen oil warning looks the same in every theme.
- **Car** has your own text for the gauge pages and the picture of your car, which does not change the gauges. It offers the cars that have the engine you chose last: two Z4s for the N54, and the G20 for the B48. The headlights of the red Z4 and the G20 switch on when the car page opens.
- **Adapter** chooses between the OBDLink CX and the MHD Wi-Fi adapter. The B48 works only with the CX. For the MHD, plug it in, switch the ignition on and join its Wi-Fi (the name starts with MHD) in Android's settings. If Android says the network has no internet, choose to stay connected. Close the MHD app first.
- **Units** sets speed (km/h or mph), temperature (°C or °F), pressure (bar or psi) and fuel use (l/100 km, or miles per US or UK gallon). Trip distance and wind follow the speed. With mph, the acceleration time is 0–60 mph instead of 0–100 km/h.

![Settings](screenshots/settings.webp)

![Themes](screenshots/themes.webp)
![Red car](screenshots/car-red.webp)

## 3. Daily

For calm driving: revs with the driving speed below them, battery, fuel and hybrid battery in one gauge, boost and music. On a Z4 the hybrid battery shows "–", so you may want to choose **Fuel level** there instead. The foot of the big gauge shows the engine's state: cold, warming up, ready, low on fuel or too hot. If the connection is lost, it tells you why, and the app keeps trying to reconnect.

![Daily](screenshots/daily.webp)

The arrow beside the **Daily** button goes back to the car page. On a phone it is above that button.

### Weather

Tap the weather gauge and allow the approximate location. The device needs an internet connection. Weather is updated every 15 minutes while it is on screen, and disappears if it is over an hour old. Your position is rounded to about 10 km before it is sent to [Open-Meteo.com](https://open-meteo.com/).

### Your own text

You can have a text of your own, at most 16 characters, on all the gauge pages. Write it on the **Car** tab of the settings, or leave it empty for no text. It is above the music buttons when they are in a tile, and otherwise at the top of the page. If the connection has a problem, the message about it can take the place of the text.

### Music

The buttons control Spotify or any other player on the same device, and need no permission. Start the music once in the player first. Beside a big gauge, the tile above or below the music gets the space that the buttons do not need.

### Change the gauges

This works the same way on Daily, Sport and Track. Each has its own grid, gauges and dashboards. You do not need to be connected to the car.

1. Press the gear on the first page or the car page, and tap the page on the **Gauges** tab.
2. Press **Grid** to choose where the gauges are. Your gauges move to the new grid.
3. Tap a gauge and choose a new gauge from the list, which shows the value the car gives right now. The sign and the word under each name tell how the gauge looks in that place: for example **Dial**, **Number** or **Number and bar**. Choose **Digital** for numbers or **Analog** for a round scale at the top of the list before you tap the gauge. The smallest places always show numbers, and music, weather, G-force, gear, driving mode and the car have only one look. If the gauge you choose is already on the screen, the two change places. Dials beside the big gauge are attached to it. Music, G-force and Fuel and battery do not fit in the smallest places, so they are not listed there.
4. Press **Done**. **Reset all** in the list brings back the original grid and gauges.

![Editing](screenshots/edit.webp)
![List of gauges](screenshots/picker.webp)
![Grids](screenshots/grids.webp)

| Grid | Places |
|---|---|
| **Centre dial** | A big gauge in the middle and four tiles. The original of Daily |
| **Five dials** | A big gauge in the middle and two small ones on both sides |
| **Four dials** | Four large gauges, up and down by turns |
| **Six dials** | Six gauges in two rows |
| **Rev bar and six** | Rev bar and six gauges below it. The original of Track |
| **Rev bar** | Rev bar, two gauges, a large number and five small ones |
| **Triple gauge** | A big gauge with a smaller one attached on both sides |
| **Triple and four** | The same with four small places below. The original of Sport |
| **Triple + 4 dials**, **Triple + 3 dials** | A triple gauge with four or three small dials below |
| **Side dial** | A big gauge on the left and four tiles |
| **Dial and six** | A big gauge in the middle and six tiles |
| **Twin dials** | Two gauges and four small places |
| **Three dials** | Three gauges and four tiles |
| **Six tiles**, **Eight tiles** | Tiles only |

### Gear, driving mode and hybrid battery

These gauges work with the 3 Series G20 and the OBDLink CX. They have not been tested on a car yet.

- **Gear** shows P, R, N and all eight gears, with the one in use highlighted. The letter in the corner is A when the gearbox changes gear by itself (D and S) and M when you do.
- **Gear mode** shows only Auto or Manual.
- **Drive mode** shows the mode chosen with the buttons in the car: Sport, Hybrid, Electric, Comfort, Eco Pro or Adaptive, with the one in use highlighted. A version of a mode, such as Individual, and Battery Control are named at the top. The app only shows the mode and cannot change it.
- **Hybrid battery** shows the charge of the 330e's drive battery, drawn as a battery that fills up. Other models show "–".
- **Fuel and battery** shows both in one gauge: the fuel rises on the left side and the hybrid battery on the right.

### Car

**Car** shows a picture of the car chosen on the **Car** tab of the settings. It shows the front of the car in the same frame as the dials, and the whole car in the smallest places. The headlights of the red Z4 and the G20 switch on when the page opens. It fits in every place of every grid.

### Save your own dashboards

Start editing a page and press **Dashboards**.

- **Save as new** saves the gauges on screen under a new name. The old dashboard does not change.
- **Use** switches to a dashboard.
- **Edit**, **Rename** and **Delete** do what they say. Delete asks you to confirm.

![Dashboards](screenshots/dashboards.webp)

## 4. Sport

For brisk driving: revs with the driving speed below them, speed and boost on the sides, and battery, fuel level, gear and engine oil below. The gear is shown only for the G20. On a tablet there is no clock or outside temperature here, so the gauges are larger.

![Sport](screenshots/sport.webp)

## 5. Track

The revs in a bar on top, and below it boost, speed, G-force, engine oil, coolant and the 0–100 time. The 0–100 timer starts by itself when the car sets off from standstill. **Reset peaks**, on a tablet, clears the peak values, which have their own gauges.

![Track](screenshots/track.webp)

## 6. Data

Every reading in one table. **Check on car** means it is not yet confirmed that the car gives the value.

![Data](screenshots/data.webp)

**Car check** collects the adapter's raw answers, which are needed to add BMW's own readings to the app. Run it with the car stopped and the ignition on, then send the result with **Share**. The report does not include the chassis number. In the simulated drive this button is **Test alert**, which lets you try the oil warning.

## 7. Oil warning

The warning fills the screen at 130 °C. It can appear again only after the oil has cooled below 120 °C. It works only if the car gives the oil temperature.

![Oil warning](screenshots/alert.webp)

## 8. Low fuel

A red bar (yellow in the Red theme) tells you when the fuel is low, on any page with gauges. Tap it to close it. It comes back only after you have filled up, or when you connect again. The limit is 25 % for the G20 and 15 % for the Z4. The fuel gauge runs from E to F and turns the same colour below the same limit.

## On a phone

On a phone the buttons are on the right. The **Rev bar** grid shows two large and three small gauges.

![Phone](screenshots/phone.webp)

## If something does not work

| Message | What to do |
|---|---|
| No OBDLink CX found | Check that the adapter is plugged in and no other app is using it |
| Pairing failed | Unplug the adapter, plug it back in and try again within 5 minutes |
| Turn the ignition on | Turn the car's ignition on |
| No location found | Turn location on in the device's settings, then tap the weather |
| No internet | The weather needs a connection. The app tries again every minute |
| Music buttons do nothing | Start the music once in the player |
| A gauge shows "–" | The car does not give this value, or the connection is lost |
