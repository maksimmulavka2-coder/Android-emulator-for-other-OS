# HomeCoreX11 integration plan

## Product goal

HomeCoreX11 is the embedded X11 display subsystem for HOMELVM. The user installs one HOMELVM APK; no separately installed Termux or Termux:X11 app is required.

## Architecture

- **HomeCore** owns the Linux userspace lifecycle: private root filesystem, process environment, sessions, storage permissions and shutdown.
- **HomeCoreX11** owns the X server lifecycle, display socket, Xauthority, rendering surface and input forwarding.
- **HomeDesktop** is the desktop session launched inside the Linux userspace. Start with a lightweight window manager and terminal; add a full desktop only after the basic display path is stable.
- Android remains the host OS and kernel. This mode is Linux userspace, not a booted Linux kernel and not a full VM.

## Engine investigation

The upstream Termux:X11 project is a full X server built with Android NDK, but its documented setup includes both an Android app and a companion Termux package. It cannot simply be treated as a drop-in Android library.

A more suitable embedding candidate to evaluate is the native engine in **MagicDesk X11** (a focused Termux:X11-derived fork). Its public documentation describes an embeddable native engine and a separate Android integration layer. Before importing code, pin a reviewed commit, inspect all submodules and dependency licenses, and preserve the GPL-3.0 obligations. Do not copy only the native server while omitting required host-side integration or notices.

## Implementation sequence

1. Pin and review the X11 engine and its recursive dependencies.
2. Build an ARM64 native smoke target with Android NDK; verify server readiness and clean shutdown.
3. Add the Android host adapter: private socket directory, per-session Xauthority cookie, lifecycle ownership and surface presentation.
4. Add pointer/touch mapping, keyboard/IME input, rotation, density changes and clipboard.
5. Bring up a minimal X11 client (for example, a terminal) before attempting a desktop environment.
6. Add a lightweight window manager, then optional XFCE.
7. Add GPU transport only after CPU rendering is correct and stable. Vulkan host detection alone is not proof of X11 or guest GPU acceleration.

## Current repository status

The current Android app remains a UI and diagnostics prototype. The HomeCoreX11 name and architecture are now reflected in the app, but no X server binary, Android host adapter, Linux root filesystem or working desktop session has been added yet. The disabled launch control must remain disabled until the server and lifecycle tests pass on a real ARM64 device.

## Acceptance checklist

- [ ] Builds for arm64-v8a with the pinned native engine.
- [ ] Starts and stops the X server repeatedly without leaked processes or sockets.
- [ ] X11 client connects using a session-specific Xauthority cookie.
- [ ] Test window renders in the HOMELVM display surface.
- [ ] Touch, keyboard, rotation and resize work.
- [ ] Minimal Linux terminal launches from the private userspace.
- [ ] Verified on a physical Android device before enabling the launch button.

## References

- Termux:X11 project and setup model: https://github.com/termux/termux-x11
- MagicDesk X11 embeddable native engine: https://github.com/mekhontsev/magicdesk-x11
- MagicDesk embedded X11 integration notes: https://github.com/mekhontsev/magicdesk/blob/main/docs/x11.md

## Vivo Y03 / MediaTek Helio G85 target profile

The first physical-device target is Vivo Y03-class ARM64 hardware with MediaTek Helio G85 and Mali-G52 MC2. The app reads the actual model, SoC string, supported ABI, Android-visible CPU thread count and installed RAM at runtime instead of assuming every device has the same memory configuration.

Initial tuning:
- Start with a 768 MB Linux userspace memory budget on devices reporting about 4 GB RAM; use 1024 MB on devices with more memory.
- Keep the initial desktop lightweight: X11 terminal + minimal window manager before XFCE.
- Prefer 2D rendering initially. Mali acceleration is a separate experiment and must be measured on-device.
- Do not reserve all CPU cores: PRoot workloads share Android's normal scheduler.
- Do not advertise QEMU/KVM or Vulkan guest acceleration until independently verified on this phone.

The app's device profile is informational. Android may report memory differently from the retail RAM label because of reserved memory and vendor configuration.
