# MapView Location Display Micro-app

This micro-app demonstrates the use of `LocationDisplay` with a composable `MapView`.

![Screenshot](screenshot.png)

## Usage

Enable location services on the device and allow location access for the app in Android settings. When using an emulator, set a simulated location in the emulator's **Extended controls > Location** panel.

The application displays an imagery map and attempts to start the location display automatically. Use the switch in the app bar to stop or restart location updates. The switch is on when the location display has started successfully.

Tap the three-dot overflow button in the app bar to choose a `LocationDisplayAutoPanMode`:

| Option | Behavior |
|---|---|
| Off | Shows your location without automatically moving the map. This does not stop location updates. |
| Recenter | Keeps your location centered as you move. |
| Navigation | Follows your location and rotates the map to match your direction of travel. |
| Compass Navigation | Follows your location and rotates the map to match the direction the device is facing. |

Select **Recenter** to bring your location into view if it is outside the visible map area. Move the device, or update the emulator's simulated location, to see location updates and compare the auto-pan modes.

If the location display cannot start, an error message appears below the switch. Check the app's location permission and the device's location services, then use the switch to try again. A "No location providers were selected" message means no usable location provider was found; granting permission alone may not be enough.

For more information on the composable `MapView` component and how it works, see its [Readme](../../toolkit/geoview-compose/README.md).
