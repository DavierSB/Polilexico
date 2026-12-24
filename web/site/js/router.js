import { overrideWith } from "./theme.js";
import { afterDialog } from "./dialogBack.js";

let routes = {};
let cleanup = null;
let shown = 0;
let shownHash = null;

export function start(table) {
  routes = table;
  window.addEventListener("hashchange", () => location.hash !== shownHash && show());
  show();
}

export function go(path, replaceCurrent = false) {
  if (afterDialog(() => go(path, replaceCurrent))) return;
  const target = "#/" + path;
  if (location.hash === target) return show();
  if (replaceCurrent) {
    history.replaceState({ depth: depth() }, "", target);
    return show();
  }
  history.pushState({ depth: depth() + 1 }, "", target);
  setTimeout(() => location.hash !== shownHash && show());
}

export function back(fallback = "") {
  if (afterDialog(() => back(fallback))) return;
  if (depth() > 0) history.back();
  else go(fallback, true);
}

export function home() {
  if (afterDialog(home)) return;
  const steps = depth();
  if (!steps) return go("", true);
  addEventListener("popstate", () => location.hash.replace(/^#\/?/, "") && go("", true), { once: true });
  history.go(-steps);
}

function depth() {
  return history.state?.depth ?? 0;
}

function show() {
  const turn = ++shown;
  shownHash = location.hash;
  const [name, ...rest] = location.hash.replace(/^#\/?/, "").split("/");
  const screen = routes[name] ?? routes[""];
  leave();
  overrideWith(null);
  const app = document.getElementById("app");
  app.replaceChildren();
  window.scrollTo(0, 0);
  const done = screen(app, rest.map(decodeURIComponent)) ?? null;
  if (turn === shown) cleanup = done;
  else done?.();
}

function leave() {
  const previous = cleanup;
  cleanup = null;
  previous?.();
}
