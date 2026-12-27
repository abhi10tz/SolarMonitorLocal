# Solar Monitor

An Android app for monitoring live production from Envertech EVT1000 microinverters over local Wi-Fi. No internet connection or vendor account required.

## Use

1. Connect your phone to the inverter’s Wi-Fi network.
2. Open Solar Monitor and allow Nearby devices access if prompted.
3. Add a plant and the inverter or module serial number to view live readings.

Requires Android 13 or later and an EVT1000 with an accessible local Wi-Fi network.

## Build

```sh
./gradlew :app:assembleDebug
```

## License

GNU Affero General Public License v3.0. See [LICENSE](LICENSE).
