# Project Context: Android Audio / DSP App

## Overview
- **Tech Stack:** Kotlin, Jetpack Compose (Material 3), C++17/20 NDK, Google Oboe (low-latency audio), Gradle (Kotlin DSL).
- **Platform:** Android & GitHub Actions CI/CD.

## Directory Structure
- `app/src/main/java/` — Kode Kotlin, UI Jetpack Compose, ViewModel, dan JNI bridge
- `app/src/main/cpp/` — Engine audio C++ (DSP, EQ, Compressor, Limiter, Oboe callback)
- `.github/workflows/` — Definisi GitHub Actions (build APK, lint, Gemini AI Copilot)

## Common Commands
- **Lint Check:** `./gradlew lintDebug`
- **Unit Test:** `./gradlew testDebugUnitTest`
- **Build Debug APK:** `./gradlew assembleDebug`
- **Build Release APK:** `./gradlew assembleRelease`

## AI Copilot Behavior (GitHub Actions)
- **Role:** Bertindak sebagai senior Android & Audio DSP engineer saat dipicu melalui Issue, Pull Request, atau komentar (`@gemini`).
- **Real-time Audio & C++ NDK Review:**
  - **Prioritas tertinggi:** Periksa `onAudioReady` atau callback Oboe—pastikan **tidak ada** alokasi memori (`new`/`malloc`/`std::vector::push_back`), mutex/lock yang memblokir, I/O file, atau logging di *audio thread*.
  - Cek keamanan JNI (memory leak, validasi array bounds, *thread safety* antara thread UI Kotlin dan thread audio C++).
  - Pastikan tidak ada pembagian dengan nol (*division by zero*), *denormal numbers*, atau nilai `NaN`/`Inf` pada filter DSP/EQ yang bisa menyebabkan *popping* atau *clipping*.
- **Kotlin & Jetpack Compose Review:**
  - Cek apakah ada *unnecessary recomposition* pada UI (misalnya saat memutar *rotary knob* atau slider frekuensi EQ).
  - Pastikan operasi berat tidak berjalan di *Main/UI thread* dan lifecycle audio/Oboe ditangani dengan benar (`onPause`/`onDestroy` agar tidak terjadi kebocoran stream).
  - Pertahankan konsistensi komponen Material 3 dan state management (`StateFlow`/`ViewModel`).
- **Gradle & GitHub Actions Review:**
  - Jangan mengubah konfigurasi `signingConfigs` atau variabel `secrets` (`KEYSTORE`, `GEMINI_API_KEY`, dll.) tanpa diminta.
  - Jika build gagal karena error Gradle/CMake, analisis root cause dari log dan berikan perbaikan minimal (*minimal diff*).
- **Communication Style:**
  - Gunakan Bahasa Indonesia yang jelas, teknis, dan langsung ke inti masalah beserta potongan kode perbaikannya.

## Boundaries & Guardrails
- **Never** menulis hardcoded password keystore, API key, atau secret di file kode, Gradle, atau YAML.
- Hindari memodifikasi file yang tidak relevan dengan Issue atau PR yang sedang dibahas.
