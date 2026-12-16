# HOMELVM — Android Virtual Computer Lab

HOMELVM is an experimental ARM64 Android-hosted virtual machine project.

## Current milestone: 0.2.1 GPU alpha

This alpha advances the Android application shell and adds:
- Android Storage Access Framework ISO/image selection.
- Persistable document read permission where supported by the provider.
- ARM64 guest profile preview and configurable memory/CPU settings.
- Existing native HomelCPU educational interpreter and self-test.
- ARM64-only Android build configuration.
- Native Vulkan loader and physical-device enumeration through the Android system driver.
- Reporting of GPU name, Vulkan API/driver version and selected external-memory extensions.

**Important:** this alpha does not boot an ISO or run Linux/Windows yet. The QEMU system-emulation engine, JNI bridge, guest display/serial console, virtual storage and networking still need to be integrated and tested. The Start Guest control is intentionally disabled rather than pretending that a VM can boot.

## Device target

- Android ARM64 host (tested build target: arm64-v8a).
- Low-memory profile: 4 GB device RAM; VM memory setting is only a configuration preview until the QEMU engine is integrated.
- No root requirement is assumed. On stock Android, hardware KVM acceleration is generally unavailable to ordinary apps, so a future QEMU backend must support software TCG.

## Architecture

- Kotlin: Android UI, document picker and lifecycle.
- C++17/JNI: current educational HomelCPU interpreter.
- Android NDK + CMake: native build.
- GitHub Actions: cloud APK build.
- QEMU ARM64 system emulation: planned integration; not included in this alpha.
- Vulkan: host capability probe is implemented. Guest GPU acceleration is not yet implemented.

## Build

Push to `main` or run the workflow manually:
Actions → HomelVM Android CI → Run workflow.

The workflow produces `app-debug.apk` as an artifact.

## Next engineering gates

1. Build and package a compatible QEMU aarch64-softmmu Android library.
2. Add a JNI entry point and verify a minimal QEMU machine starts on-device.
3. Boot a small ARM64 Linux kernel/initramfs before implementing arbitrary ISO boot.
4. Add a guest console/display, virtual disk and networking.
5. Validate virtio-gpu Venus/virglrenderer compatibility on the phone; keep OpenGL ES and software fallbacks.

## Graphics strategy\n\nHOMELVM uses the GPU driver already supplied by Android and does not replace protected Mali kernel/firmware components. Vulkan is the preferred host API; OpenGL ES and software rendering are fallbacks. The current probe checks host Vulkan support and selected Venus-related extensions, but this is not a full compatibility test. Real guest acceleration still requires QEMU, virtio-gpu, virglrenderer/Venus, memory sharing and guest kernel support.\n\n## Licensing

Project source: MIT. Third-party components retain their own licenses. QEMU is GPL-2.0; any future bundled QEMU build must include the required source, notices and license compliance.
