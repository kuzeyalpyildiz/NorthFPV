# North FPV 1.0

A free, offline Android flight simulator. The Alpine Lake map includes a runway, gates, hangars, a pier and a viaduct. Free flight is untimed. There are no ads, accounts, network calls, paid unlocks or real drone controls.

## Two fields

**Alpine Lake** is the full 3D scene and flight model described below. It needs hardware-accelerated WebGL. The full scene was tested in desktop Chromium. The Android 13 software emulator used for testing experienced WebView renderer crashes, so the app includes an independent native fallback. The full scene has not been verified on physical Android hardware.

**Lite practice field** is available from the loading screen and flight settings. It opens automatically if the WebView renderer process exits. Both modes were flight-tested on this field in the Android 13 emulator. Lite uses a native Canvas projection, a flat runway with six gates, simplified dynamics, touch sticks and USB calibration. Only the gates and the ground have collision checks. Lite uses fixed settings, no audio and a 450 m radius. The speed readout in Lite is horizontal speed. Use Menu to leave a flight. The previous field choice is remembered. Choose Alpine Lake on the Lite menu to switch back.

Lite calibration is separate and lasts only for the session. Move both sticks and tap Calibrate radio. Capture center and all endpoints as described below. Radio is selected immediately after the last capture. The Lite menu displays throttle percentage. Tap Use touch to disconnect the radio controls.

The optional browser copy runs the full Alpine Lake scene without Android WebView. Open the HTML in a WebGL-capable browser in landscape. Controller support there depends on the browser Gamepad API. Run python3 browser_copy.py to rebuild this standalone HTML file from source.

## Get flying

Install the included release APK separately on a phone running Android 8 or later with hardware-accelerated WebGL and an up-to-date Android System WebView. Turn the phone sideways. Try Hover first to learn the two sticks. Use the gear button for camera tilt, wind, sound, field of view and graphics. If frame times are uneven, choose Performance, then reopen the app for the lowest GPU load.

- **FPV Acro** starts on the pad. Throttle sets motor power directly. The left touch stick keeps its vertical position when released. Ease up to about 35% with the default quad and adjust in small increments. The other axes command rotation rates. To level after pitching forward, briefly command the opposite direction. The camera is rigidly attached to the frame.
- **Hover** takes off to about 2.5 m above the pad. Use left stick up or down for climb or descent. Center it to hold altitude. The right stick commands horizontal motion. Release it to brake and hold position. The camera stays level in roll and you can change its pitch in settings. With a physical non-spring throttle, put the stick back at halfway by hand. The center dead zone covers about 45–55%.
- **Touch Mode 2** uses left vertical for throttle or climb, left horizontal for yaw, right vertical for pitch or forward motion, and right horizontal for roll or sideways motion. Both touch sticks can be used simultaneously.
- **HUD** shows heading, a green arrow toward the launch pad when more than 6 m away, distance home, elapsed time, height above the terrain or water, and 3D speed. THR is Acro throttle. LIFT is the signed climb command in Hover. The loop arrow resets instantly. Pause to change settings or go back to the airfield.
- The simulation area ends at a 565 m radius from the field center and 330 m above runway elevation. A message warns you near the boundary. Use the home arrow to turn back. Hard landings, obstacle strikes and water contact end a flight. Tap Fly again to reset.

## Using a RadioMaster TX12 or another USB joystick

1. Power on the transmitter with a simulator model that outputs four independent stick channels. Use the radio's USB data port, a USB data cable and a phone with USB host support. Use an OTG adapter if needed. Select USB Joystick (HID) on the transmitter. The app does not connect to an actual aircraft.
2. Move both sticks, tap the controller button at the top of the home screen and select Calibrate sticks. The calibration option appears after Android reports at least four joystick axes.
3. Center **both** sticks by hand, including the throttle. Tap Capture. Follow the eight endpoint prompts. For each step, keep all other axes centered, hold the requested endpoint and tap Capture. This learns channel assignments, reversal and endpoints. Keep switches unchanged during calibration.
4. Check the meters. Throttle should read 0% at bottom, 50% halfway, 100% at top and stay wherever you leave it. Check yaw right, pitch forward and roll right read positive. Tap Use radio. The profile is saved locally by device name and vendor/product ID.
5. Start with throttle fully down for Acro or at halfway for Hover. If the radio is unplugged in flight, the app pauses. Reconnect and move the sticks, or return to the airfield and select touch.

If no axes appear, check the data cable, USB host capability, the transmitter's joystick model and the phone's input-device recognition. Android has to expose the radio as a joystick. The app reads Android joystick events and does not include custom HID drivers. No particular TX12 firmware or phone combination is guaranteed.

## Simulation model

The physics loop uses a fixed 1/240 s integration step in SI units, independent of rendering. The X quad uses quaternion attitude, diagonal body inertia, body rate control with torque mixing, four lagged motor speeds and squared-speed thrust. Forces include gravity, per-axis drag, rotor damping, an optional crosswind and a small ground effect. The default Acro model weighs 680 g with 40.8 N total peak thrust. Settings allow changing both. Hover uses cascaded position, velocity and attitude control with a stabilized camera. The scene and motor sounds are generated on the device.

This is a training approximation. It has no measured motor/propeller curves, detailed propwash, battery discharge, camera-link delay, obstacle avoidance or GPS errors. The hover controller uses simulated position directly. Collisions use simple volumes and terrain samples. No specific aircraft, flight controller or manufacturer's firmware is reproduced. The app has not been tuned against real flight logs.

## Build from source

Use Bash, Java 17+ with keytool and javac, Android SDK Platform 35, Build Tools 35.0.0, and zip. No Gradle dependencies are needed. On Linux or macOS run from this folder.

```sh
export ANDROID_HOME="$HOME/Android/Sdk"
read -r -s -p "Local signing password (at least 6 characters) " BUILD_PASSWORD
export BUILD_PASSWORD
./build.sh
unset BUILD_PASSWORD
```

Keep the generated signing key at ~/.northfpv/build.jks and its password private. You can choose another key path with SIGNING_KEY. Your local key differs from the packaged release key. To install your own build over the same package ID, first remove any differently signed installation. Removing the app clears settings and calibration. Set ECJ to an Eclipse compiler jar to use ECJ instead of javac. ANDROID_JAR and BUILD_TOOLS override SDK paths.

## Tests and layout

- Run `node tests/flight.cjs` for flight dynamics checks.
- With Python Playwright and Chromium installed, run `python tests/ui.py` for automated touch and synthetic controller tests. Set CHROME to a specific Chromium executable if needed. These tests do not exercise a real transmitter.
- The Android Activity under src forwards joystick axes and handles immersive landscape mode, pause, disconnection and back navigation. Its WebView loads assets/index.html from the APK.
- assets/flight.js contains dynamics. world.js and model.js build geometry. controls.js maps sticks. app.js drives the UI and render loop. For a desktop preview open assets/index.html in a modern WebGL browser.
- The bundled Three.js 0.160.1 library is MIT licensed. Inter and Barlow Condensed use the SIL Open Font License. Their licenses are under assets. Original source is provided under the MIT license in LICENSE.
