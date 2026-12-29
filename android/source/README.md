# North FPV 1.2

Free, offline flight on Android 8 or newer with OpenGL ES 3.0. Unzip the package and open **NorthFPV-1.2.apk** on the phone. This package uses the same application ID and signing certificate as North FPV 1.1. No timer, distance cutoff, altitude cutoff, ads, network access or in-app purchases. This is a simulator and cannot fly a real aircraft.

## Start a flight

Use the arrows in the lower right to switch environments. Pick **FPV Acro** or **Hover**, then **Start flight**. Pause opens the resume, reset and menu controls. A hard impact, hitting the water or a solid obstacle ends the current attempt.

| Environment | Suggested line |
| --- | --- |
| Alpine Lake | Follow the runway through the first two gates, bank left into the open hangars or fly beneath the viaduct over the lake. |
| Copper Narrows | Follow the river through the canyon, pass below the road bridge and climb above the mesa tops. |
| Eastport | Fly between the container stacks to the left, thread a crane on the right, then sweep over the cargo channel. |
| Glass District | Follow the avenue between the towers. Climb beside a glass facade, dive back toward the park and practice rooftop approaches. |

These are fictional, procedurally generated landscapes. The simulator keeps nearby sections in memory and builds new sections as the aircraft moves. Return to the same coordinates to see the same scenery. Haze, distance detail and the graphics preset affect visibility. Crossing the visible horizon does not end a flight. Far scenery can change detail as you approach. The center of each map contains the launch pad.

## Flight controls

- **Mode 2 touch controls** use left vertical for throttle or climb, left horizontal for yaw, right vertical for pitch or forward motion and right horizontal for roll or sideways motion. Both sticks work together.
- **FPV Acro** starts on the ground. Throttle controls motor power and holds the last vertical touch position after release. Start near 35% and adjust carefully to lift off. Pitch and roll command rotation rates. Counter-steer to level the aircraft. The camera tilts with the airframe.
- **Hover** lifts to about 2.5 m over the pad. The left stick commands climb or descent. Center it for altitude hold. Release the right stick to brake and hold position. A physical non-spring throttle must be returned to halfway by hand. The neutral zone is approximately 45–55%. The gimbal keeps the horizon level in roll. Watch for ground rising in front of you.
- **HUD** shows the bearing and distance to launch, flight time, height above the local surface (AGL), total speed and actual throttle stick position. At home the direction indicator changes to a circle. The home arrow points horizontally and does not account for obstacles.
- **Tuning** changes wind, graphics, sound, field of view, camera angles, Acro rates, expo, mass and peak thrust. Eco lowers rendering resolution and view distance and disables cast shadows. Medium and High use higher resolutions and nearby shadows. The throttle estimate assumes level flight at launch elevation. Changes persist locally.

## RadioMaster TX12

1. Use a dedicated simulator model. Set up four independent stick channels. Connect the radio's USB data port to a phone supporting USB host mode with a data cable and an OTG adapter if needed. Select USB Joystick (HID) on the transmitter.
2. Move both sticks, then open **Radio** or **Set up TX12**. Tap **Calibrate** once Android reports four or more joystick axes.
3. Center both sticks by hand, including the throttle. Tap **Capture**. Hold each requested endpoint while tapping Capture, leaving every other control centered. The app learns channel order, reversal and endpoints.
4. Calibration activates the radio. Open the TX12 panel to check the meters. Throttle should read 0% at bottom, 50% at center and 100% at top. Yaw right, pitch forward and roll right should read positive. Choose **Use radio** or **Use touch**.
5. At launch and after reset, lower the throttle for Acro or center it for Hover. If manual arming is configured, trigger Arm after setting the throttle.

Stick and switch data are saved by the name and vendor/product IDs reported to Android. Two controllers with identical identifiers share a profile. Recalibrate after changing mixer or USB layout. Previous native 1.1 switch bindings use the same profile keys. Recalibrate the sticks once on first use of 1.2. Disconnecting the active radio returns to the menu.

### Four toggles and two push switches

The 14 action slots cover three positions each on four switches and one press each on two buttons. Use independent signals. In the classic joystick layout this example is a starting point. Use the model Mixes page with a single source per channel and 100% weight.

