# mod-app

Repo untuk modifikasi aplikasi Android (mod APK).

## Isi repo

Belum ada. Tempat untuk:

- Catatan dan patch modifikasi (smali, resource, manifest)
- Skrip build dan signing
- Workflow GitHub Actions untuk membangun APK hasil mod

## Alur umum

1. Ambil APK asli dan decompile (smali dan resource).
2. Terapkan perubahan.
3. Rebuild, zipalign, lalu tandatangani APK.
4. Uji di perangkat sebelum dibagikan.
