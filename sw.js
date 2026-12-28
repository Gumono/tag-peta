// Menyimpan aplikasi agar bisa dibuka tanpa internet.
// Versi baru otomatis dipakai saat HP online.
const CACHE = 'tagpeta';
const PDF = 'https://cdnjs.cloudflare.com/ajax/libs/';
const AWAL = ['./', 'index.html', 'manifest.webmanifest', 'icon-192.png',
  PDF + 'pdf-lib/1.17.1/pdf-lib.min.js', PDF + 'pdf.js/3.11.174/pdf.min.js',
  PDF + 'pdf.js/3.11.174/pdf.worker.min.js'];

self.addEventListener('install', e => {
  self.skipWaiting();
  e.waitUntil(caches.open(CACHE).then(c => c.addAll(AWAL)));
});
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()));

self.addEventListener('fetch', e => {
  const q = e.request;
  if (q.method !== 'GET') return;
  const lokal = new URL(q.url).origin === location.origin;
  if (!lokal && !q.url.startsWith(PDF)) return;
  const simpan = r => {
    if (r.ok) { const s = r.clone(); caches.open(CACHE).then(c => c.put(q, s)); }
    return r;
  };
  e.respondWith(lokal
    ? fetch(q.url, { cache: 'no-cache' }).then(simpan).catch(() => caches.match(q, { ignoreSearch: true }))
    : caches.match(q).then(c => c || fetch(q).then(simpan)));
});
