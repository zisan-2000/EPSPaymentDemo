// Local static callback host only. No API, payment logic, request logging or project-file serving.
import http from 'node:http';
import { readFile } from 'node:fs/promises';

const callbackPaths = new Set(['/eps/success', '/eps/fail', '/eps/cancel']);
const fallback = '<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>EPS Sandbox Return</title><p>Return to EPSPaymentDemo to verify your saved payment. This page does not confirm payment status.</p></html>';
const server = http.createServer(async (request, response) => {
  const headers = {
    'Cache-Control': 'no-store',
    'Referrer-Policy': 'no-referrer',
    'X-Content-Type-Options': 'nosniff',
    'Content-Security-Policy': "default-src 'none'; frame-ancestors 'none'",
  };
  if (!['GET', 'HEAD'].includes(request.method)) {
    response.writeHead(405, { ...headers, Allow: 'GET, HEAD' }).end();
    return;
  }
  const path = new URL(request.url, 'http://localhost').pathname;
  if (path === '/.well-known/assetlinks.json') {
    try {
      const content = await readFile(new URL('./public/.well-known/assetlinks.json', import.meta.url));
      response.writeHead(200, { ...headers, 'Content-Type': 'application/json' });
      response.end(request.method === 'HEAD' ? undefined : content);
    } catch {
      response.writeHead(503, headers).end();
    }
  } else if (callbackPaths.has(path)) {
    response.writeHead(200, { ...headers, 'Content-Type': 'text/html; charset=utf-8' });
    response.end(request.method === 'HEAD' ? undefined : fallback);
  } else {
    response.writeHead(404, headers).end();
  }
});
server.listen(8765, '127.0.0.1', () => console.log('Static EPS callback host: 127.0.0.1:8765'));
