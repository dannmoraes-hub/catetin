# Catetin (Android)

1. Buat repo GitHub (sebaiknya Private), upload SEMUA isi folder ini, termasuk folder `.github`.
2. Settings > Secrets and variables > Actions > New repository secret.
   Nama: `KEYSTORE_BASE64`. Isi: seluruh teks di file `KUNCI_RAHASIA.txt`.
3. Tab Actions > Build APK > Run workflow.
4. Setelah centang hijau, buka run tersebut, unduh artifact `catetin-apk`, ekstrak, install APK-nya.

Simpan `KUNCI_RAHASIA.txt` baik-baik dan JANGAN di-upload ke repo.
Ikon dan layar pembuka ada di folder `resources/` (ikut diupload). APK ini versi debug untuk pemakaian pribadi, bukan untuk Play Store.

## Catetin Native (Kotlin)

Versi tanpa web ada di folder `native/`. Build: tab Actions > Build APK Native, lalu unduh artifact `catetin-native-apk`.
