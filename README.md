# NorthFPV

Offline drone simulator for FPV freestyle, racing and stabilized flight.

## Current source

[Android 1.5](android/source/) · [Signed Android build](builds/) · [Android guide](android/README.md)

[Windows 1.5](windows/) · [Windows launcher](windows/launcher.go)

[Linux 1.5](linux/usr/lib/northfpv/) · [Linux launcher](linux/usr/bin/northfpv)

## Release history

These commits reconstruct the available release snapshots in order. Commit dates record the import. The earliest recovered version is 1.0. Desktop versions carry forward until the next desktop release.

| Tag | Android | Windows | Linux | Changes |
| --- | --- | --- | --- | --- |
| v1.5 | 1.5 | 1.5 | 1.5 | Custom aircraft and Linux support |
| v1.4.2 | 1.4.2 | 1.4 | — | Android radio patch |
| v1.4.1 | 1.4.1 | 1.4 | — | Android patch |
| v1.4 | 1.4 | 1.4 | — | Rocket 350 |
| v1.3 | 1.3 | 1.3 | — | Windows support and TX12 controls |
| v1.2 | 1.2 | — | — | Android maps and native flight |
| v1.1 | 1.1 | — | — | Android and web source |
| v1.0 | 1.0 | — | — | First archived release and browser build |

Select a tag to inspect a previous release. To compare two releases locally, run `git diff v1.0 HEAD -- android/source/src`. Each snapshot includes its Android APK and checksum. The [standalone web build](web/NorthFPV-1.0.html) is preserved from 1.0.

## Development

See the platform directories for source, assets, build scripts, tests and licenses. Run Android checks from android/source with `bash test.sh` where available. Desktop source snapshots omit generated classes, executable launchers and bundled Java runtimes. Distribution instructions in the original guides refer to packaged builds. Use your own local signing configuration for Android.
