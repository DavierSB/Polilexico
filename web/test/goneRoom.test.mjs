const memory = new Map();
const storage = { getItem: (k) => memory.get(k) ?? null, setItem: (k, v) => memory.set(k, v), removeItem: (k) => memory.delete(k) };
const GAPS = { [Symbol.toPrimitive]: () => "", [Symbol.iterator]: function* () {}, then: undefined };
const anything = () => new Proxy(function () {}, { get: (_, k) => (k in GAPS ? GAPS[k] : anything()), apply: anything, construct: anything, set: () => true });
Object.assign(globalThis, {
  localStorage: storage, sessionStorage: storage, document: anything(), window: globalThis, addEventListener() {},
  location: { search: "", origin: "x", hash: "", href: "http://x/", pathname: "/" }, history: { state: null, replaceState() {}, pushState() {} },
  matchMedia: () => ({ matches: false, addEventListener() {} }), Worker: class { postMessage() {} addEventListener() {} },
  HTMLElement: class {}, Node: class {}, Audio: class {}, Image: class {}, requestAnimationFrame() {},
});
const { online, GAME_GONE } = await import("../site/js/online/client.js");

const ROOM = { t: "room", code: "t-1", mode: "classic", name: "Ana", host: "Ana", players: ["Ana", "Eva"], first: true, untimed: true };
const LOBBY = { t: "lobby" };

function reconnect(...events) {
  const sent = [];
  online.reset();
  online.link = { send: (m) => (sent.push(m.t), true), sendSure: () => true, takeUnconfirmed: () => [], close() {} };
  [ROOM, { t: "welcome" }, ...events].forEach((e) => online.handle(e));
  return sent;
}

function leaving(...events) {
  const sent = reconnect(...events);
  online.leave();
  return sent.join();
}

const checks = {
  salaDespuesDeLista: (reconnect(LOBBY, ROOM), online.ended === null && online.seated()),
  salaPerdida: (reconnect(LOBBY), online.ended === GAME_GONE),
  salirDeSalaPerdidaNoAbandona: leaving(LOBBY) === "",
  salirDeSalaCerradaNoAbandona: leaving(ROOM, LOBBY, { t: "closed", reason: "Entraste desde otro dispositivo." }) === "",
  cierreAjenoSeConserva: (reconnect({ t: "closed", reason: "Cerrada." }, ROOM), online.ended === "Cerrada."),
  abandonarDeVerdad: leaving(LOBBY, ROOM) === "leave",
};
const fails = Object.entries(checks).filter(([, ok]) => !ok).map(([name]) => name);
console.log(`sala perdida: ${fails.length ? "falla " + fails.join(", ") : "ok"}`);
process.exit(fails.length ? 1 : 0);
