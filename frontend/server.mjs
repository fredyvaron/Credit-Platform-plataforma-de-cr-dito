import { createServer } from 'node:http';
import { randomBytes } from 'node:crypto';
import { createReadStream, existsSync, readFileSync, statSync } from 'node:fs';
import { extname, resolve, sep } from 'node:path';
import { Readable } from 'node:stream';

const port = Number(process.env.PORT ?? 8088);
const apiTarget = new URL(process.env.API_TARGET ?? 'http://localhost:8080');
const root = resolve(process.env.DIST_DIR ?? 'dist/credit-console/browser');
const indexPath = resolve(root, 'index.html');

if (!Number.isInteger(port) || port < 1 || port > 65535) {
  throw new Error('PORT debe ser un puerto válido.');
}

if (!existsSync(indexPath)) {
  throw new Error(`No se encontró ${indexPath}. Ejecute "npm run build" primero.`);
}

const indexTemplate = readFileSync(indexPath, 'utf8');
const noncePlaceholder = '__CSP_NONCE__';

const mimeTypes = new Map([
  ['.css', 'text/css; charset=utf-8'],
  ['.html', 'text/html; charset=utf-8'],
  ['.ico', 'image/x-icon'],
  ['.js', 'text/javascript; charset=utf-8'],
  ['.json', 'application/json; charset=utf-8'],
  ['.map', 'application/json; charset=utf-8'],
  ['.png', 'image/png'],
  ['.svg', 'image/svg+xml'],
  ['.webmanifest', 'application/manifest+json; charset=utf-8'],
  ['.woff', 'font/woff'],
  ['.woff2', 'font/woff2'],
]);

const hopByHopHeaders = new Set([
  'connection',
  'keep-alive',
  'proxy-authenticate',
  'proxy-authorization',
  'te',
  'trailer',
  'transfer-encoding',
  'upgrade',
]);

function securityHeaders(nonce) {
  return {
    'Content-Security-Policy': [
      "default-src 'self'",
      `script-src 'self' 'nonce-${nonce}'`,
      `style-src 'self' 'nonce-${nonce}'`,
      "img-src 'self' data:",
      "font-src 'self'",
      "connect-src 'self'",
      "manifest-src 'self'",
      "worker-src 'self'",
      "object-src 'none'",
      "base-uri 'self'",
      "form-action 'self'",
      "frame-ancestors 'none'",
    ].join('; '),
    'Cross-Origin-Opener-Policy': 'same-origin',
    'Cross-Origin-Resource-Policy': 'same-origin',
    'Permissions-Policy': 'camera=(), microphone=(), geolocation=(), payment=()',
    'Referrer-Policy': 'no-referrer',
    'X-Content-Type-Options': 'nosniff',
    'X-Frame-Options': 'DENY',
  };
}

function writeJson(response, status, payload, nonce) {
  const body = JSON.stringify(payload);
  response.writeHead(status, {
    ...securityHeaders(nonce),
    'Cache-Control': 'no-store',
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(body),
  });
  response.end(body);
}

function requestHeaders(request) {
  const headers = new Headers();
  for (const [name, value] of Object.entries(request.headers)) {
    if (
      value === undefined ||
      name === 'host' ||
      name === 'content-length' ||
      hopByHopHeaders.has(name)
    ) {
      continue;
    }
    if (Array.isArray(value)) {
      value.forEach((item) => headers.append(name, item));
    } else {
      headers.set(name, value);
    }
  }
  return headers;
}

async function proxy(request, response, nonce) {
  const incoming = new URL(request.url ?? '/', 'http://localhost');
  const target = new URL(apiTarget);
  target.pathname = `${apiTarget.pathname.replace(/\/+$/, '')}${incoming.pathname}`;
  target.search = incoming.search;
  const method = request.method ?? 'GET';
  const hasBody = method !== 'GET' && method !== 'HEAD';
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 30_000);

  try {
    const upstream = await fetch(target, {
      method,
      headers: requestHeaders(request),
      body: hasBody ? Readable.toWeb(request) : undefined,
      duplex: hasBody ? 'half' : undefined,
      redirect: 'manual',
      signal: controller.signal,
    });

    const headers = new Headers(upstream.headers);
    for (const name of [...hopByHopHeaders, 'content-encoding', 'content-length']) {
      headers.delete(name);
    }

    response.writeHead(upstream.status, {
      ...Object.fromEntries(headers),
      ...securityHeaders(nonce),
    });

    if (!upstream.body) {
      response.end();
      return;
    }
    Readable.fromWeb(upstream.body).pipe(response);
  } catch (error) {
    if (response.headersSent) {
      response.destroy();
      return;
    }
    const message =
      error instanceof Error && error.name === 'AbortError'
        ? 'El gateway no respondió a tiempo.'
        : 'No fue posible contactar el gateway.';
    console.error(`Proxy ${method} ${request.url}: ${message}`);
    if (!response.headersSent) {
      writeJson(response, 502, { message }, nonce);
    } else {
      response.destroy();
    }
  } finally {
    clearTimeout(timeout);
  }
}

