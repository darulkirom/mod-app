# mod-app

Repo untuk modifikasi aplikasi Android (mod APK).

## Isi repo

- APK asli NETXTV dalam beberapa bagian di `netxtv/`
- APK hasil mod di `netxtv/modded/`, juga dalam beberapa bagian agar tiap file di bawah batas upload GitHub
- Patch modifikasi Smali di `netxtv/modded/changes.patch`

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
