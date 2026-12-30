// Żelazna Forma działa bez internetu: pliki w pamięci podręcznej, najpierw próba sieci (żeby łapać aktualizacje).
// Czyści tylko własne cache (zf-*), bo na tej domenie działają też inne aplikacje.
const CACHE = "zf-v4";
const FILES = ["./","index.html","manifest.webmanifest","icon-192.png","icon-512.png","icon-maskable-512.png","apple-touch-icon.png","fonts/fonts.css","fonts/barlow-latin-1.woff2","fonts/barlow-latin-3.woff2","fonts/barlow-latin-5.woff2","fonts/barlow-latin-7.woff2","fonts/barlow-latin-ext-0.woff2","fonts/barlow-latin-ext-1.woff2","fonts/barlow-latin-ext-2.woff2","fonts/barlow-latin-ext-3.woff2","fonts/oswald-latin-1.woff2","fonts/oswald-latin-ext-0.woff2"];

self.addEventListener("install", (e) => {
  e.waitUntil(caches.open(CACHE).then((c) => c.addAll(FILES)));
  self.skipWaiting();
});
self.addEventListener("activate", (e) => {
  e.waitUntil(caches.keys().then((keys) =>
    Promise.all(keys.filter((k) => k.startsWith("zf-") && k !== CACHE).map((k) => caches.delete(k)))));
  self.clients.claim();
});
self.addEventListener("fetch", (e) => {
  if (e.request.method !== "GET") return;
  e.respondWith(
    fetch(e.request)
      .then((res) => {
        if (res.ok) { const copy = res.clone(); caches.open(CACHE).then((c) => c.put(e.request, copy)); }
        return res;
      })
      .catch(() => caches.match(e.request).then((hit) => hit || (e.request.mode === "navigate" ? caches.match("index.html") : undefined)))
  );
});
