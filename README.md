# HomelVM — Android Emulator for Other OS

HomelVM is an experimental Android-hosted computer emulator project.

## Project direction
- Android ARM64 host.
- Custom CPU emulator developed incrementally.
- QEMU used as an independent reference implementation for differential testing.
- Long-term goal: boot Linux and experiment with Windows guests.

## Current milestone: 0.1.0
- Android application shell.
- Native C++ HomelCPU interpreter.
- Small educational 32-bit instruction set.
- Self-test: compute 19 + 23, store/load the result, and verify 42.
- GitHub Actions debug APK build.

**This milestone is not yet a Windows/Linux emulator.** It validates the project structure and the first custom CPU core.

## Architecture
- Kotlin: Android UI and lifecycle.
- C++17: CPU interpreter.
- JNI: Kotlin/native bridge.
- CMake + Android NDK: native build.
- GitHub Actions: cloud APK build.
- QEMU reference backend: planned for a later milestone.

## Build
Push to `main` or run the workflow manually:
Actions → HomelVM Android CI → Run workflow.

The workflow produces `app-debug.apk` as an artifact.

## License
Project source: MIT. Third-party components retain their own licenses.
