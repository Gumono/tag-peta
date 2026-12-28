package id.tagpeta;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.webkit.*;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> hasilBerkas;
    private Uri foto;
    private GeolocationPermissions.Callback izinLokasi;
    private String asalLokasi;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.setFitsSystemWindows(true);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setGeolocationEnabled(true);
        web.addJavascriptInterface(new Jembatan(), "Android");
        final String rumah = Uri.parse(BuildConfig.ALAMAT).getHost();

        web.setWebViewClient(new WebViewClient() {
            // Hanya halaman aplikasi yang dibuka di sini, lainnya di browser
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (rumah != null && rumah.equals(r.getUrl().getHost())) return false;
                startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl()));
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onGeolocationPermissionsShowPrompt(String asal, GeolocationPermissions.Callback c) {
                if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    c.invoke(asal, true, false);
                } else {
                    asalLokasi = asal;
                    izinLokasi = c;
                    requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION}, 2);
                }
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (hasilBerkas != null) hasilBerkas.onReceiveValue(null);
                hasilBerkas = cb;
                foto = null;
                try {
                    Intent i;
                    if (p.isCaptureEnabled()) {
                        File f = File.createTempFile("foto", ".jpg", getCacheDir());
                        foto = FileProvider.getUriForFile(MainActivity.this, "id.tagpeta.foto", f);
                        i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                                .putExtra(MediaStore.EXTRA_OUTPUT, foto)
                                .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                        i.setClipData(ClipData.newRawUri("foto", foto));
                    } else {
                        i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE)
                                .setType("*/*")
                                .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/pdf", "image/*"});
                    }
                    startActivityForResult(i, 1);
                } catch (Exception e) {
                    hasilBerkas.onReceiveValue(null);
                    hasilBerkas = null;
                }
                return true;
            }
        });
        web.loadUrl(BuildConfig.ALAMAT);
    }

    // Lanjutkan antrean unggah yang belum selesai
    @Override
    protected void onResume() {
        super.onResume();
        UnggahService.mulai(this);
    }

    @Override
    protected void onActivityResult(int kode, int hasil, Intent data) {
        if (kode != 1 || hasilBerkas == null) return;
        Uri[] isi = null;
        if (hasil == RESULT_OK) {
            if (foto != null) isi = new Uri[]{foto};
            else if (data != null && data.getData() != null) isi = new Uri[]{data.getData()};
        }
        hasilBerkas.onReceiveValue(isi);
        hasilBerkas = null;
    }

    @Override
    public void onRequestPermissionsResult(int kode, String[] izin, int[] hasil) {
        if (kode != 2 || izinLokasi == null) return;
        boolean boleh = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        izinLokasi.invoke(asalLokasi, boleh, false);
        izinLokasi = null;
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("(()=>{const d=document.querySelector('dialog[open]');if(d){d.close();return 1}"
                + "const b=document.getElementById('back');if(b){b.click();return 1}return 0})()",
                r -> { if (!"1".equals(r)) finish(); });
    }

    private class Jembatan {
        @JavascriptInterface
        public boolean antre(String id, String url, String data) {
            try {
                UnggahService.simpan(MainActivity.this, id, url, data);
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        @JavascriptInterface
        public void mulaiUnggah() {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                        != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 3);
                }
                UnggahService.mulai(MainActivity.this);
            });
        }

        @JavascriptInterface
        public void simpanCSV(String isi) {
            String nama = "tag-peta-" + System.currentTimeMillis() + ".csv";
            String pesan;
            try {
                OutputStream out;
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Downloads.DISPLAY_NAME, nama);
                    v.put(MediaStore.Downloads.MIME_TYPE, "text/csv");
                    out = getContentResolver().openOutputStream(
                            getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v));
                    pesan = "Tersimpan di Download: " + nama;
                } else {
                    File f = new File(getExternalFilesDir(null), nama);
                    out = new FileOutputStream(f);
                    pesan = "Tersimpan: " + f.getAbsolutePath();
                }
                try (OutputStream o = out) {
                    o.write(isi.getBytes(StandardCharsets.UTF_8));
                }
            } catch (Exception e) {
                pesan = "CSV gagal disimpan";
            }
            final String tampil = pesan;
            runOnUiThread(() -> Toast.makeText(MainActivity.this, tampil, Toast.LENGTH_LONG).show());
        }
    }
}
