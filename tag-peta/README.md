# Tag Peta

Aplikasi tagging lapangan pada peta PDF. Aplikasi web ada di `index.html`, APK Android membuka aplikasi itu dari GitHub Pages.

## Pemasangan pertama
1. Buat repositori **publik** bernama `tag-peta`.
2. Unggah semua isi folder ini. Folder `.github` sering tersembunyi: jika tidak ikut terunggah, pilih **Add file > Create new file**, ketik nama `.github/workflows/apk.yml`, lalu tempel isinya.
3. **Settings > Pages > Deploy from a branch > main / (root)**. Tunggu sampai alamat situs muncul.
4. (Disarankan) pasang kunci tanda tangan, lihat bagian di bawah.
5. **Actions > Build APK > Run workflow**. Setelah selesai, unduh `TagPeta-apk` di halaman hasil build, ekstrak, lalu pasang APK di HP.
6. Buka aplikasi sekali saat ada internet, agar bisa dipakai tanpa internet.

## Kunci tanda tangan (lakukan sebelum APK pertama)
Tanpa kunci tetap, APK baru ditolak saat dipasang menimpa APK lama.

Di komputer yang ada Java:

    keytool -genkeypair -keystore kunci.jks -alias tagpeta -keyalg RSA -keysize 2048 -validity 10000

Ubah ke base64. Linux: `base64 -w0 kunci.jks`. Windows PowerShell:

    [Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\kunci.jks"))

Di **Settings > Secrets and variables > Actions**, buat `KEYSTORE_BASE64` (hasil base64) dan `KEYSTORE_PASSWORD` (kata sandi kunci).
Simpan cadangan `kunci.jks`. Jangan unggah ke repositori.

## Cara memperbarui
**Tampilan atau fitur web** (paling sering): ganti `index.html`, lalu **Commit changes**. Tunggu beberapa menit, tutup aplikasi sepenuhnya, lalu buka lagi saat online. APK tidak perlu dipasang ulang.

**Bagian Android** (ikon, nama, izin, folder `android/`): commit perubahan, Actions membuat APK baru, lalu pasang menimpa yang lama. Jangan hapus aplikasi lama.

**Skrip Google Sheets**: tempel `apps-script/Code.gs` di Apps Script, isi kunci, lalu **Deploy > Kelola deployment > Versi baru**. Jangan commit kunci asli ke GitHub.

**Jika pembaruan bermasalah**: buka riwayat `index.html`, salin versi lama, lalu commit kembali.

## Data
Peta, tag, dan foto tersimpan di HP, bukan di GitHub. Pembaruan tidak menghapusnya, tetapi menghapus aplikasi atau data aplikasi akan menghapusnya. Kirim ke Sheets atau ekspor CSV secara rutin. Mengganti nama repositori atau akun mengubah alamat aplikasi, sehingga data lama tidak terbaca.
