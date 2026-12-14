// Keep authenticated pages and form submissions on the network.
self.addEventListener('fetch', event => {
    const request = event.request;
    if (request.mode !== 'navigate' || request.method !== 'GET') return;

    event.respondWith(fetch(request).catch(() => new Response(
        `<!doctype html><html lang="tr"><meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>DevirLab</title>
        <body style="font:18px system-ui;background:#f1eefc;color:#241b47;text-align:center;padding:15vh 1rem">
        <h1>DevirLab</h1><p>Sunucuya bağlanılamadı. Bağlantını kontrol et.</p>
        <a href="">Tekrar dene</a></body></html>`,
        {status: 503, headers: {'Content-Type': 'text/html; charset=utf-8'}}
    )));
});
