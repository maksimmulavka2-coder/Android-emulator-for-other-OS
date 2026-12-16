# HOMELVM 0.3.0 — execution architecture

## Important distinction
HOMELVM will offer two different modes. PRoot is not QEMU and does not boot an ISO.

## Mode A: Native Linux userspace (first priority)
- Android host remains the kernel.
- Debian ARM64 rootfs runs on the phone's ARM64 CPU.
- PRoot mediates Linux userspace system calls; no guest CPU instruction emulation is needed for ARM64 binaries.
- X11 display server integration is a separate component, following the Termux:X11 model.
- Initial target is a minimal Debian ARM64 shell; desktop environment comes only after shell, filesystem, networking and process lifecycle are stable.
- Needed components: Android-compatible PRoot binary and dependencies, rootfs bootstrap/download, persistent private storage, process supervisor, terminal/console, X11 bridge and cleanup.

## Mode B: QEMU full virtual machine (second priority)
- QEMU aarch64 system emulation, guest kernel, virtual hardware and bootable disk/ISO.
- Stock Android target should assume software TCG unless KVM is verified.
- QEMU is not currently included.

## Graphics
- Native Linux 2D GUI first through X11.
- Android system GPU driver remains untouched.
- Vulkan probe reports host support only.
- Venus/virtio-gpu guest acceleration is later work and is not currently active.
- OpenGL ES/software fallback should be retained.

## Current implementation status
The APK is still a UI and diagnostics prototype. It does not currently run PRoot, Debian, X11 or QEMU. The UI labels these modes as not integrated, rather than claiming a working guest boot.

## Implementation gates
1. Package and test Android ARM64 PRoot runtime.
2. Bootstrap Debian ARM64 rootfs and execute /bin/sh successfully.
3. Add session lifecycle and persistent filesystem.
4. Integrate X11 and test a basic graphical application.
5. Add lightweight desktop (XFCE only if device resources allow).
6. Integrate QEMU as an independent optional mode.
7. Investigate GPU acceleration after basic modes are stable.