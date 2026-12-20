# RAFA AUDIO DSP

[![Auto Build, Sign & Release APK](https://github.com/muhammadrafaalfatih311-collab/RafaDSP/actions/workflows/auto-build-apk.yml/badge.svg)](https://github.com/muhammadrafaalfatih311-collab/RafaDSP/actions/workflows/auto-build-apk.yml)
[![Latest release](https://img.shields.io/github/v/release/muhammadrafaalfatih311-collab/RafaDSP?display_name=tag)](https://github.com/muhammadrafaalfatih311-collab/RafaDSP/releases/latest)
![Android API 28+](https://img.shields.io/badge/Android-API%2028%2B-3DDC84)
![Kotlin](https://img.shields.io/badge/language-Kotlin-7F52FF)

**Global Output Audio Processing Engine** dengan antarmuka neon gelap, 10-band EQ, profil per kategori perangkat, visualizer, dan impor/ekspor profil JSON.

## Unduh APK

Unduh APK bertanda tangan dari [GitHub Releases terbaru](https://github.com/muhammadrafaalfatih311-collab/RafaDSP/releases/latest). Pilih `RAFA-AUDIO-DSP-v*-signed.apk`.

> APK rilis CI menggunakan keystore sementara tanpa secrets agar workflow dapat berjalan otomatis. Tanda tangan berubah pada setiap build; saat memperbarui aplikasi dari build yang ditandatangani keystore berbeda, Android mungkin meminta Anda menghapus versi lama terlebih dahulu. Cadangkan profil JSON sebelum uninstall.

## Fitur

- Tema Material 3 dark dengan aksen neon Cyan, Magenta, Purple, dan Green.
- Tata letak Jetpack Compose responsif untuk layar HP 360dp ke atas, dengan seluruh 10 slider EQ tetap terlihat dalam satu baris.
- Kolom EQ, kartu visualizer, preset, kontrol profil, dan baris tombol atas menyesuaikan lebar layar; area aman notch dan tombol navigasi Android diterapkan.
- Master DSP on/off, status output, dan auto-switch profil Speaker HP, Wired/USB, serta Bluetooth/TWS.
- Pengaturan EQ 10-band (31 Hz–16 kHz), preset audio lengkap (Flat, Bass Boost, Treble Boost, Vocal Clear, Rock, Pop, Jazz, Classical, Cinema, Club, Custom), Bass Boost, Limiter Threshold, dan Pre-Amp tersimpan per profil.
- Visualizer spektrum 28-band dengan smoothing/decay, VU RMS/peak-hold, serta lifecycle pause.
- Impor/ekspor profil aktif atau full backup memakai JSON dan Android Storage Access Framework.
- Notifikasi foreground service dengan aksi cepat Enable/Disable dan Stop.
- Izin notifikasi Android 13+ diminta saat DSP diaktifkan agar tindakan dan status foreground service dapat ditampilkan.
- Status penerapan profil menampilkan kegagalan per subsistem DSP dan pencatatan error untuk diagnosa.
- Dialog About dengan versi aplikasi dan kredit pembuat: **RAFA**.

## Arsitektur Audio

Aplikasi mencoba membuat `DynamicsProcessing` pada audio session ID `0` (Pre-EQ/Post-EQ, MBC, dan limiter), lalu mencoba fallback `Equalizer`, `BassBoost`, dan `LoudnessEnhancer` bila backend tersebut tidak tersedia. `Visualizer` juga menggunakan session ID `0`.

**Batasan Android:** akses ke efek pada output mix/session `0` bergantung pada implementasi vendor, kebijakan audio, dan versi Android. Android tidak menjamin aplikasi pihak ketiga dapat memproses seluruh audio sistem; aplikasi menampilkan status kegagalan backend tanpa menghentikan UI.

Penerapan EQ, limiter, preamp, dan efek fallback diproses terpisah agar kegagalan satu subsistem tidak menghalangi subsistem lain. Kegagalan pertama dicatat ke Logcat dan ditampilkan pada kartu profil aktif.

Status master DSP dipertahankan melalui `SharedPreferences`. Perubahan dari tombol aplikasi atau aksi `Enable/Disable`/`Stop` pada notifikasi foreground selalu sinkron dengan tampilan aplikasi.

## Instalasi

1. Unduh APK bertanda tangan dari halaman [releases/latest](https://github.com/muhammadrafaalfatih311-collab/RafaDSP/releases/latest).
2. Izinkan pemasangan dari sumber yang digunakan bila Android memintanya.
3. Jika pembaruan tidak dapat dipasang karena sertifikat build CI sementara berbeda, ekspor profil, uninstall versi lama, kemudian pasang APK baru.
4. Izin mikrofon diminta untuk Visualizer. Menolak izin ini tidak menonaktifkan kontrol DSP.
5. Pada Android 13+, izin notifikasi diminta saat DSP diaktifkan agar notifikasi foreground service dapat muncul.

## Build Lokal

Prasyarat: JDK 17 dan Android SDK Platform 34. Atur `ANDROID_HOME` atau `ANDROID_SDK_ROOT`, lalu jalankan:

```sh
./gradlew assembleDebug
```

APK debug berada di `app/build/outputs/apk/debug/app-debug.apk`. Script `build-local.sh` (Linux/macOS) dan `build-local.bat` (Windows) menjalankan build tersebut.

Untuk menghasilkan APK release:

```sh
./gradlew assembleRelease
```

Perintah tersebut selalu menghasilkan APK bertanda tangan: build lokal memakai debug keystore sebagai fallback, sedangkan build yang menyediakan variabel `RAFA_RELEASE_STORE_FILE`, `RAFA_RELEASE_STORE_PASSWORD`, `RAFA_RELEASE_KEY_ALIAS`, dan `RAFA_RELEASE_KEY_PASSWORD` memakai keystore release. Workflow `.github/workflows/auto-build-apk.yml` memvalidasi build debug pada pull request ke `main`/`master`. Pada push ke `main`/`master` atau pemicu manual, workflow menggunakan `-PciUnsignedRelease=true` agar dapat membuat keystore sementara setelah build, merapikan alignment, menandatangani dan memverifikasi APK dengan `apksigner`, lalu mengunggah hanya APK bertanda tangan sebagai artifact dan GitHub Release. Tanpa properti tersebut, build release tetap memakai keystore debug sebagai fallback.

## Inisialisasi Repositori

Jalankan `init-github-repo.sh` atau `init-github-repo.bat` untuk membuat repositori GitHub baru dengan GitHub CLI, atau menyiapkan Git lokal bila `gh` belum tersedia.

## Kredit

Dibuat dan direkayasa oleh **RAFA**.
