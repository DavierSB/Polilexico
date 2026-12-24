import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import { spawn } from "node:child_process";
import { fileURLToPath } from "node:url";

const here = path.dirname(fileURLToPath(import.meta.url));
const [siteDir, legacyDir, serverBin, gamesDir, outDir] = process.argv.slice(2);
const PORTS = { site: 8961, old: 8962, api: 8963, evil: 8964, chrome: 8965 };
const HOME = `http://localhost:${PORTS.site}/`;
const OLD = `http://127.0.0.1:${PORTS.old}/`;
const API = `http://localhost:${PORTS.api}`;
const EVIL = `http://localhost:${PORTS.evil}/`;
const SWAPS = [["https://polilexico.github.io/", OLD], ["https://polilexico1.onrender.com", API], ["https://polilexico.com/", HOME], ["https://polilexico.com", HOME.slice(0, -1)]];
const TYPES = { ".html": "text/html", ".js": "text/javascript", ".css": "text/css", ".svg": "image/svg+xml", ".json": "application/json", ".wasm": "application/wasm" };
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const samples = fs.readdirSync(gamesDir).map((f) => fs.readFileSync(path.join(gamesDir, f), "utf8"));
const flags = { oldDown: false, apiDown: false, holdPut: 0, holdProbe: 0, broken: 0 };
const children = [];
const results = [];

function serve(root, port, down) {
  return http.createServer((req, res) => {
    if (down()) return req.socket.destroy();
    const url = new URL(req.url, "http://x");
    if (flags.broken > 0 && url.pathname.endsWith("/js/dom.js")) return flags.broken--, req.socket.destroy();
    res.setHeader("Access-Control-Allow-Origin", "*");
    if (url.pathname === "/blank.html") return res.setHeader("Content-Type", "text/html"), res.end("<!doctype html>");
    const asked = path.join(root, url.pathname.endsWith("/") ? url.pathname + "index.html" : url.pathname);
    const file = fs.existsSync(asked) ? asked : path.join(root, "404.html");
    if (!fs.existsSync(file)) return (res.statusCode = 404), res.setHeader("Content-Type", "text/html"), res.end("no existe");
    if (file !== asked) res.statusCode = 404;
    res.setHeader("Content-Type", TYPES[path.extname(file)] ?? "application/octet-stream");
    const text = /\.(html|js)$/.test(file) ? SWAPS.reduce((t, [a, b]) => t.replaceAll(a, b), fs.readFileSync(file, "utf8")) : fs.readFileSync(file);
    res.end(text);
  }).listen(port);
}

function proxy(port, target) {
  return http.createServer(async (req, res) => {
    if (flags.apiDown) return req.socket.destroy();
    if (req.url === "/transfer") await sleep(flags.holdProbe);
    if (req.method === "PUT") {
      puts.push(Number(req.headers["content-length"]));
      await sleep(flags.holdPut);
    }
    const out = http.request({ port: target, path: req.url, method: req.method, headers: req.headers }, (r) => (res.writeHead(r.statusCode, r.headers), r.pipe(res)));
    out.on("error", () => res.destroy());
    req.pipe(out);
  }).listen(port);
}
const puts = [];

let socket;
let lastId = 0;
const waiting = new Map();
const urls = new Map();

function send(method, params = {}, sessionId) {
  const id = ++lastId;
  socket.send(JSON.stringify({ id, method, params, sessionId }));
  return new Promise((resolve, reject) => waiting.set(id, { resolve, reject, method }));
}

function heard(event) {
  const m = JSON.parse(event.data);
  if (m.id) {
    const w = waiting.get(m.id);
    waiting.delete(m.id);
    return m.error ? w.reject(new Error(w.method + ": " + m.error.message)) : w.resolve(m.result);
  }
  if (m.method === "Page.frameNavigated" && !m.params.frame.parentId) urls.get(m.sessionId)?.push(m.params.frame.url + (m.params.frame.urlFragment ?? ""));
}

