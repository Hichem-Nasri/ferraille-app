self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', (event) => event.waitUntil(self.clients.claim()));

self.addEventListener('push', (event) => {
  event.waitUntil((async () => {
    let data = { title: 'Ferraille', body: 'Un client cherche une pièce. Ouvre Ferraille pour voir.', url: '/demandes' };
    try {
      const sub = await self.registration.pushManager.getSubscription();
      if (sub) {
        const res = await fetch('/api/push/inbox', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ endpoint: sub.endpoint }),
        });
        if (res.status === 200) {
          const json = await res.json();
          if (json && json.title) {
            data = json;
          }
        }
      }
    } catch (e) {
      data.url = data.url || '/demandes';
    }
    const isMessage = /^\/(messages|discussion)/.test(data.url || '') || /💬|💰|📞/.test(data.title || '');
    await self.registration.showNotification(data.title, {
      body: data.body,
      icon: '/icon-192.png',
      badge: '/icon-192.png',
      tag: data.url,
      renotify: true,
      silent: false,
      requireInteraction: isMessage,
      vibrate: isMessage ? [300, 120, 300, 120, 600] : [200, 100, 200],
      data: { url: data.url || '/demandes' },
    });
  })());
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  const url = (event.notification.data && event.notification.data.url) || '/demandes';
  event.waitUntil((async () => {
    const all = await self.clients.matchAll({ type: 'window', includeUncontrolled: true });
    for (const client of all) {
      if ('focus' in client) {
        await client.focus();
        if ('navigate' in client) {
          return client.navigate(url);
        }
        return undefined;
      }
    }
    return self.clients.openWindow(url);
  })());
});