| TX12 control | Example output | Capture order |
| --- | --- | --- |
| SB | CH5 | Up, middle, down |
| SC | CH6 | Up, middle, down |
| SE | CH7 | Up, middle, down |
| SF | CH8 | Up, middle, down |
| SA | CH9 | Released, pressed |
| SD | CH10 | Released, pressed |

Actual Android signals depend on the phone, adapter, radio firmware and joystick layout. Use a three-value axis or distinct gamepad button states for each toggle. A single binary button cannot convey all three positions. If positions cannot be distinguished, check the channel monitor and USB mapping. See the [EdgeTX joystick manual](https://manual.edgetx.org/color-radios/model-settings/model-setup/usb-joystick).

1. Calibrate the sticks, open **Switches**, then tap **Learn** next to a switch. Move only that switch. Capture its positions in the displayed order. Tap an input name to relearn or clear it. Stick channels and duplicate sources are rejected.
2. Tap Up, Middle, Down or Press to assign an action. Choose None to clear one. All changes save immediately. Move your switches in the editor to check the highlighted positions. The editor does not execute actions.
3. Tap **Done**, select the radio, and start a flight. Move a switch to trigger its action. Toggle positions must settle for 75 ms. Passing through Middle quickly skips that action. Each push fires once until released.

| Example | Up | Middle | Down |
| --- | --- | --- | --- |
| SB | Disarm | None | Arm |
| SC | FPV Acro | None | Hover |
| SE | Slow rates | Normal rates | Fast rates |
| SF | Tilt up 5° | Reset tilt | Tilt down 5° |

Try SA for Pause / resume and SD for Reset flight. Other actions include Arm / disarm, separate Pause and Resume, Show / hide HUD and Exit to menu. Mapping Arm or Arm / disarm to a learned control enables manual arming. Disarm cuts simulated motor power. A mode change keeps attitude, position and velocity. Match the throttle to the new mode. Rates use 58%, 100% and 128% of normal response. Tilt and rate adjustments made with a switch reset on a new flight.

## Model and scope

The simulation integrates at 240 Hz. It uses four individual motor speeds, an X-frame mixer, motor lag, rigid-body angular dynamics, mass and inertia, thrust relative to attitude, quadratic air drag, wind, altitude-dependent density, gravity, ground effect, temporary voltage sag and an approximate rotor-wake disturbance during descent. Hover adds altitude, velocity, attitude and position controllers with braking and crosswind compensation. The default Acro profile uses a 680 g quad with 40.8 N peak thrust. The stabilized profile uses 910 g and 25.2 N.

This is a physical approximation for practice. The coefficients are estimates without calibration against flight logs from a particular drone. No real aircraft firmware or manufacturer-specific autopilot is emulated. There is no battery depletion timer. Structures and vegetation use simplified collision volumes, some decorative details have no collider, and impacts do not model deformable parts. Ground collision samples the near terrain triangles. Display performance and USB mapping depend on the device.

## Build and verify

Source is included under the MIT License. See assets/CREDITS.txt for photography and font licenses. This release uses native Android OpenGL ES and has no WebView or external runtime dependencies.

To run the desktop tests, install JDK 17 or newer and use a Bash shell in this directory.

```sh
bash test.sh
```

Tests exercise 14 assignments, controller signal conflicts, motor-off acceleration, flips, throttle response, wind, braking, long flights on every landscape, a low-altitude urban flight, mesh consistency and obstacle contacts.

For Android builds install Android SDK platform 35 and Build Tools 35.0.0, JDK 17+, Bash and zip. Set ANDROID_HOME to your SDK and BUILD_PASSWORD to a private local keystore password of at least six characters.

```sh
export ANDROID_HOME="$HOME/Android/Sdk"
read -rsp "Local keystore password " BUILD_PASSWORD
export BUILD_PASSWORD
bash build.sh
```

The script creates a local keystore under ~/.northfpv on the first build. Override SIGNING_KEY, BUILD_TOOLS or ANDROID_JAR to use other local paths. Set ECJ to an Eclipse compiler JAR to use it instead of javac. The distributed signing key is excluded. A locally signed build has a different identity, so use a separate test device or uninstall the distributed app first if you intend to replace it. Uninstallation clears local settings.
