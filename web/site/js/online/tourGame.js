import { h, replace } from "../dom.js";
import { back } from "../router.js";
import { gameView } from "../classic/view.js";
import { announceEnd, resultPanel } from "../classic/ending.js";
import { bareHead } from "../parts.js";
import { request, token } from "./api.js";
import { photoUrl, seatProfile } from "./profile.js";
import { RemoteSession } from "./remote.js";

const REFRESH_MS = 15000;

export function tourGameScreen(app, [tourId, gameId]) {
  const ui = { holder: h("div.screen"), view: null, session: null, save: null };
  app.append(ui.holder);
  replace(ui.holder, h("div.card.empty-card", {}, h("p", {}, "Cargando la partida…")));
  const refresh = () => load(ui, tourId, gameId);
  refresh();
  const timer = setInterval(refresh, REFRESH_MS);
  return () => (clearInterval(timer), ui.view?.destroy(), ui.session?.close());
}

async function load(ui, tourId, gameId) {
  try {
    show(ui, await fetchGame(tourId, gameId));
  } catch (e) {
    if (!ui.view) replace(ui.holder, failed(e.message));
  }
}

async function fetchGame(tourId, gameId) {
  const query = `tour=${encodeURIComponent(tourId)}&id=${encodeURIComponent(gameId)}`;
  return request("GET", "/tournament/game?" + query, null, await token());
}

function failed(text) {
  return [bareHead("Partida del torneo"), h("div.card.empty-card", {}, h("p", {}, text))];
}

function show(ui, snap) {
  if (snap.save === ui.save) return;
  ui.save = snap.save;
  if (ui.session) return ui.session.replace(snap.save);
  ui.session = new RemoteSession(snap.save, { guest: false, watching: true, remote: null });
  ui.view = gameView(ui.session, viewOptions(ui.session, snap));
  replace(ui.holder, ui.view.el);
}

function viewOptions(session, snap) {
  const recorded = { recorded: () => session.watchedRecord() };
  return {
    me: side(snap, 0),
    opponent: side(snap, 1),
    watching: true,
    thinkingText: "pensando…",
    memory: null,
    exit: () => back(),
    resign: null,
    adjourn: null,
    onEnd: (state, names) => announceEnd(state, names, { watching: true }, recorded),
    endPanel: (state, names) => resultPanel(state, names, { watching: true }, { ...recorded, menu: () => back() }),
  };
}

function side(snap, i) {
  const name = snap.names[i];
  const country = snap.countries[i];
  return { name, country, photo: photoUrl(name, country), profile: seatProfile };
}
