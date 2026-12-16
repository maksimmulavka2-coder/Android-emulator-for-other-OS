# HOMELVM 0.2.1 GPU alpha — engineering status

## Implemented
- Android ISO/document picker.
- ARM64 guest profile and memory/CPU configuration preview.
- Existing HomelCPU educational self-test.
- Native Vulkan loader and physical-device enumeration.
- GPU name, vendor/device IDs, Vulkan API/driver version reporting.
- Preliminary checks for external-memory DMA-BUF, DRM format modifier and foreign queue family extensions.
- Android NDK linkage to the system Vulkan loader.

## Not implemented
- QEMU system emulator or JNI VM lifecycle.
- Guest Linux boot, ISO boot firmware, virtual disk or networking.
- virtio-gpu device, Venus/virglrenderer integration or guest GPU acceleration.

The Vulkan panel measures host capabilities only. Passing the preliminary extension check is not proof that Venus will work. Guest boot remains disabled until QEMU is integrated and tested.

## Graphics integration plan
1. Use the Android system Mali driver; do not replace device kernel/firmware components.
2. Probe Vulkan support and memory-sharing extensions.
3. Build compatible QEMU + virglrenderer/Venus components for Android ARM64.
4. Enable virtio-gpu Venus only after host and guest requirements pass.
5. Retain OpenGL ES and software-rendering fallbacks.

## VM integration plan
1. Package QEMU aarch64-softmmu and required third-party notices/source.
2. Add safe JNI start/stop lifecycle.
3. Boot a small ARM64 Linux kernel + initramfs.
4. Add guest display/input, virtual disk and networking.
5. Test performance, thermals and memory pressure on the target phone.
