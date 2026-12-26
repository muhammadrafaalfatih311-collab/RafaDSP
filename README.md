# RafaDSP
Mesin Pemrosesan Audio Android Kelas Profesional

RafaDSP adalah aplikasi Android canggih yang dirancang untuk memberikan pemrosesan audio setingkat DAW (Digital Audio Workstation) langsung di perangkat seluler Anda. Aplikasi ini mentransformasi pengalaman audio Android Anda dengan *equalizer* 10-band yang presisi, pemrosesan rentang dinamis (*dynamic range*), dan sistem visualisasi *high-fidelity*.

Dirancang khusus untuk penggemar audio, RafaDSP hadir dengan antarmuka "Studio Rack" bergaya industri yang membawa alur kerja profesional dari *workstation* desktop ke platform Android.

## Fitur Utama

### 🎛️ Antarmuka Studio Rack
- **Desain Modular**: Antarmuka *dark-mode* "Rack-mount" yang rapi, terinspirasi dari konsol *mixing* perangkat keras profesional.
- **Kontrol Taktil**: Knob dan slider presisi tinggi dengan representasi visual yang akurat.
- **Visual Presisi**: Spectrum Analyzer langsung untuk memantau respons frekuensi secara *real-time*.

### 🔊 Mesin Pemrosesan Audio
- **10-Band EQ**: Atur output audio Anda dengan kontrol frekuensi yang sangat presisi.
- **Punchy Bass & Clarity**: Preset yang dioptimalkan (Flat, Punchy Bass, Clarity, Bass & Clarity) dirancang untuk memberikan kedalaman suara dan kejernihan maksimal.
- **Dynamics Processing**: Limiter terintegrasi dan *Pre-Amp gain staging* untuk memastikan output audio jernih dan bebas distorsi (*clipping*).

### ⚙️ Arsitektur Teroptimasi
- **UI Modular**: Dibangun dengan Jetpack Compose, menggunakan `CommonComponents` tersentralisasi untuk arsitektur UI yang konsisten dan mudah dipelihara.
- **Optimasi Performa**: Dikonfigurasi dengan optimasi Gradle tingkat lanjut (`parallel`, `caching`, `daemon`) untuk waktu *build* yang sangat cepat.
- **Background Service**: Pemrosesan audio yang tangguh dikelola oleh `DspForegroundService` khusus untuk memastikan stabilitas saat aplikasi berjalan di latar belakang.

## Pengembangan & Otomatisasi
RafaDSP dikembangkan dengan pola pikir DevOps modern:
- **OpenCode AI Assistant**: Repositori ini terintegrasi penuh dengan asisten AI otomatis. Anda dapat berinteraksi dengan proyek menggunakan komentar Issue GitHub (contoh: `/opencode perbaiki visualizer`).
- **CI/CD Pipeline**: Otomatisasi *signing* APK dan pembuatan GitHub Release melalui GitHub Actions, lengkap dengan *caching* otomatis untuk siklus *build* yang lebih efisien.

## Memulai
Untuk melakukan *build* proyek ini:
1. *Clone* repositori.
2. Gunakan perintah `./gradlew assembleRelease` untuk membuat APK produksi.
3. Aplikasi memerlukan izin `RECORD_AUDIO` agar fungsi Spectrum Analyzer dapat berjalan.

---
*Dikembangkan oleh Rafa - Merekayasa masa depan audio Android.*
