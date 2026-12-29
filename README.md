# NorthFPV

Offline drone simulator for FPV freestyle, racing and stabilized flight.

## Current source

[Android 3.4](android/source/) · [Android APK parts](builds/) · [Android guide](android/README.md)

[Windows 3.3](windows/) · [Windows launcher](windows/launcher.go)

[Linux 3.3](linux/usr/lib/northfpv/) · [Linux launcher](linux/usr/bin/northfpv)

## Release history

[GitHub Releases](../../releases) · [Build notes](release-notes/)

These commits reconstruct the available release snapshots in order. Commit dates record the import. The earliest recovered version is 1.0. Desktop versions carry forward until the next desktop release.

| Version | Android | Windows | Linux | Changes |
| --- | --- | --- | --- | --- |
| [v3.4](https://github.com/kuzeyalpyildiz/NorthFPV/tree/3377a8f2b9655c8d12e5ffa42056b14fc1dae061) · [Notes](release-notes/v3.4.md) | 3.4 | 3.3 | 3.3 | Android edge-to-edge menus |
| [v3.3](https://github.com/kuzeyalpyildiz/NorthFPV/tree/b8ac6b3c68d57d52aeab31504dbe0effbce1f6b7) · [Notes](release-notes/v3.3.md) | 3.3 | 3.3 | 3.3 | Radio profiles and channel validation |
| [v3.2](https://github.com/kuzeyalpyildiz/NorthFPV/tree/5e7a94681468cfa97cd0355e2ed0a837fc67d5db) · [Notes](release-notes/v3.2.md) | 3.2 | 3.2 | 3.2 | Settings categories and menu feedback |
| [v3.1](https://github.com/kuzeyalpyildiz/NorthFPV/tree/51a64a075aa3c5d9fc5b4466890f5d86da047377) · [Notes](release-notes/v3.1.md) | 3.1 | 3.1 | 3.1 | Freestyle maps and launch pads |
| [v3.0](https://github.com/kuzeyalpyildiz/NorthFPV/tree/aac1513b978d91eb20a48788344a1bba3a993052) · [Notes](release-notes/v3.0.md) | 3.0 | 3.0 | 3.0 | Rust map generation and weather |
| [v2.0](https://github.com/kuzeyalpyildiz/NorthFPV/tree/b46e3c15b56735691d8415be4d04afbff3413545) · [Notes](release-notes/v2.0.md) | 2.0 | 2.0 | 2.0 | Cross-platform simulator update |
| [v1.5](https://github.com/kuzeyalpyildiz/NorthFPV/tree/84ca6eee6a73d0ab378f1fd48634770def1c6765) · [Notes](release-notes/v1.5.md) | 1.5 | 1.5 | 1.5 | Custom aircraft and Linux support |
| [v1.4.2](https://github.com/kuzeyalpyildiz/NorthFPV/tree/fd602548b2d84da3943dcbf241bf4a6d5a4c4dc1) · [Notes](release-notes/v1.4.2.md) | 1.4.2 | 1.4 | — | Android radio patch |
| [v1.4.1](https://github.com/kuzeyalpyildiz/NorthFPV/tree/ce300da91db1cb846d24daa4fe255dd1acb320c5) · [Notes](release-notes/v1.4.1.md) | 1.4.1 | 1.4 | — | Android patch |
| [v1.4](https://github.com/kuzeyalpyildiz/NorthFPV/tree/4611dad56109a18dfadc9d4c212470ac8e04cd2c) · [Notes](release-notes/v1.4.md) | 1.4 | 1.4 | — | Rocket 350 |
| [v1.3](https://github.com/kuzeyalpyildiz/NorthFPV/tree/8929a4896175eb49e0c1201f3dabe23702e28b94) · [Notes](release-notes/v1.3.md) | 1.3 | 1.3 | — | Windows support and TX12 controls |
| [v1.2](https://github.com/kuzeyalpyildiz/NorthFPV/tree/65cab26592484714f1823fe02a2c167f27dcf8a4) · [Notes](release-notes/v1.2.md) | 1.2 | — | — | Android maps and native flight |
| [v1.1](https://github.com/kuzeyalpyildiz/NorthFPV/tree/8a2737c2e92645072529138dab865f168aa60f79) · [Notes](release-notes/v1.1.md) | 1.1 | — | — | Android and web source |
| [v1.0](https://github.com/kuzeyalpyildiz/NorthFPV/tree/cf2eee7807446e9ee6c9698812fe093bf85c2607) · [Notes](release-notes/v1.0.md) | 1.0 | — | — | First archived release and browser build |

Select a version above to browse its exact source. For versions 2.0 onward, run `python3 builds/restore.py` to assemble the APK from its numbered parts and verify its SHA-256 checksum. Earlier versions include a single APK. The [standalone web build](web/NorthFPV-1.0.html) is preserved from 1.0.

## Development

See the platform directories for source, assets, build scripts, tests and licenses. Run Android checks from android/source with `bash test.sh` where available. Desktop source snapshots omit generated classes, executable launchers and bundled Java runtimes. Distribution instructions in the original guides refer to packaged builds. Use your own local signing configuration for Android.
