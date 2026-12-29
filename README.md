# NorthFPV

Offline drone simulator for FPV freestyle, racing and stabilized flight.

## Current source

[Android 3.4](android/source/) · [Signed Android build](builds/) · [Android guide](android/README.md)

[Windows 3.3](windows/) · [Windows launcher](windows/launcher.go)

[Linux 3.3](linux/usr/lib/northfpv/) · [Linux launcher](linux/usr/bin/northfpv)

## Release history

These commits reconstruct the available release snapshots in order. Commit dates record the import. The earliest recovered version is 1.0. Desktop versions carry forward until the next desktop release.

| Version | Android | Windows | Linux | Changes |
| --- | --- | --- | --- | --- |
| v3.4 | 3.4 | 3.3 | 3.3 | Android edge-to-edge menus |
| v3.3 | 3.3 | 3.3 | 3.3 | Radio profiles and channel validation |
| v3.2 | 3.2 | 3.2 | 3.2 | Settings categories and menu feedback |
| v3.1 | 3.1 | 3.1 | 3.1 | Freestyle maps and launch pads |
| v3.0 | 3.0 | 3.0 | 3.0 | Rust map generation and weather |
| v2.0 | 2.0 | 2.0 | 2.0 | Cross-platform simulator update |
| v1.5 | 1.5 | 1.5 | 1.5 | Custom aircraft and Linux support |
| v1.4.2 | 1.4.2 | 1.4 | — | Android radio patch |
| v1.4.1 | 1.4.1 | 1.4 | — | Android patch |
| v1.4 | 1.4 | 1.4 | — | Rocket 350 |
| v1.3 | 1.3 | 1.3 | — | Windows support and TX12 controls |
| v1.2 | 1.2 | — | — | Android maps and native flight |
| v1.1 | 1.1 | — | — | Android and web source |
| v1.0 | 1.0 | — | — | First archived release and browser build |

Select a release branch under `release/vX.Y` to inspect a previous release. To compare two releases locally, run `git diff origin/release/v1.0 HEAD -- android/source/src`. For versions 2.0 onward, run `python3 builds/restore.py` to assemble the APK from its numbered parts and verify its SHA-256 checksum. Earlier versions include a single APK. The [standalone web build](web/NorthFPV-1.0.html) is preserved from 1.0.

## Development

See the platform directories for source, assets, build scripts, tests and licenses. Run Android checks from android/source with `bash test.sh` where available. Desktop source snapshots omit generated classes, executable launchers and bundled Java runtimes. Distribution instructions in the original guides refer to packaged builds. Use your own local signing configuration for Android.
