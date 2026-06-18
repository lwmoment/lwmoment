# LW Moment - Photo Booth App

Aplikasi photo booth Android untuk Nikon D3400 via USB OTG.

## Setup Android Studio

1. Buka Android Studio → **Open Project** → pilih folder `LWMoment`
2. Tunggu Gradle sync selesai (~2-3 menit)
3. Hubungkan tablet Android 14 via USB ke laptop
4. Klik **Run** (▶️)

## Cara Pakai

1. Hubungkan Nikon D3400 ke tablet via USB OTG
2. Set kamera ke mode **P (Program)** atau **A (Aperture)**
3. Di kamera: **Setup Menu → USB → PTP**
4. Buka app LW Moment
5. Status akan berubah jadi "Nikon D3400 Terhubung ✓"
6. Tap **Mulai Sesi Foto**

## Alur Foto

```
Countdown 5 detik → Foto 1 → Countdown → Foto 2 → Countdown → Foto 3
→ Pilih Filter → Pilih Frame (opsional) → Hasil Akhir
→ Download / WhatsApp / Print
```

## Kelola Filter & Frame

- Buka **⚙️ Kelola Filter & Frame** dari home
- Tab **Filter**: aktifkan/nonaktifkan filter bawaan
- Tab **Frame**: tambah frame PNG baru dari galeri, hapus yang tidak dipakai
- Frame harus berupa PNG transparan (bagian foto = transparan)

## Struktur Project

```
app/
├── usb/NikonPTPManager.kt     ← Koneksi USB ke Nikon
├── photo/
│   ├── Models.kt              ← Data class filter, frame, session
│   └── PhotoProcessor.kt     ← Proses gambar, filter, compose
├── ui/
│   ├── MainActivity.kt        ← Home screen
│   ├── PhotoSessionActivity.kt← Countdown + capture 3 foto
│   ├── FilterActivity.kt      ← Pilih filter
│   ├── FrameActivity.kt       ← Pilih frame
│   └── ResultActivity.kt      ← Hasil + share + print
└── manage/
    ├── FilterFrameManager.kt  ← Simpan/load filter & frame
    └── ManageActivity.kt      ← UI kelola filter & frame
```

## Troubleshooting

**Kamera tidak terdeteksi:**
- Pastikan kabel USB OTG berfungsi
- Di kamera: Menu → Setup → USB → pilih **PTP** (bukan MTP/Mass Storage)
- Cabut-pasang ulang kabel

**Foto gagal diambil:**
- Pastikan ada memory card di kamera
- Pastikan baterai kamera cukup
- Coba mode kamera tablet dulu untuk testing

## Tech Stack
- Kotlin + CameraX (preview tablet)
- USB PTP Protocol (kontrol Nikon)
- ZXing (QR Code)
- Glide (image loading)
- Material Design 3
