import { preferOnline } from "../modeTabs.js";
import { h } from "../dom.js";
import { drawChanged } from "../drawChanged.js";
import { go } from "../router.js";
import { nameFlag, formatClock } from "../parts.js";
import { openDialog, actions } from "../dialogs.js";
import { account } from "./api.js";
import { online } from "./client.js";
import { writeMessage } from "./messages.js";
import { photoAvatar, profileDialog } from "./profile.js";
import { load } from "../store.js";
import { blockedByGame } from "./involved.js";
import { deadlineLabel, DEFAULT_DEADLINE } from "./correspondence.js";

export function lobbyRoute() {
  return load("lobbyTab", "classic") === "duplicate" ? "duplicada" : "clasica";
}

export function lobbyScreen() {
  go(lobbyRoute(), true);
}

export function peopleDialog() {
  const body = h("div.stack.dialog-list");
  let stop = null;
  openDialog((close) => {
    online.acquire();
    stop = online.subscribe((c) => drawPeople(body, c, close));
    return [h("h2", {}, "Conectados"), body, actions(h("button.text-btn", { onclick: close }, "Cerrar"))];
  }, { onClose: () => (stop?.(), online.release()), wide: true });
}

function drawPeople(body, c, close) {
  const people = others(c);
  const games = c.lobby.games.map((g) => [g.id, g.players]);
  drawChanged(body, [people, games, c.lobby.adjourned], () => peopleList(c, people, close));
}

function others(c) {
  const me = account();
  return c.lobby.people.filter((p) => !(p.name === me?.name && p.country === me?.country));
}

export function watchGame(c, id) {
  c.watch(id);
  online.acquire();
  const done = () => (clearTimeout(timer), stop(), online.release());
  const timer = setTimeout(done, 15000);
  const stop = c.subscribe((cc) => {
    const route = cc.room?.watching ? roomRoute(cc) : null;
    if (route) (done(), go(route));
  });
}

export function roomRoute(c) {
  if (!c.room) return null;
  if (c.room.duplicate) return c.table || !c.room.watching ? "sala-duplicada" : null;
  return c.session || c.room.watching ? "sala" : null;
}


export function duplicateDetail(s) {
  if (s.resume) return "Partida aplazada · duplicada";
  return `👥 ${s.players} en la sala · ${formatClock(s.turnMs)} por ronda`;
}

function playerRow(name, country, detail, mine, ...buttons) {
  return h("div", { class: "player-row" + (mine ? " mine" : "") },
    h("button.avatar-btn.row.grow.identity", { "aria-label": `Perfil de ${name}`, onclick: () => profileDialog({ name, country, playing: false }) },
      photoAvatar(name, country, 40),
      h("div.grow.identity-text", {}, h("div", {}, nameFlag(name, country)), detail ? h("div.muted.small.ellipsis", {}, detail) : null)),
    h("div.row.row-actions", {}, buttons),
  );
}

function chatButton(p) {
  return h("button.icon-btn.chat-glyph", { "aria-label": `Escribir a ${p.name}`, onclick: () => writeMessage(p) }, "💬");
}

export function classicTime(s) {
  return s.untimed ? `Correspondencia · ${deadlineLabel(s.deadlineMs || DEFAULT_DEADLINE)}` : `${formatClock(s.timeMs)} + ${formatClock(s.overtimeMs)}`;
}

function peopleList(c, people, close) {
  if (!people.length) return h("div.empty-state", {}, h("span.glyph-big", {}, "👥"), h("span.empty-text", {}, "No hay nadie en línea."));
  return people.map((p) => personRow(c, p, close));
}

function personRow(c, p, close = () => {}) {
  const game = c.lobby.games.find((g) => g.players?.includes(p.name));
  const action = p.playing
    ? h("button.btn.small.outlined", { disabled: !game, onclick: () => (close(), watchGame(c, game.id)) }, "Ver")
    : challengeButton(c, p, close);
  return playerRow(p.name, p.country, null, false, chatButton(p), action);
}

function challengeButton(c, p, close) {
  const game = adjournedWith(c, p);
  if (game) return h("button.btn.small", { disabled: !!game.busy, onclick: () => (close(), resumeWith(c, game)) }, "Retomar");
  return h("button.btn.small", { onclick: () => (close(), challenge(p)) }, "Retar");
}

export function adjournedWith(c, p) {
  return c.lobby.adjourned.find((a) => !a.duplicate && !a.untimed && !a.result && a.opponent === p.name && a.country === p.country) ?? null;
}

export function resumeWith(c, game) {
  if (asksToResume(game)) return c.askResume(game);
  if (game.duplicate && blockedByGame()) return;
  preferOnline(game.duplicate ? "duplicate" : "classic");
  c.resumeAdjourned(game.id);
  go(game.duplicate ? "duplicada" : "clasica");
}

function asksToResume(game) {
  return game.opponent !== undefined && !game.duplicate && !game.untimed;
}

export function openGame(c, code) {
  if (c.isLive(code)) return reopen(c, code);
  resumeWith(c, { id: code });
}

export function reopen(c, id) {
  c.reopen(id);
  preferOnline("classic");
  go("clasica");
}

export function challenge(p) {
  go("buscar/" + encodeURIComponent(p.name) + "/" + p.country);
}
