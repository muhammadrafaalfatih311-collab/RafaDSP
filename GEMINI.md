# RAFA AUDIO DSP — Project Context (`GEMINI.md`)

## Overview
- **App Name:** RAFA AUDIO DSP
- **Package:** `com.rafa.audiodsp`
- **Stack:** Kotlin, Jetpack Compose, Android AudioFX, Gradle (Kotlin/Groovy DSL)
- **CI/CD:** GitHub Actions (`.github/workflows/auto-build-apk.yml`, `.github/workflows/gemini-pr-review.yml`)

## Core Architecture & Modules
- **`DspAudioEngine.kt`:** Mengelola efek audio (`DynamicsProcessing` untuk API 28+ dengan fallback `Equalizer`, `BassBoost`, dan `LoudnessEnhancer`).
  - Selalu jaga kompatibilitas API level (`Build.VERSION.SDK_INT >= Build.VERSION_CODES.P`).
  - Gunakan API SDK yang benar (hindari pemanggilan non-existent seperti `setEnabledAllChannelsTo` atau properti `thresholdDb` yang tidak ada pada `DynamicsProcessing.Limiter`; gunakan `limiter.setThreshold(...)`).
  - Sanitasi `NaN`/`Infinity` dan lakukan *clamping* nilai EQ, bass boost, limiter, serta pre-amp sebelum diterapkan.
  - Lindungi operasi efek dan pelepasan resource (`release()`) agar aman dari exception/linkage error.
- **`AudioDeviceProfileManager.kt`:** Mengelola deteksi perangkat output, `AudioDeviceCallback`, dan profil per perangkat.
  - Jaga null safety pada `AudioManager` dan bungkus registrasi/unregister/query dengan `runCatching`.
  - Gunakan main thread handler untuk callback dan normalisasi kunci penyimpanan (`storageKey`).
  - Hindari notifikasi duplikat yang tidak perlu dan lakukan batch update saat impor profil.
- **`PresetJsonManager.kt`:** Serialisasi, validasi, dan impor/ekspor profil JSON (single & backup).
  - Validasi schema, `appName`, tipe `deviceType`, jumlah band EQ (10 band), dan sanitasi angka non-finite.
  - Lempar `IllegalArgumentException` dengan pesan yang jelas saat JSON rusak atau tidak sesuai skema.

## Coding & Review Conventions
- Prioritaskan **null safety**, **thread safety**, dan **lifecycle/callback cleanup**.
- Hindari regresi build Gradle (`compileReleaseKotlin`, `assembleDebug`, `assembleRelease`).
- Pertahankan pemisahan tanggung jawab antara workflow review PR dan workflow build/signing/release APK.
- Saat meninjau PR, urutkan temuan berdasarkan tingkat keparahan dan sertakan perbaikan konkret.
