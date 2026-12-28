// Ganti dengan kata sandi Anda sendiri, lalu isi yang sama di aplikasi
const KUNCI = 'GANTI-KUNCI-INI';

function doPost(e) {
  const lock = LockService.getScriptLock();
  try {
    lock.waitLock(30000);
    const d = JSON.parse(e.postData.contents);
    if (KUNCI === 'GANTI-KUNCI-INI') return balas(false, 'Kunci di skrip belum diganti');
    if (d.kunci !== KUNCI) return balas(false, 'Kunci salah');

    const sh = tabelUnggahan();
    // ID disimpan di kolom F (tersembunyi) agar tag tidak ditulis dua kali
    const n = sh.getLastRow() - 1;
    const ids = n > 0 ? sh.getRange(2, 6, n, 1).getValues().map(r => String(r[0])) : [];
    if (ids.indexOf(String(d.id)) > -1) return balas(true);

    let url = '';
    if (d.foto) {
      url = folderFoto().createFile(keBlob(d.foto, d.id + '.jpg')).getUrl();
    }

    const baris = sh.getLastRow() + 1;
    const koordinat = d.lat === '' ? '' : d.lat + ', ' + d.lon;
    const rentang = sh.getRange(baris, 1, 1, 6);
    rentang.setNumberFormat('@');
    rentang.setValues([[String(baris - 1), aman(d.kategori), koordinat, '', aman(d.catatan), String(d.id)]]);
    rentang.setVerticalAlignment('middle').setWrap(true).setBorder(true, true, true, true, true, true);

    if (url) {
      sh.getRange(baris, 4)
        .setRichTextValue(SpreadsheetApp.newRichTextValue().setText('Buka foto').setLinkUrl(url).build())
        .setVerticalAlignment('bottom');
      sh.setColumnWidth(4, 410);
      sh.setRowHeight(baris, 430);
      try {
        const img = sh.insertImage(keBlob(d.kecil, 'tampil.jpg'), 4, baris, 5, 5);
        const skala = Math.min(400 / img.getWidth(), 400 / img.getHeight());
        const tinggi = Math.round(img.getHeight() * skala);
        img.setWidth(Math.round(img.getWidth() * skala)).setHeight(tinggi);
        sh.setRowHeight(baris, tinggi + 30);
      } catch (gagal) {
        // Gambar gagal dipasang; tautan foto tetap tersedia
      }
    }
    return balas(true);
  } catch (err) {
    return balas(false, String(err));
  } finally {
    lock.releaseLock();
  }
}

// Membuat lembar dan judul tabel jika belum ada
function tabelUnggahan() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const sh = ss.getSheetByName('Unggahan') || ss.insertSheet('Unggahan');
  if (sh.getLastRow() === 0) {
    sh.appendRow(['No', 'Kategori', 'Koordinat', 'Foto', 'Keterangan', 'ID']);
    sh.getRange(1, 1, 1, 6).setFontWeight('bold').setBackground('#f39019')
      .setHorizontalAlignment('center').setBorder(true, true, true, true, true, true);
    sh.setFrozenRows(1);
    [50, 120, 190, 410, 280].forEach((lebar, i) => sh.setColumnWidth(i + 1, lebar));
    sh.hideColumns(6);
  }
  return sh;
}

function keBlob(data, nama) {
  return Utilities.newBlob(Utilities.base64Decode(data.split(',')[1]), 'image/jpeg', nama);
}

// Mencegah teks dibaca sebagai rumus
function aman(v) {
  const s = String(v || '');
  return /^[=+\-@]/.test(s) ? "'" + s : s;
}

function folderFoto() {
  const it = DriveApp.getFoldersByName('Foto Tag Peta');
  return it.hasNext() ? it.next() : DriveApp.createFolder('Foto Tag Peta');
}

function balas(ok, error) {
  return ContentService.createTextOutput(JSON.stringify({ ok: ok, error: error || '' }))
    .setMimeType(ContentService.MimeType.JSON);
}
