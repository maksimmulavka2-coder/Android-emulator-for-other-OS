# HOMELVM 0.2.0-alpha engineering status

## Implemented in this alpha
- Android document picker for ISO/image files.
- Read access persisted when the selected document provider supports it.
- VM configuration preview: ARM64 guest, 256–1536 MB memory selector, 1–4 virtual CPU selector.
- Existing HomelCPU self-test retained.
- App version advanced to 0.2.0-alpha.

## Not implemented
- QEMU system emulator library.
- QEMU JNI bridge and machine lifecycle.
- Guest kernel/initramfs boot.
- ISO boot firmware/UEFI.
- Virtual disk backend.
- Guest display, input, audio or networking.
- Vulkan guest graphics acceleration.

The UI deliberately disables guest boot until the real engine is packaged and verified. Selecting an ISO currently records a document URI for a future engine; it does not execute or boot that file.

## Integration order
1. Produce a reproducible Android ARM64 QEMU system-emulation build with its complete dependency and license notices.
2. Add a minimal JNI wrapper with safe start/stop lifecycle.
3. Boot a known-good ARM64 Linux kernel + initramfs on the QEMU virt machine.
4. Add persistent virtual disk and networking.
5. Implement guest display/input.
6. Evaluate Vulkan/virtio-gpu paths after a working CPU-only guest exists.
