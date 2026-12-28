package id.tagpeta;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

// Mengirim antrean tag ke Google Sheets walau pengguna sedang di aplikasi lain.
// Tiap tag adalah satu berkas (baris 1: URL, baris 2: data JSON) yang dihapus setelah terkirim.
public class UnggahService extends Service {
    private static final String SALURAN = "unggah";
    private static final int ID_PROSES = 1, ID_HASIL = 2;
    private boolean jalan;
    private int mulaiTerakhir;

    static File folder(Context c) {
        File f = new File(c.getFilesDir(), "antrean");
        f.mkdirs();
        return f;
    }

    static File[] antrean(Context c) {
        File[] f = folder(c).listFiles((d, n) -> n.endsWith(".tag"));
        return f == null ? new File[0] : f;
    }

    static void simpan(Context c, String id, String url, String data) throws IOException {
        String nama = id.replaceAll("[^A-Za-z0-9_-]", "");
        File sementara = new File(folder(c), nama + ".tmp");
        try (OutputStream o = new FileOutputStream(sementara)) {
            o.write((url + "\n" + data).getBytes(StandardCharsets.UTF_8));
        }
        if (!sementara.renameTo(new File(folder(c), nama + ".tag"))) throw new IOException("gagal menyimpan antrean");
    }

    static void mulai(Context c) {
        if (antrean(c).length == 0) return;
        try {
            Intent i = new Intent(c, UnggahService.class);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Exception e) {
            // Sistem menolak; antrean tetap tersimpan dan dicoba lagi saat aplikasi dibuka
        }
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    @Override
    public synchronized int onStartCommand(Intent i, int flags, int startId) {
        mulaiTerakhir = startId;
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel(SALURAN, "Unggah data", NotificationManager.IMPORTANCE_LOW));
        }
        try {
            Notification n = notif("Mengirim data…", true);
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID_PROSES, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            else startForeground(ID_PROSES, n);
        } catch (Exception e) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        if (!jalan) {
            jalan = true;
            new Thread(this::kirimSemua).start();
        }
        return START_STICKY;
    }

    private Notification notif(String teks, boolean proses) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, SALURAN) : new Notification.Builder(this);
        PendingIntent buka = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE);
        return b.setSmallIcon(proses ? android.R.drawable.stat_sys_upload : android.R.drawable.stat_sys_upload_done)
                .setContentTitle("Tag Peta").setContentText(teks)
                .setStyle(new Notification.BigTextStyle().bigText(teks))
                .setContentIntent(buka).setOngoing(proses).setOnlyAlertOnce(true).build();
    }

    private void kirimSemua() {
        PowerManager.WakeLock kunci = getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tagpeta:unggah");
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.cancel(ID_HASIL);
        int terkirim = 0;
        String galat = null;
        while (true) {
            File[] daftar = antrean(this);
            synchronized (this) {
                if (daftar.length == 0 || galat != null) {
                    // Pesan akhir
                    if (galat != null) nm.notify(ID_HASIL, notif("Terkirim " + terkirim + ", tersisa " + daftar.length
                            + ". " + galat + " Buka aplikasi untuk mencoba lagi.", false));
                    else nm.notify(ID_HASIL, notif(terkirim + " tag sudah ada di Google Sheets.", false));
                    jalan = false;
                    stopForeground(true);
                    stopSelf(mulaiTerakhir);
                    break;
                }
            }
            kunci.acquire(5 * 60 * 1000L);
            nm.notify(ID_PROSES, notif("Mengirim data, tersisa " + daftar.length + " tag…", true));
            File f = daftar[0];
            long umur = f.lastModified();
            for (int coba = 1; ; coba++) {
                try {
                    kirim(f);
                    // Jangan hapus jika berkas diganti saat sedang dikirim
                    if (f.lastModified() == umur) f.delete();
                    terkirim++;
                    galat = null;
                    break;
                } catch (Ditolak e) {
                    galat = "Ditolak skrip: " + e.getMessage() + ".";
                    break;
                } catch (Exception e) {
                    galat = "Periksa internet dan URL.";
                    if (coba == 3) break;
                    SystemClock.sleep(coba * 5000L);
                }
            }
        }
        if (kunci.isHeld()) kunci.release();
    }

    private static class Ditolak extends Exception {
        Ditolak(String pesan) {
            super(pesan);
        }
    }

    private static void kirim(File f) throws Exception {
        ByteArrayOutputStream isi = new ByteArrayOutputStream();
        try (InputStream in = new FileInputStream(f)) {
            salin(in, isi);
        }
        String[] bagian = isi.toString("UTF-8").split("\n", 2);
        HttpURLConnection h = (HttpURLConnection) new URL(bagian[0]).openConnection();
        h.setConnectTimeout(30000);
        h.setReadTimeout(120000);
        h.setInstanceFollowRedirects(false);
        h.setRequestMethod("POST");
        h.setDoOutput(true);
        h.setRequestProperty("Content-Type", "text/plain;charset=utf-8");
        try (OutputStream o = h.getOutputStream()) {
            o.write(bagian[1].getBytes(StandardCharsets.UTF_8));
        }
        int kode = h.getResponseCode();
        // Apps Script menjawab lewat pengalihan yang harus dibuka dengan GET
        if (kode == 301 || kode == 302 || kode == 303) {
            String tujuan = h.getHeaderField("Location");
            h.disconnect();
            h = (HttpURLConnection) new URL(tujuan).openConnection();
            h.setConnectTimeout(30000);
            h.setReadTimeout(120000);
            kode = h.getResponseCode();
        }
        if (kode != 200) throw new IOException("HTTP " + kode);
        ByteArrayOutputStream jawab = new ByteArrayOutputStream();
        try (InputStream in = h.getInputStream()) {
            salin(in, jawab);
        }
        JSONObject j = new JSONObject(jawab.toString("UTF-8"));
        if (!j.getBoolean("ok")) throw new Ditolak(j.optString("error"));
    }

    private static void salin(InputStream in, OutputStream out) throws IOException {
        byte[] b = new byte[8192];
        for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
    }
}
