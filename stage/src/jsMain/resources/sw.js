// Keeps a copy of every file of the game. The network comes first; the copy is used when there is none.
const NAME = 'off-script @VERSION@'

self.addEventListener('install', event => {
  event.waitUntil(
    fetch('files.json')
      .then(answer => answer.json())
      .then(files => caches.open(NAME).then(cache => cache.addAll(files)))
      .then(() => self.skipWaiting()),
  )
})

self.addEventListener('activate', event => {
  event.waitUntil(
    caches.keys()
      .then(names => Promise.all(names.filter(name => name.startsWith('off-script') && name !== NAME).map(name => caches.delete(name))))
      .then(() => self.clients.claim()),
  )
})

self.addEventListener('fetch', event => {
  if (event.request.method !== 'GET' || new URL(event.request.url).origin !== location.origin) return
  event.respondWith(
    fetch(event.request).catch(() =>
      caches.match(event.request, { ignoreSearch: true }).then(kept => kept ?? caches.match('./')),
    ),
  )
})
