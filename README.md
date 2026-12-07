# LeHD

Versi aplikasi Android dari LeHD (https://levhd.vercel.app): perbesar resolusi gambar 2x atau 4x memakai iLoveIMG, langsung dari HP tanpa server perantara.

## Fitur

- Pilih gambar dari galeri, upscale 2x/4x lewat iLoveIMG
- JPG/JPEG dan PNG lolos apa adanya; format lain yang bisa dibaca Android otomatis dikonversi ke JPG; GIF dan SVG ditolak; batas 6 MB
- Hasil otomatis tersimpan ke galeri di folder `Pictures/LevHD`
- Banding Before/After dengan slider geser (geser kanan memperbesar After)
- Riwayat hasil dari folder `Pictures/LevHD`
- Semua teks UI Bahasa Indonesia

## Teknologi

Kotlin + Jetpack Compose, satu modul, minSdk 29, targetSdk 35. Build di GitHub Actions; APK rilis ter-sign diupload sebagai artifact dan GitHub Release.

## Signing

Workflow membaca keystore dari repo secret `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Bila secret belum dipasang, CI membuat keystore ephemeral (APK tetap bisa diinstall, tanda tangan berbeda antar build).
