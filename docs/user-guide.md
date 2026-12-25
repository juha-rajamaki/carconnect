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

Press the gear.

- **Choose your car** only changes the picture, not the gauges. It offers the cars that have the engine you chose last: two Z4s for the N54, and the G20 for the B48. The headlights of the red Z4 and the G20 switch on when the car page opens.
- **Adapter** chooses between the OBDLink CX and the MHD Wi-Fi adapter. The B48 works only with the CX. For the MHD, plug it in, switch the ignition on and join its Wi-Fi (the name starts with MHD) in Android's settings. If Android says the network has no internet, choose to stay connected. Close the MHD app first.
- **Units** sets speed (km/h or mph), temperature (°C or °F), pressure (bar or psi) and fuel use (l/100 km, or miles per US or UK gallon). Trip distance and wind follow the speed. With mph, the acceleration time is 0–60 mph instead of 0–100 km/h.

![Settings](screenshots/settings.webp)
![Red car](screenshots/car-red.webp)

## 3. Daily

For calm driving: engine speed with the driving speed below it, battery, weather, fuel level and music. The bar shows the engine's state: cold, warming up, ready or too hot. If the connection is lost, the same bar tells you why, and the app keeps trying to reconnect.

![Daily](screenshots/daily.webp)

The yellow arrow beside the **Daily** button goes back to the car page. On a phone it is above that button.

### Weather

Tap the weather gauge and allow the approximate location. The device needs an internet connection. Weather is updated every 15 minutes while it is on screen, and disappears if it is over an hour old. Your position is rounded to about 10 km before it is sent to [Open-Meteo.com](https://open-meteo.com/).

### Music

The buttons control Spotify or any other player on the same device, and need no permission. Start the music once in the player first.

To see the song's name, press **Show song name** and allow Z4 Gauges in the list that opens. Android calls this access to notifications. The app does not read your notifications, only what the player tells about the song.

If Android 13 or newer says the setting is restricted, open the device's **Settings → Apps → Z4 gauges**, choose **Allow restricted settings** from the menu in the corner, and try again.

### Change the gauges

This works the same way on Daily, Sport and Track. Each has its own gauges and dashboards.

1. Press the **pencil** and tap a gauge.
2. Choose a new gauge from the list, which shows the value the car gives right now. If that gauge is already on the screen, the two change places. Music and G-force do not fit in the small places at the bottom of Track, so they are not listed there.
3. Press **Done**. **Reset all** in the list brings back the original gauges.

![Editing](screenshots/edit.webp)
![List of gauges](screenshots/picker.webp)

### Save your own dashboards

Press the **pencil → Dashboards**.

- **Save as new** saves the gauges on screen under a new name. The old dashboard does not change.
- **Use** switches to a dashboard.
- **Edit**, **Rename** and **Delete** do what they say. Delete asks you to confirm.

![Dashboards](screenshots/dashboards.webp)

## 4. Sport

For brisk driving: boost, revs, engine oil, intake air and peak boost. On a tablet there is no clock or outside temperature here, so the gauges are larger.

![Sport](screenshots/sport.webp)

## 5. Track

Revs, boost, speed and G-force, with small gauges below. The 0–100 timer starts by itself when the car sets off from standstill. **Reset peaks** clears the peak values.

![Track](screenshots/track.webp)

## 6. Data

Every reading in one table. **Check on car** means it is not yet confirmed that the car gives the value.

![Data](screenshots/data.webp)

**Car check** collects the adapter's raw answers, which are needed to add BMW's own readings to the app. Run it with the car stopped and the ignition on, then send the result with **Share**. The report does not include the chassis number. In the simulated drive this button is **Test alert**, which lets you try the oil warning.

## 7. Oil warning

The warning fills the screen at 130 °C. It can appear again only after the oil has cooled below 120 °C. It works only if the car gives the oil temperature.

![Oil warning](screenshots/alert.webp)

## On a phone

On a phone the buttons are on the right. Track shows two large and three small gauges.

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