async function startChrome() {
  const profile = fs.mkdtempSync(path.join(outDir, "profile-"));
  children.push(spawn("google-chrome", ["--headless=new", `--remote-debugging-port=${PORTS.chrome}`, `--user-data-dir=${profile}`, "--no-first-run", "--disable-gpu", "about:blank"], { stdio: "ignore" }));
  for (let i = 0; i < 60; i++) {
    const info = await fetch(`http://127.0.0.1:${PORTS.chrome}/json/version`).then((r) => r.json()).catch(() => null);
    if (info) return open(info.webSocketDebuggerUrl);
    await sleep(250);
  }
  throw new Error("Chrome no arrancó");
}

function open(url) {
  socket = new WebSocket(url);
  socket.onmessage = heard;
  return new Promise((resolve) => (socket.onopen = resolve));
}

class Tab {
  static async open(context) {
    const tab = new Tab();
    tab.context = context ?? (await send("Target.createBrowserContext")).browserContextId;
    const { targetId } = await send("Target.createTarget", { url: "about:blank", browserContextId: tab.context });
    tab.target = targetId;
    tab.session = (await send("Target.attachToTarget", { targetId, flatten: true })).sessionId;
    urls.set(tab.session, []);
    await tab.send("Page.enable");
    await tab.send("Network.enable");
    await tab.send("Emulation.setDeviceMetricsOverride", { width: 412, height: 870, deviceScaleFactor: 1, mobile: true });
    return tab;
  }

  send(method, params) {
    return send(method, params, this.session);
  }

  get visited() {
    return urls.get(this.session);
  }

  async go(url) {
    this.visited.length = 0;
    await this.send("Page.navigate", { url });
  }

  async run(expression) {
    const r = await this.send("Runtime.evaluate", { expression, awaitPromise: true, returnByValue: true });
    if (r.exceptionDetails) throw new Error(r.exceptionDetails.exception?.description ?? r.exceptionDetails.text);
    return r.result.value;
  }

  async until(expression, ms = 25000) {
    const from = Date.now();
    while (Date.now() - from < ms) {
      if (await this.run(expression).catch(() => false)) return Date.now() - from;
      await sleep(40);
    }
    throw new Error("no llegó: " + expression + " en " + await this.run("location.href"));
  }

  ready() {
    return this.until(`location.origin + "/" === ${JSON.stringify(HOME)} && !document.querySelector(".intro") && document.querySelector("#app").childElementCount > 0`);
  }

  async visit(hash = "") {
    await this.go("about:blank");
    await sleep(50);
    const from = Date.now();
    await this.go(HOME + hash);
    await this.ready();
    return Date.now() - from;
  }

  async shot(name) {
    const { data } = await this.send("Page.captureScreenshot", { format: "png" });
    fs.writeFileSync(path.join(outDir, name), Buffer.from(data, "base64"));
  }

  async seed(origin, store, ids, chunk = 50) {
    await this.go(origin + "blank.html");
    await this.until(`location.pathname === "/blank.html" && document.readyState === "complete"`);
    await this.run(`Object.entries(${JSON.stringify(store)}).forEach(([k, v]) => localStorage.setItem("lexico." + k, JSON.stringify(v)))`);
    for (let i = 0; i < ids.length; i += chunk) await this.run(`(${putGames})(${JSON.stringify(ids.slice(i, i + chunk).map(game))})`);
  }

  state() {
    return this.run(`(${readAll})()`);
  }

  async close() {
    await send("Target.disposeBrowserContext", { browserContextId: this.context });
  }
}

function putGames(games) {
  return new Promise((resolve, reject) => {
    const r = indexedDB.open("lexico-records", 1);
    r.onupgradeneeded = () => r.result.createObjectStore("games", { keyPath: "id" });
    r.onsuccess = () => {
      const t = r.result.transaction("games", "readwrite");
      games.forEach((g) => t.objectStore("games").put(g));
      t.oncomplete = () => (r.result.close(), resolve(true));
      t.onabort = () => reject(t.error);
    };
  });
}

