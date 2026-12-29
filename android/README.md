# North FPV 3.4

Free, offline flight on Android 8 or newer with OpenGL ES 3.0. Unzip the package and open **NorthFPV-3.4.apk** on the phone. This package uses the same application ID and signing certificate as North FPV 3.0. No timer, distance cutoff, altitude cutoff, ads, network access or in-app purchases. This is a simulator and cannot fly a real aircraft.

## Start a flight
Open **World > Freestyle** for Foundry 09, Highline, Spiral Park and Floodgate. Select Ground, the elevated pad or Precision on the Fly screen. See Guide.txt for all twelve practice lines and suggested entries. **World > Open world** contains the four original regions.

Select World to set the map, weather and six-digit seed. See Guide.txt for graphics and control profiles. Pick **FPV Acro**, **Rocket 350**, **Custom** or **Hover**, then **Start flight**. Pause opens the resume, reset and menu controls. A hard impact, hitting the water or a solid obstacle ends the current attempt.

| Environment | Suggested line |
| --- | --- |
| Alpine Lake | Follow the runway through the first two gates, bank left into the open hangars or fly beneath the viaduct over the lake. |
| Copper Narrows | Follow the river through the canyon, pass below the road bridge and climb above the mesa tops. |
| Eastport | Fly between the container stacks to the left, thread a crane on the right, then sweep over the cargo channel. |
| Glass District | Follow the avenue between the towers. Climb beside a glass facade, dive back toward the park and practice rooftop approaches. |

These are fictional, procedurally generated landscapes. The simulator keeps nearby sections in memory and builds new sections as the aircraft moves. Return to the same coordinates to see the same scenery. Haze, distance detail and the graphics preset affect visibility. Crossing the visible horizon does not end a flight. Far scenery can change detail as you approach. The center of each map contains the launch pad.

## Flight controls

- **Mode 2 touch controls** use left vertical for throttle or climb, left horizontal for yaw, right vertical for pitch or forward motion and right horizontal for roll or sideways motion. Both sticks work together.
- **Custom** opens the aircraft editor. See Custom.txt for speed, handling, paint and camera settings.
- **Rocket 350** uses assisted speed and altitude control. See Rocket-350.txt for the controls and speed test.
- **FPV Acro** starts on the ground. Throttle controls motor power and holds the last vertical touch position after release. Start near 35% and adjust carefully to lift off. Pitch and roll command rotation rates. Counter-steer to level the aircraft. The camera tilts with the airframe.
- **Hover** lifts to about 2.5 m over the pad. The left stick commands climb or descent. Center it for altitude hold. Release the right stick to brake and hold position. A physical non-spring throttle must be returned to halfway by hand. The neutral zone is approximately 45–55%. The gimbal keeps the horizon level in roll. Watch for ground rising in front of you.
- **HUD** shows the bearing and distance to launch, flight time, height above the local surface (AGL), ground speed and processed throttle. At home the direction indicator changes to a circle. The home arrow points horizontally and does not account for obstacles.
- **Settings** changes wind, graphics, sound, field of view, camera angles, Acro rates, expo, mass and peak thrust. Eco lowers rendering resolution and view distance and disables cast shadows. Medium and High use higher resolutions and nearby shadows. The throttle estimate assumes level flight at launch elevation. Changes persist locally.

## RadioMaster TX12

See TX12.txt in the archive for the complete setup with SD on CH5. Pair the BLE joystick through Android or connect a USB joystick, move both sticks and calibrate in Settings > Controls > Calibrate radio. Open Switches and use Live input to see the actual signals. Capture each switch manually. S1 and S2 have independent endpoint learning, sensitivity and direction controls. The two-state option is for toggles that the radio reports as a single button. Existing 3.0 profiles load automatically when the device identity matches. No firmware changes are included.

## Model and scope

The simulation integrates at 240 Hz. Acro and Hover use four individual motor speeds, an X-frame mixer, motor lag, rigid-body angular dynamics, mass and inertia, thrust relative to attitude, quadratic air drag, wind, altitude-dependent density, gravity, ground effect, temporary voltage sag and an approximate rotor-wake disturbance during descent. Hover adds altitude, velocity, attitude and position controllers with braking and crosswind compensation. The default Acro profile uses a 680 g quad with 40.8 N peak thrust. The stabilized profile uses 910 g and 25.2 N.

This is a physical approximation for practice. The coefficients are estimates without calibration against flight logs from a particular drone. No real aircraft firmware or manufacturer-specific autopilot is emulated. There is no battery depletion timer. Structures and vegetation use simplified collision volumes, some decorative details have no collider, and impacts do not model deformable parts. Ground collision samples the near terrain triangles. Display performance and USB mapping depend on the device.

## Build and verify

Source is included under the MIT License. See source/assets/CREDITS.txt for photography and font licenses. This release uses native Android OpenGL ES and has no WebView or external runtime dependencies.

To run the desktop tests, install JDK 17 or newer and use a Bash shell in the source directory on Linux x86-64.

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
