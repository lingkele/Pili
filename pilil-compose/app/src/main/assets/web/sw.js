/* PiliL 离线外壳 Service Worker
   策略：静态外壳网络优先、失败回退缓存；视频等大文件不做缓存 */
const VERSION = 'pili-v15';
const SHELL = [
  './',
  './index.html',
  './manifest.webmanifest',
  './css/tokens.css',
  './css/app.css',
  './js/app.js',
  './js/icons.js',
  './js/art.js',
  './js/data.js',
  './js/store.js',
  './js/ui.js',
  './js/theme.js',
  './js/nav.js',
  './js/screens/home.js',
  './js/screens/player.js',
  './js/screens/feed.js',
  './js/screens/search.js',
  './js/screens/me.js',
  './js/screens/settings.js',
  './assets/poster.jpg',
  './assets/icon-192.png',
  './assets/icon-512.png',
  './assets/apple-touch-icon.png'
];

self.addEventListener('install', event => {
  event.waitUntil(
    caches.open(VERSION)
      .then(cache => cache.addAll(SHELL))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', event => {
  event.waitUntil(
    caches.keys()
      .then(keys => Promise.all(keys.filter(k => k !== VERSION).map(k => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', event => {
  const req = event.request;
  if (req.method !== 'GET') return;

  const url = new URL(req.url);
  if (url.origin !== self.location.origin) return;
  // 视频不缓存（播放器走 Range 请求，缓存整段 mp4 没有意义）
  if (url.pathname.endsWith('.mp4')) return;

  event.respondWith(
    fetch(req)
      .then(res => {
        if (res && res.ok && res.type === 'basic') {
          const copy = res.clone();
          caches.open(VERSION).then(cache => cache.put(req, copy));
        }
        return res;
      })
      .catch(() => caches.match(req).then(hit => hit || caches.match('./index.html')))
  );
});