function readAll() {
  return new Promise((resolve) => {
    const store = Object.fromEntries(Object.keys(localStorage).filter((k) => k.startsWith("lexico.")).map((k) => [k.slice(7), JSON.parse(localStorage.getItem(k))]));
    const r = indexedDB.open("lexico-records", 1);
    r.onupgradeneeded = () => r.result.createObjectStore("games", { keyPath: "id" });
    r.onsuccess = () => {
      const all = r.result.transaction("games").objectStore("games").getAll();
      all.onsuccess = () => {
        r.result.close();
        resolve({ store, games: all.result.map((g) => [g.id, g.text.length, g.mark]), href: location.href, history: history.length, tabKeys: Object.keys(sessionStorage) });
      };
    };
  });
}

let mark = "vieja";
function game(id) {
  const text = samples[Number(id) % samples.length];
  return { id: String(id), text, gcg: "#player1 a\n", online: false, watched: false, finishedAt: Number(id), mark, summary: { Mode: "duplicate", MyScore: 300, OpponentScore: 500, Opponent: "Máster", Hits: 3, Bingos: 1, turns: 12, Outcome: "loss" } };
}

const ids = (from, n) => Array.from({ length: n }, (_, i) => String(from + i * 1000));
const OLD_IDS = 1790000000000;
const NEW_IDS = 1797500000000;
const list = (id, learned) => ({ id, name: id, created: 1, spec: "", members: ["a", "b", "c", "d"], learned, studied: 0, completions: 0, used: 1 });
const OLD_STORE = {
  savedGames: { vieja: { mode: "x", text: "v", setup: {}, updatedAt: 1 } },
  wordLists: [list("d-x", ["a", "b"]), list("solo-vieja", ["c"])],
  abandoned: { classic: 3 }, "sprintRecord.easy.1.3.true": 9, sounds: false,
};
const NEW_STORE = {
  savedGames: { nueva: { mode: "x", text: "n", setup: {}, updatedAt: 2 } },
  wordLists: [list("d-x", ["c"]), list("solo-nueva", ["d"])],
  abandoned: { classic: 1 }, "sprintRecord.easy.1.3.true": 12,
};

function check(name, ok, detail = "") {
  results.push([name, ok]);
  console.log(`${ok ? "ok   " : "FALLA"} ${name}${detail ? " · " + detail : ""}`);
}

async function scenario(name, body) {
  const tab = await Tab.open();
  try {
    await body(tab);
  } catch (e) {
    check(name, false, e.message);
  }
  Object.assign(flags, { oldDown: false, apiDown: false, holdPut: 0, holdProbe: 0, broken: 0 });
  await tab.close();
}

const seeded = async (tab, oldStore, oldGames, newStore = {}, newGames = []) => {
  mark = "vieja";
  await tab.seed(OLD, oldStore, oldGames);
  mark = "nueva";
  await tab.seed(HOME, newStore, newGames);
};
const jumped = (tab) => tab.visited.some((u) => u.startsWith(OLD));
const retryNow = (tab) => tab.run(`localStorage.setItem("lexico.transfer", JSON.stringify({ ...JSON.parse(localStorage.getItem("lexico.transfer")), retryAt: 0 }))`);

async function signUp(name) {
  return fetch(API + "/signup", { method: "POST", body: JSON.stringify({ name, country: "CU", password: "secreta" }) }).then((r) => r.json());
}