function serveIndex(response, nonce, cacheControl) {
  const body = indexTemplate.replaceAll(noncePlaceholder, nonce);
  response.writeHead(200, {
    ...securityHeaders(nonce),
    'Cache-Control': cacheControl,
    'Content-Type': 'text/html; charset=utf-8',
    'Content-Length': Buffer.byteLength(body),
  });
  response.end(body);
}

function serveStatic(pathname, response, nonce) {
  let decoded;
  try {
    decoded = decodeURIComponent(pathname);
  } catch {
    writeJson(response, 400, { message: 'Ruta inválida.' }, nonce);
    return;
  }

  if (decoded.includes('\0')) {
    writeJson(response, 400, { message: 'Ruta inválida.' }, nonce);
    return;
  }

  const relative = decoded.replace(/^\/+/, '');
  const filePath = resolve(root, relative);
  if (filePath !== root && !filePath.startsWith(`${root}${sep}`)) {
    writeJson(response, 404, { message: 'Recurso no encontrado.' }, nonce);
    return;
  }

  if (filePath === root || !existsSync(filePath) || !statSync(filePath).isFile()) {
    if (decoded === '/' || !extname(decoded)) {
      serveIndex(response, nonce, 'no-store');
      return;
    }
    writeJson(response, 404, { message: 'Recurso no encontrado.' }, nonce);
    return;
  }

  const contentType = mimeTypes.get(extname(filePath).toLowerCase());
  if (!contentType) {
    writeJson(response, 404, { message: 'Recurso no encontrado.' }, nonce);
    return;
  }

  const immutableAsset =
    filePath !== indexPath &&
    filePath !== resolve(root, 'config.json') &&
    /-[A-Z0-9_-]{8,}\./.test(filePath);

  response.writeHead(200, {
    ...securityHeaders(nonce),
    'Cache-Control':
      filePath === indexPath || filePath === resolve(root, 'config.json')
        ? 'no-store'
        : immutableAsset
          ? 'public, max-age=31536000, immutable'
          : 'public, max-age=3600',
    'Content-Length': statSync(filePath).size,
    'Content-Type': contentType,
  });
  createReadStream(filePath).pipe(response);
}

const server = createServer((request, response) => {
  const nonce = randomBytes(16).toString('base64');
  let pathname = '/';

  try {
    pathname = new URL(request.url ?? '/', 'http://localhost').pathname;
  } catch {
    writeJson(response, 400, { message: 'Solicitud inválida.' }, nonce);
    return;
  }

  if (pathname === '/api' || pathname.startsWith('/api/')) {
    void proxy(request, response, nonce);
    return;
  }

  if (request.method !== 'GET' && request.method !== 'HEAD') {
    response.writeHead(405, {
      ...securityHeaders(nonce),
      Allow: 'GET, HEAD',
      'Cache-Control': 'no-store',
      'Content-Type': 'application/json; charset=utf-8',
    });
    response.end(JSON.stringify({ message: 'Método no permitido.' }));
    return;
  }

  // En beta se arranca con DEMO_AVAILABLE=false: la consola no ofrece el modo demostración.
  if (pathname === '/config.json' && process.env.DEMO_AVAILABLE === 'false') {
    writeJson(response, 200, { apiBaseUrl: '/api', demoAvailable: false }, nonce);
    return;
  }

  serveStatic(pathname, response, nonce);
});

server.listen(port, () => {
  console.log(`Consola disponible en http://localhost:${port}`);
  console.log(`API proxy /api -> ${apiTarget.origin}${apiTarget.pathname}`);
});

function shutdown() {
  server.close(() => process.exit(0));
}

process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
