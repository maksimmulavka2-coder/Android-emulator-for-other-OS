# H-Compute: HomelVM heterogeneous compute architecture

Status: research and design proposal for HomelVM 0.2+.

## Goal

Use the Android host efficiently by coordinating CPU, GPU, memory bandwidth,
and thermal limits. H-Compute is a HomelVM-developed scheduler and execution
policy layer. It is not a claim that a mobile GPU can replace a general-purpose CPU.

## Core subsystems

1. **H-CPU**
   - Correct guest CPU state and instruction semantics.
   - Interpreter as the reference implementation.
   - Later: dynamic binary translation (DBT) of guest basic blocks to host ARM64.
   - Translation cache, invalidation, precise exceptions and deterministic fallback.

2. **H-GPU**
   - Vulkan-based host rendering backend.
   - Later: virtual display adapter and guest graphics command translation.
   - Compute shaders only for measured, highly parallel workloads with suitable
     data layouts and sufficiently low synchronization overhead.
   - Never dispatch ordinary scalar guest instructions to the GPU by default.

3. **H-Memory**
   - Explicit guest-physical to host-memory mapping.
   - Page tracking, dirty-page tracking, bounded caches and memory-pressure policy.
   - GPU-visible buffers only where supported and beneficial; avoid unnecessary copies.

4. **H-Scheduler**
   - Profile workloads and estimate CPU/GPU transfer and synchronization costs.
   - Select interpreter, DBT, GPU compute or host rendering paths.
   - Thermal-aware quality and performance modes.
   - CPU fallback for unsupported devices and drivers.

5. **H-Trace**
   - Counters for translated blocks, cache hits, GPU submissions, frame time,
     memory copies, stalls, temperature signals where Android exposes them.
   - Reproducible benchmarks against the interpreter and QEMU reference.

## Performance principles

- Correctness before speed: every optimization must match the reference results.
- GPU acceleration is workload-specific; graphics is the first GPU target.
- CPU DBT is the likely route to faster x86/ARM guest instruction execution on ARM64.
- Reduce copies, allocations, context switches and synchronization.
- Adapt resolution, frame pacing and background work to thermal headroom.
- Report measured results; do not promise faster Windows than other emulators
  until repeatable device benchmarks demonstrate it.

## Roadmap

- 0.1: educational ISA interpreter and Android shell.
- 0.2: CPU test suite, profiling and QEMU differential tests.
- 0.3: Vulkan capability detection and H-GPU diagnostic renderer.
- 0.4: basic-block DBT prototype for the educational ISA, then selected guest ISA.
- 0.5: virtual display and Linux guest graphics experiments.
- 0.6+: guest OS boot and broader graphics/compute acceleration research.

## Device constraints

Android devices differ in Vulkan support, GPU drivers, memory bandwidth,
available RAM, and thermal limits. HomelVM must feature-detect capabilities and
keep a stable CPU-only fallback.