const scenarios = {
  async quinientas(tab) {
    const session = await signUp("Viejo");
    const overlap = ids(OLD_IDS + 499_000, 1);
    await seeded(tab, { ...OLD_STORE, session: { ...session, expiresAt: 0 } }, ids(OLD_IDS, 500), NEW_STORE, [...ids(NEW_IDS, 6), ...overlap]);
    const times = [];
    const counts = [];
    let s;
    do {
      times.push(await tab.visit(times.length ? "" : "#/listas"));
      s = await tab.state();
      counts.push(s.games.length);
      if (times.length === 1) {
        check("500: dirección limpia y pantalla de origen", s.href === HOME + "#/listas" && !s.tabKeys.includes("lexico.tab.transfer"), s.href);
        check("500: listas, en curso y sesión en la primera visita", !!s.store.savedGames.vieja && !!s.store.savedGames.nueva && s.store.wordLists.length === 3 && s.store.wordLists.find((l) => l.id === "d-x").learned.length === 3 && s.store.session?.name === "Viejo");
      }
    } while (!s.store.transfer.done && times.length < 12);
    await tab.visit("#/en-linea");
    check("500: la sesión vieja se renueva sola", await tab.until(`JSON.parse(localStorage.getItem("lexico.session"))?.expiresAt > Date.now()`, 8000) >= 0);
    const marks = new Map(s.games.map(([id, , m]) => [id, m]));
    check("500: ninguna perdida ni duplicada", s.games.length === 506 && ids(OLD_IDS, 500).every((i) => marks.has(i)), `${counts.join(" → ")} partidas; visitas ${times.join(", ")} ms`);
    check("500: las nuevas intactas", [...ids(NEW_IDS, 6), ...overlap].every((i) => marks.get(i) === "nueva"));
    check("500: abandonadas y récords", s.store.abandoned.classic === 4 && s.store["sprintRecord.easy.1.3.true"] === 12 && s.store.sounds === false);
    const again = await tab.visit();
    check("500: terminado, no vuelve a saltar", !jumped(tab) && (await tab.state()).games.length === 506, `carga normal ${again} ms`);
    await retryNow(tab);
    await tab.run(`localStorage.removeItem("lexico.transfer")`);
    await tab.visit();
    const twice = await tab.state();
    check("repetido desde cero: no duplica partidas", twice.games.length === 506 && twice.store.wordLists.length === 3);
    await tab.seed(OLD, {}, []);
    const source = await tab.state();
    check("los datos viejos siguen en su sitio", source.games.length === 500 && !!source.store.session);
  },

  async cincuenta(tab) {
    await seeded(tab, OLD_STORE, ids(OLD_IDS, 50));
    const ms = await tab.visit();
    const s = await tab.state();
    check("50 partidas en una visita, sin sesión", s.games.length >= 40 && !s.store.session && jumped(tab), `${s.games.length} en ${ms} ms, historial ${s.history}`);
    const { entries } = await tab.send("Page.getNavigationHistory");
    check("historial sin direcciones raras", entries.every((e) => !e.url.includes(".04") && !e.url.startsWith(OLD + "traspaso")), entries.map((e) => e.url).join(" "));
  },

  async sesionNueva(tab) {
    await seeded(tab, { ...OLD_STORE, session: { name: "Vieja", refreshToken: "x", expiresAt: 0 } }, ids(OLD_IDS, 3), { session: { name: "Nueva", accessToken: "t", refreshToken: "y", expiresAt: Date.now() + 9e6 } });
    await tab.visit();
    const s = await tab.state();
    check("se respeta la sesión nueva", s.store.session?.name === "Nueva" && s.games.length === 3);
  },

  async nuevoUsuario(tab) {
    const count = puts.length;
    const ms = await tab.visit();
    const s = await tab.state();
    check("usuario nuevo: una sola vez", jumped(tab) && puts.length === count && s.href === HOME && s.store.transfer.done === true, `${ms} ms`);
  },

  async paginaViejaCaida(tab) {
    await seeded(tab, OLD_STORE, ids(OLD_IDS, 3), NEW_STORE, ids(NEW_IDS, 2));
    flags.oldDown = true;
    const ms = await tab.visit();
    let s = await tab.state();
    check("github.io caído: abre normal", !jumped(tab) && s.games.length === 2 && s.store.transfer.retryAt > Date.now(), `${ms} ms`);
    flags.oldDown = false;
    await tab.visit();
    check("espera antes de reintentar", !jumped(tab));
    await retryNow(tab);
    await tab.visit();
    s = await tab.state();
    check("reintento posterior completa", s.games.length === 5 && s.store.transfer.done);
  },

  async servidorCaido(tab) {
    await seeded(tab, OLD_STORE, ids(OLD_IDS, 3));
    flags.apiDown = true;
    const ms = await tab.visit();
    check("servidor caído: abre normal", !jumped(tab), `${ms} ms`);
  },

  async cortado(tab) {
    await seeded(tab, OLD_STORE, ids(OLD_IDS, 5), NEW_STORE, ids(NEW_IDS, 2));
    flags.holdPut = 60000;
    const ms = await tab.visit();
    let s = await tab.state();
    check("subida colgada: vuelve sola sin tocar lo nuevo", jumped(tab) && s.games.length === 2 && s.store.abandoned.classic === 1 && s.href === HOME, `${ms} ms`);
    flags.holdPut = 1500;
    await retryNow(tab);
    await tab.go("about:blank");
    await tab.go(HOME);
    await tab.until(`location.href.startsWith(${JSON.stringify(OLD)})`);
    await sleep(300);
    flags.holdPut = 0;
    const second = await Tab.open(tab.context);
    await tab.send("Page.navigate", { url: "about:blank" });
    await second.visit();
    s = await second.state();
    check("pestaña cerrada a mitad: lo nuevo intacto", s.games.length === 2 && s.store.abandoned.classic === 1);
    await retryNow(second);
    await second.visit();
    s = await second.state();
    check("después se completa sin sumar dos veces", s.games.length === 7 && s.store.abandoned.classic === 4 && s.store.transfer.done);
  },

  async atacante(tab) {
    await seeded(tab, { ...OLD_STORE, session: { name: "Víctima" } }, ids(OLD_IDS, 3));
    const count = puts.length;
    const link = `${OLD}traspaso/#${"a1".repeat(32)}.04${"b2".repeat(64)}.3000000.`;
    await tab.go(EVIL + "blank.html");
    await sleep(300);
    await tab.run(`location.href = ${JSON.stringify(link)}`);
    await sleep(100);
    await tab.ready();
    check("enlace de un atacante: no sube nada", !puts.slice(count).length || puts.length - count === 1 && jumped(tab) && (await tab.state()).store.transfer.done, `${puts.length - count} subidas`);
    const stolen = await fetch(`${API}/transfer/${"a1".repeat(32)}`);
    check("el atacante no puede recoger nada", stolen.status === 404);
  },

  async buscador(tab) {
    await tab.send("Network.setUserAgentOverride", { userAgent: "Mozilla/5.0 (Linux; Android 6.0.1; Nexus 5X Build/MMB29P) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0 Mobile Safari/537.36 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)" });
    await tab.visit();
    check("Googlebot no salta", !jumped(tab) && !(await tab.state()).store.transfer);
  },

  async enPartida(tab) {
    await seeded(tab, OLD_STORE, ids(OLD_IDS, 3));
    await tab.visit("#/partida");
    check("no salta desde una partida", !jumped(tab));
    await tab.go("about:blank");
    await tab.go(HOME + "#/sala-duplicada/x");
    await sleep(800);
    check("no salta desde una sala", !jumped(tab));
  },

  async enlacesViejos(tab) {
    await tab.go(OLD + "#/listas");
    await tab.ready();
    check("raíz vieja redirige conservando la pantalla", (await tab.state()).href === HOME + "#/listas");
    await tab.go(OLD + "org/");
    await tab.until(`location.href === ${JSON.stringify(HOME + "org/")}`, 5000);
    await tab.go(OLD + "otra/cosa");
    await tab.until(`location.href === ${JSON.stringify(HOME + "otra/cosa")}`, 5000);
    check("/org/ y rutas desconocidas redirigen", true);
  },

  async lenta(tab) {
    for (const [mbps, latency] of [[5, 80], [2, 150]]) {
      const slow = await Tab.open();
      await seeded(slow, OLD_STORE, ids(OLD_IDS, 120));
      await slow.visit("?server=" + encodeURIComponent(API));
      const bytes = (mbps * 1e6) / 8;
      await slow.send("Network.emulateNetworkConditions", { offline: false, latency, downloadThroughput: bytes, uploadThroughput: bytes });
      const plain = await slow.visit("?server=" + encodeURIComponent(API));
      const times = [];
      const counts = [];
      let s;
      do {
        times.push(await slow.visit());
        s = await slow.state();
        counts.push(s.games.length);
      } while (!s.store.transfer.done && times.length < 10);
      check(`red de ${mbps} Mbps y ${latency} ms`, s.games.length === 120, `sin traspaso ${plain} ms; con traspaso ${times.join(", ")} ms; ${counts.join(" → ")} partidas`);
      await slow.close();
    }
  },

  async pantallaDeCarga(tab) {
    await seeded(tab, OLD_STORE, ids(OLD_IDS, 3));
    flags.holdProbe = flags.holdPut = 1500;
    await tab.go(HOME);
    await tab.until(`!!document.querySelector(".intro") && document.fonts.status === "loaded"`);
    await sleep(500);
    await tab.shot("carga-nueva.png");
    await tab.until(`location.href.startsWith(${JSON.stringify(OLD)}) && !!document.querySelector(".intro")`);
    await sleep(500);
    await tab.shot("carga-vieja.png");
    const [a, b] = ["carga-nueva.png", "carga-vieja.png"].map((f) => fs.readFileSync(path.join(outDir, f)));
    check("la carga se ve idéntica en los dos dominios", a.equals(b));
    await tab.ready();
  },

  async moduloCortado(tab) {
    flags.broken = 4;
    const ms = await tab.visit();
    check("un módulo que no baja: se recupera sola", flags.broken === 0 && !(await tab.state()).tabKeys.includes("lexico.tab.bootTries"), `${ms} ms`);
    flags.broken = 1000;
    await tab.go("about:blank");
    await tab.go(HOME);
    await sleep(9000);
    const spent = 1000 - flags.broken;
    await sleep(4000);
    check("si nunca baja, deja de recargar", 1000 - flags.broken === spent, `${spent} intentos`);
  },

  async motor(tab) {
    await tab.visit();
    check("el motor arranca tras el salto", await tab.until(`performance.getEntriesByType("resource").some((r) => r.name.includes("/engine/"))`, 8000) >= 0);
    await tab.shot("inicio-nuevo.png");
    await tab.until(`navigator.serviceWorker.controller !== null`, 8000);
    await sleep(500);
    await tab.visit();
    await tab.send("Network.emulateNetworkConditions", { offline: true, latency: 0, downloadThroughput: -1, uploadThroughput: -1 });
    check("sin conexión sigue abriendo", await tab.visit() > 0);
  },
};

