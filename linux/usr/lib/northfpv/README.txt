NORTH FPV 3.3   /   LINUX x86-64

Run northfpv from your application menu or terminal. The AppImage includes
Java 21. If FUSE is unavailable, launch with --appimage-extract-and-run.
Portable archives use ./usr/bin/northfpv. Keep the entire folder together.
System packages and the portable archive use Java 17 or newer.

Use an OpenGL 3.3 driver, fontconfig and an X11 or XWayland session.
Pair the TX12 as a BLE joystick or use a USB data cable in joystick mode.
Read Guide.txt for new features. Open Settings > Controls > Radio & switches, check the device name and calibrate. Linux device numbering
may differ from Android. See TX12.txt, Rocket-350.txt and Custom.txt.
World > Freestyle opens the new sites. See Guide.txt for the 12 launch routes.

Keyboard defaults    V cycles weather
 W / S        Raise / lower throttle. Hold left Shift for fine adjustments.
              In Hover, release both to hold altitude.
 A / D        Yaw
 Arrow keys   Pitch and roll. In Hover these command horizontal movement.
 B            Toggle arm with throttle low in Acro or centered in Hover
 C            Toggle FPV and chase camera. See Rocket-350.txt for the flight guide.
 M            Switch mode. Match throttle before changing modes.
 Page up/down Tilt camera
 H            Toggle flight instruments
 Space        Pause / resume
 R            Reset flight
 F11          Full screen / window
 Esc          Pause, back or exit from menu
 Enter        Start from menu or capture during setup

Use Settings > Controls > Next device to cycle connected joysticks. Calibration and
bindings are saved locally for a device GUID. Linux and Android keep their
own settings. A controller disconnect returns an active radio flight to menu.

Java sources and build.sh are included. To recompile, copy this folder into a
writable directory and run bash build.sh with a JDK 17 or newer.
Third-party licenses accompany the application. AppImage runtime and JRE
sources are available at https://github.com/AppImage/type2-runtime and
https://github.com/adoptium/temurin21-binaries/releases/tag/jdk-21.0.13.1%2B2
https://github.com/openjdk/jdk21u
