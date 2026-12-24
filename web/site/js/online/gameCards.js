import { h } from "../dom.js";
import { nameFlag, formatClock } from "../parts.js";
import { photoAvatar } from "./profile.js";
import { timeLeft } from "./correspondence.js";

const URGENT_WINDOW_MS = 2 * 3_600_000;
const RESULTS = { win: "Ganaste", loss: "Perdiste" };

export function ongoingOfAdjourned(a) {
  const pending = !a.result;
  return {
    id: a.id, rival: a.opponent, country: a.country, mine: a.myScore ?? 0, theirs: a.rivalScore ?? 0, myTurn: !!a.myTurn && pending,
    origin: originOf(a), dueAt: a.dueAt ?? 0, warned: !!a.warned, live: null, result: a.result ?? "", paused: !!a.duplicate || !a.untimed,
    scored: !a.duplicate, source: a,
  };
}

export function ongoingOfLive(l) {
  return {
    id: l.id, rival: l.opponent, country: l.country, mine: l.myScore ?? 0, theirs: l.rivalScore ?? 0, myTurn: !!l.myTurn && !l.result,
    origin: "⏱ Con tiempo", dueAt: 0, warned: false, live: l, result: l.result ?? "", paused: false, scored: true, source: l,
  };
}

function originOf(a) {
  if (a.tourName) return `🏆 ${a.tourName} · ${a.leg === 2 ? "vuelta" : "ida"}`;
  if (a.duplicate) return "Duplicada";
  if (a.untimed) return "✉ Correspondencia";
  return "⏱ Con tiempo";
}

export function ongoingOrder(games) {
  const key = (g) => [g.live === null, !!g.result, !g.myTurn, g.paused, g.dueAt];
  return [...games].sort((x, y) => compareKeys(key(x), key(y)));
}

function compareKeys(a, b) {
  for (let i = 0; i < a.length; i++) if (a[i] !== b[i]) return a[i] < b[i] ? -1 : 1;
  return 0;
}

export function onlineGames(lobby) {
  const available = (a) => !a.result && (a.online || a.untimed) && !a.busy;
  const adjourned = lobby.adjourned.filter((a) => !a.result && (!a.duplicate || available(a))).map(ongoingOfAdjourned);
  const live = lobby.live.filter((l) => !l.result).map(ongoingOfLive);
  return ongoingOrder([...live, ...adjourned]);
}

export function wideGameCard(g, onClick) {
  return gameShell(g, "wide", onClick,
    rivalFace(g, 44),
    h("div.grow.stack.game-card-who", {}, nameFlag(g.rival, g.country), h("div.game-chips", {}, turnChip(g), origin(g))),
    g.scored ? myScore(g.mine, g.theirs, 20) : null,
  );
}

export function smallGameCard(g, onClick) {
  return gameShell(g, "small", onClick,
    h("div.row.small-card-who", {}, rivalFace(g, 32), nameFlag(g.rival, g.country)),
    g.scored ? myScore(g.mine, g.theirs, 18) : null,
    h("div", {}, turnChip(g)),
    origin(g),
  );
}

function gameShell(g, kind, onClick, ...content) {
  const lit = g.myTurn || !!g.result;
  return h("button", { class: `game-card ${kind}${lit ? " lit" : ""}`, onclick: onClick }, content);
}

function rivalFace(g, size) {
  if (g.face) return g.face(size);
  return photoAvatar(g.rival, g.country, size);
}

function origin(g) {
  return h("span.label-medium.muted.ellipsis", {}, g.origin);
}

export function corrChip(text, kind = "") {
  return h("span", { class: "corr-chip" + (kind ? " " + kind : "") }, text);
}

function turnChip(g) {
  if (g.result) return corrChip(RESULTS[g.result] ?? "Empate", "turn");
  if (g.live) return liveClock(g.live);
  if (g.face) return corrChip("Tu turno", "turn");
  if (g.paused) return corrChip("Aplazada");
  return deadlineChip(g);
}

function deadlineChip(g) {
  const left = timeLeft(g.dueAt);
  const now = Date.now();
  if (g.myTurn && (g.warned || g.dueAt - now < URGENT_WINDOW_MS)) return corrChip(`Tu turno · ${left}`, "urgent");
  if (g.myTurn) return corrChip(`Tu turno · ${left}`, "turn");
  return corrChip(`Su turno · ${left}`);
}

function liveClock(l) {
  const chip = corrChip("", "live");
  chip.dataset.liveLeft = String(l.myTurn ? l.myMs ?? 0 : l.rivalMs ?? 0);
  chip.dataset.liveAt = String(l.at ?? Date.now());
  showLive(chip, Date.now());
  return chip;
}

function showLive(chip, now) {
  const left = Math.max(0, Number(chip.dataset.liveLeft) - (now - Number(chip.dataset.liveAt)));
  chip.textContent = `En vivo · ⏱ ${formatClock(Math.floor(left / 1000) * 1000)}`;
}

export function tickLiveChips(root) {
  const now = Date.now();
  root.querySelectorAll(".corr-chip[data-live-left]").forEach((chip) => showLive(chip, now));
}

export function myScore(mine, rival, size) {
  return h("b.my-score", { style: { fontSize: size + "px" } }, h("span.primary-text", {}, mine), h("span.muted", {}, " – "), String(rival));
}