async function main() {
  const wanted = process.env.ONLY?.split(",") ?? Object.keys(scenarios);
  serve(siteDir, PORTS.site, () => false);
  serve(legacyDir, PORTS.old, () => flags.oldDown);
  serve(siteDir, PORTS.evil, () => false);
  proxy(PORTS.api, 8966);
  children.push(spawn(serverBin, [], { cwd: path.join(here, "../../server"), env: { ...process.env, PORT: "8966", SUPABASE_URL: "", SUPABASE_SECRET_KEY: "" }, stdio: "ignore" }));
  await startChrome();
  for (let i = 0; i < 80 && !(await fetch(API + "/transfer").catch(() => null))?.ok; i++) await sleep(250);
  for (const name of wanted) await scenario(name, scenarios[name]);
  const fails = results.filter(([, ok]) => !ok);
  console.log(`traspaso en Chrome: ${fails.length ? "fallan " + fails.length : "ok"} de ${results.length}`);
  return fails.length ? 1 : 0;
}

const code = await main().catch((e) => (console.error(e), 1));
children.forEach((c) => c.kill());
await sleep(500);
fs.readdirSync(outDir).filter((f) => f.startsWith("profile-")).forEach((f) => fs.rmSync(path.join(outDir, f), { recursive: true, force: true, maxRetries: 5 }));
process.exit(code);
