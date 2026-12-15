# mod-app

Repo untuk modifikasi aplikasi Android (mod APK).

## Project APK Inspector

Project Android Kotlin di repo ini menyediakan APK Inspector sederhana untuk membaca nama aplikasi, package, versi, permission, dan fingerprint SHA-256 sertifikat APK yang dipilih. File diproses lokal di perangkat.

GitHub Actions membangun APK debug pada setiap push ke `main`, pull request, atau saat dijalankan manual. Unduh hasilnya di halaman **Actions** pada artifact `apk-inspector-debug`.

## Isi repo

- APK asli NETXTV dalam beberapa bagian di `netxtv/`
- APK hasil mod di `netxtv/modded/`, juga dalam beberapa bagian agar tiap file di bawah batas upload GitHub
- Patch modifikasi Smali di `netxtv/modded/changes.patch`
- Source project APK Inspector di `app/`

## APK hasil mod

Mod ini menambahkan tombol berbagi tautan pada `t_url` dan `t_video`, serta immersive fullscreen pada pemutar video `t_url`. `t_video` sudah memakai perilaku fullscreen yang sama dengan ExoPlayer.

Unduh ketiga bagian di `netxtv/modded/` ke folder yang sama di HP, lalu ekstrak file `.zip` dengan aplikasi arsip. APK ditandatangani dengan kunci baru, jadi aplikasi asli perlu dihapus sebelum memasang APK mod.

## Versi tanpa iklan

Versi `NETXTV_v2_9.9_noads.zip` membungkus APK dengan pemuatan banner, interstitial, rewarded, dan native AppNext dinonaktifkan. APK ini tetap memakai perubahan berbagi tautan dan fullscreen dari mod sebelumnya.

Unduh ketiga bagian `NETXTV_v2_9.9_noads.zip`, `.z01`, dan `.z02` ke folder yang sama, lalu ekstrak bagian `.zip`.

## Alur umum

1. Ambil APK asli dan decompile (smali dan resource).
2. Terapkan perubahan.
3. Rebuild, zipalign, lalu tandatangani APK.
4. Uji di perangkat sebelum dibagikan.
