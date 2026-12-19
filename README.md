# RAFA DSP ENGINE

Android audio processor starter using Kotlin, Jetpack Compose, C++17, JNI, and Oboe.

## Platform scope

A normal Android app cannot install a system-wide equalizer. `DynamicsProcessing` (API 28+) can attach to an audio session that the app owns or can access; Oboe processes streams owned by this app. System-wide processing requires OEM/audio-policy integration or privileged system-app access. This project uses Oboe and emits a 1 kHz test tone to demonstrate the native DSP path. Feed player PCM into `DspEngine::process()` to integrate a player; do not treat the demo tone as a system loopback processor.

## Included

- 15 peaking biquad EQ bands at the requested ISO centers.
- Stereo 3-band LR4 crossover, linked-band compressor controls and GR atomics.
- Preallocated lookahead limiter ring buffer (up to 5 ms).
- Oboe low-latency output callback, JNI controls, foreground media playback service.
- Compose EQ faders, compressor controls and GR meter; built-in preset JSON examples.

## Build

Open in Android Studio with Android SDK 35, NDK, CMake, and JDK 17 installed (select JDK 17 in **Settings > Build Tools > Gradle > Gradle JDK**). Run `./gradlew :app:assembleDebug` or sync the project in Android Studio. Gradle resolves Oboe through Prefab. Start the app and tap **Start test audio**. The test-tone output is for exercising the processing chain, not a production player.

## Real-time notes

The audio callback must not allocate, lock, log, access files, or call JNI. Control values are atomics; GR is polled on the UI side. EQ coefficients are updated per callback with block-rate smoothing in this starter. For production, use a measured crossfade/state-transfer strategy for coefficient changes and validate stability under rapid automation. The limiter constrains sample peaks; true-peak limiting needs oversampling and separate validation.

## Validation before release

- Sweep and measure LR4 summed response at multiple sample rates; target crossover deviation <= +/-0.1 dB.
- Test limiter with impulses, over-ceiling sines, bursts, and multitone; verify no output sample exceeds the configured ceiling.
- Measure end-to-end latency by loopback impulse. Report backend latency separately from the limiter lookahead.
- Test 44.1/48/96 kHz, route changes, stream errors, start/stop, and xrun counts on physical devices.

This repository is a starter implementation, not a claim of certified brickwall/true-peak performance or universal device compatibility.
