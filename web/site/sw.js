const SHELL = "lexico-shell-v1";
const HASHED = /\/app\/[0-9a-f]{10}\//;
const APP_PAGES = /^\/(index\.html)?$/;
const OWN_FILES = /^\/(app|engine|fonts|img|sounds)\/|^\/(favicon\.ico|apple-touch-icon\.png|manifest\.webmanifest)$/;
const APP_HTML = /app\/([0-9a-f]{10})\//;
const FRESH_FIRST = [/\/$/, /\/index\.html$/, /\/engine\/manifest\.json$/, /\/version\.json$/];

self.addEventListener("install", (e) => e.waitUntil(caches.open(SHELL).then((c) => c.add("./")).then(() => self.skipWaiting())));

self.addEventListener("activate", (e) => e.waitUntil(clearOld().then(() => self.clients.claim())));

self.addEventListener("fetch", (e) => {
  const url = new URL(e.request.url);
  if (!handled(e.request, url)) return;
  const fresh = e.request.mode === "navigate" || FRESH_FIRST.some((r) => r.test(url.pathname));
  e.respondWith(fresh ? networkFirst(e.request) : cacheFirst(e.request));
});

function handled(request, url) {
  if (request.method !== "GET" || url.origin !== location.origin) return false;
  if (request.mode === "navigate") return APP_PAGES.test(url.pathname);
  return OWN_FILES.test(url.pathname) && !url.pathname.includes("/engine/parts/");
}

async function clearOld() {
  const names = await caches.keys();
  await Promise.all(names.filter((n) => n.startsWith("lexico-shell-") && n !== SHELL).map((n) => caches.delete(n)));
}

async function networkFirst(request) {
  if (request.mode === "navigate") return openApp(request);
  const cache = await caches.open(SHELL);
  try {
    const response = await fetch(request, { cache: "no-cache" });
    if (response.ok) await cache.put(request, response.clone());
    return response;
  } catch {
    return (await cache.match(request)) ?? Response.error();
  }
}

async function openApp(request) {
  const cache = await caches.open(SHELL);
  const response = await fetch(request, { cache: "no-cache" }).catch(() => null);
  const html = response?.ok ? await response.clone().text().catch(() => "") : "";
  if (!APP_HTML.test(html)) return (await savedApp(cache)) ?? response ?? Response.error();
  await cache.put("./", response.clone());
  dropStaleApps(cache, html);
  return response;
}

async function savedApp(cache) {
  const saved = await cache.match("./");
  return saved && APP_HTML.test(await saved.clone().text()) ? saved : null;
}

async function cacheFirst(request) {
  const cache = await caches.open(SHELL);
  const hit = await cache.match(request);
  if (hit && HASHED.test(request.url)) return hit;
  const refresh = fetch(request).then((r) => (r.ok && cache.put(request, r.clone()), r));
  if (!hit) return refresh;
  refresh.catch(() => null);
  return hit;
}

async function dropStaleApps(cache, html) {
  const live = html.match(APP_HTML)?.[1];
  if (!live) return;
  const keys = await cache.keys();
  await Promise.all(keys.filter((k) => HASHED.test(k.url) && !k.url.includes(`/app/${live}/`)).map((k) => cache.delete(k)));
}
