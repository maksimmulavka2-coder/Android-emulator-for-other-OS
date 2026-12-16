# HOMELVM — Android Linux environment and virtual machine

HOMELVM is an experimental ARM64 Android project targeting two distinct execution modes.

## Current development direction: 0.3.0 Native Linux + VM

### Mode A — Native Linux userspace + HomeCoreX11 (primary target)
- Debian ARM64 userspace running on the Android ARM64 CPU through PRoot.
- No guest CPU emulation: ARM64 Linux programs execute using the Android kernel's ARM64 system-call interface as mediated by PRoot.
- GUI target: HomeCoreX11, an embedded X server and Android display/input adapter. The separate Termux:X11 app will not be required.
- This is a userspace environment, not a bootable ISO, separate kernel, or full virtual machine.
- Requires a bundled Android-compatible PRoot runtime, Debian ARM64 root filesystem/bootstrap, process/session management, storage permissions, and an X server/display bridge. These are not yet integrated in the current APK.

### Mode B — Full virtual machine (secondary target)
- QEMU ARM64 system emulation for bootable guest kernels and disk images.
- Expected to use software TCG on stock Android unless KVM is genuinely available.
- QEMU, UEFI/firmware, guest boot, storage, display and networking are not yet integrated.

## Graphics strategy
- Native Linux GUI should first use an X11 display server path; ordinary 2D desktop drawing is not the same as accelerated 3D.
- Use Android's installed GPU driver; never replace protected Mali kernel/firmware components.
- Vulkan host capability detection exists in the current native code.
- Guest Vulkan acceleration through virtio-gpu Venus is a later, separate milestone and must not be claimed until verified.
- Keep OpenGL ES and software-rendering fallbacks where supported.

## Current APK status
The current APK is a UI/diagnostics prototype. It can select an image file, preview VM settings, run the HomelCPU educational self-test, and query host Vulkan devices. It does not yet start Debian, PRoot, X11, or QEMU.

## Device target
- Android ARM64, including Vivo Y03-class hardware.
- Memory pressure is important on 4 GB devices. Initial Debian profile should be lightweight (CLI first; XFCE later).
- No root access assumed.

## Next implementation milestones
1. Build and package a tested Android ARM64 PRoot runtime and verify a minimal Debian ARM64 shell.
2. Bootstrap and persist a Debian ARM64 root filesystem; implement start/stop/session cleanup.
3. Integrate the reviewed HomeCoreX11 native engine and Android host adapter; test an X11 terminal before a lightweight desktop.
4. Add audio, clipboard, shared storage and networking.
5. Separately integrate QEMU ARM64 system emulation and boot a minimal guest kernel.
6. Evaluate Vulkan/virglrenderer/Venus acceleration only after the native Linux and QEMU paths work.

## HomeCoreX11 implementation notes
See [docs/HOMECOREX11-INTEGRATION.md](docs/HOMECOREX11-INTEGRATION.md) for the engine evaluation, Android integration sequence, licensing checks and acceptance tests. The current APK still does not contain a working X server or Linux desktop.

## Build
GitHub Actions builds the Android APK for arm64-v8a.

## Licensing
Project source: MIT. PRoot, Debian, QEMU and any other bundled third-party components retain their own licenses and notices. Any redistribution must include required license texts and corresponding source where applicable.