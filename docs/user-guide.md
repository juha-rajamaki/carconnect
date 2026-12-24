# User guide

The pictures show the simulated drive.

## 1. Connect to the car

1. Plug the OBDLink CX into the car's OBD port and turn the ignition on.
2. Open the app and press **Connect**.
3. Allow Bluetooth when Android asks. Android 10 and 11 also need the location permission and location turned on, because they cannot find Bluetooth devices without them.
4. The first time, accept the pairing request **within 5 minutes** of plugging in the adapter. If you do not see the request, swipe down from the top of the screen.
5. Press **Open gauges**.

![Engine choice](screenshots/engine.webp)
![Connection](screenshots/car.webp)

**Simulated drive** starts a demo that needs no car.

## 2. Change the car picture

Press the gear and choose a car from the list. This only changes the picture, not the gauges.

![Settings](screenshots/settings.webp)
![Red car](screenshots/car-red.webp)

## 3. Daily

Five gauges and the engine's state: cold, warming up, ready or too hot. If the connection is lost, the same bar tells you why, and the app keeps trying to reconnect.

![Daily](screenshots/daily.webp)

### Change the gauges

1. Press **Edit** and tap a gauge.
2. Choose a new gauge from the list, which shows the value the car gives right now. If that gauge is already on the screen, the two change places.
3. Press **Done**. **Reset all** in the list brings back the original gauges.

![Editing](screenshots/edit.webp)
![List of gauges](screenshots/picker.webp)

### Save your own dashboards

Press **Edit → Dashboards**.

- **Save as new** saves the gauges on screen under a new name. The old dashboard does not change.
- **Use** switches to a dashboard.
- **Edit**, **Rename** and **Delete** do what they say. Delete asks you to confirm.

![Dashboards](screenshots/dashboards.webp)

## 4. Sport

Revs, boost, speed and G-force. The 0–100 timer starts by itself when the car sets off from standstill. **Reset peaks** clears the peak values.

![Sport](screenshots/sport.webp)

## 5. Data

Every reading in one table. **Check on car** means it is not yet confirmed that the car gives the value.

![Data](screenshots/data.webp)

**Car check** collects the adapter's raw answers, which are needed to add BMW's own readings to the app. Run it with the car stopped and the ignition on, then send the result with **Share**. The report does not include the chassis number. In the simulated drive this button is **Test alert**, which lets you try the oil warning.

## 6. Oil warning

The warning fills the screen at 130 °C. It can appear again only after the oil has cooled below 120 °C. It works only if the car gives the oil temperature.

![Oil warning](screenshots/alert.webp)

## On a phone

On a phone the buttons are on the right.

![Phone](screenshots/phone.webp)

## If something does not work

| Message | What to do |
|---|---|
| No OBDLink CX found | Check that the adapter is plugged in and no other app is using it |
| Pairing failed | Unplug the adapter, plug it back in and try again within 5 minutes |
| Turn the ignition on | Turn the car's ignition on |
| A gauge shows "–" | The car does not give this value, or the connection is lost |
