import { h } from "../dom.js";
import { nameFlag, flag, formatClock } from "../parts.js";
import { photoAvatar } from "./profile.js";

export { DEFAULT_DEADLINE, deadlineLabel } from "./deadlines.js";

const HOUR = 3_600_000;
const DAY = 24 * HOUR;
const URGENT_MS = 2 * HOUR;
const LOW_MS = 60_000;
const RESULTS = { win: "Ganaste", loss: "Perdiste", draw: "Empate" };

export function isCorrespondence(a) {
  return !!a.untimed && !a.duplicate;
}

export function timeLeft(dueAt) {
  const ms = Math.max(0, dueAt - Date.now());
  if (ms >= 2 * DAY) return `${Math.floor(ms / DAY)} d`;
  if (ms >= 10 * HOUR) return `${Math.floor(ms / HOUR)} h`;
  if (ms >= HOUR) return `${Math.floor(ms / HOUR)} h ${Math.floor((ms % HOUR) / 60_000)} min`;
  return `${Math.max(1, Math.floor(ms / 60_000))} min`;
}

export function scoreLine(mine, rival) {
  return `tú ${mine ?? 0} – ${rival ?? 0}`;
}

export function moveText(e) {
  const score = scoreLine(e.scores?.[0], e.scores?.[1]);
  const what = {
    start: () => "Empezó la partida",
    end: () => RESULTS[e.reason] ?? "Terminó",
    play: () => `Jugó ${e.word} · ${e.points ?? 0} pts`,
    exchange: () => (e.tiles ? `Cambió ${e.tiles} fichas` : "Cambió fichas"),
    pass: () => "Pasó",
    timeout: () => "No jugó a tiempo, te toca",
  }[e.kind];
  return `${what ? what() : "Jugó"} · ${score}`;
}

export function correspondenceSection(games, live, open, openLive) {
  if (!games.length && !live.length) return null;
  const sorted = [...games].sort((a, b) => (a.dueAt ?? 0) - (b.dueAt ?? 0));
  const timed = [...live].sort((a, b) => !!a.result - !!b.result || !!b.myTurn - !!a.myTurn || (a.myMs ?? 0) - (b.myMs ?? 0));
  const mine = sorted.filter((a) => a.myTurn).length + timed.filter((g) => g.myTurn).length;
  return h("div.lobby-section", {},
    h("div.row.corr-head", {}, h("h3.side-title.grow", {}, "En curso"), mine ? h("span.muted.small", {}, h("b.accent", {}, mine), " te toca") : null),
    h("div.stack", {}, timed.map((g) => liveCard(g, openLive)), sorted.map((a) => corrCard(a, open))),
  );
}

function liveCard(g, open) {
  const bright = g.myTurn || g.result;
  return h("button", { class: "corr-card" + (bright ? " mine" : " wait"), onclick: () => open(g) },
    photoAvatar(g.opponent, g.country, 44),
    h("div.grow.corr-who", {}, h("div.ellipsis", {}, nameFlag(g.opponent, g.country)), h("div.row.corr-chips", {}, liveChip(g))),
    corrScore(g),
  );
}

function liveChip(g) {
  if (g.result) return h("span.corr-chip.turn", {}, RESULTS[g.result] ?? "Terminó");
  const chip = h("span.corr-chip");
  chip.dataset.left = String(g.myTurn ? g.myMs ?? 0 : g.rivalMs ?? 0);
  chip.dataset.at = String(g.at);
  chip.dataset.mine = g.myTurn ? "1" : "";
  showClock(chip, Date.now());
  return chip;
}

export function tickClocks(root) {
  const now = Date.now();
  root.querySelectorAll(".corr-chip[data-left]").forEach((chip) => showClock(chip, now));
}

function showClock(chip, now) {
  const left = Number(chip.dataset.left) - (now - Number(chip.dataset.at));
  const mine = !!chip.dataset.mine;
  chip.textContent = `${mine ? "Tu turno" : "Su turno"} · ${formatClock(left)}`;
  chip.className = "corr-chip" + (mine && left < LOW_MS ? " urgent" : mine ? " turn" : "");
}

function corrCard(a, open) {
  return h("button", { class: "corr-card" + (a.myTurn ? " mine" : " wait"), onclick: () => open(a) },
    photoAvatar(a.opponent, a.country, 44),
    h("div.grow.corr-who", {}, h("div.ellipsis", {}, nameFlag(a.opponent, a.country)), h("div.row.corr-chips", {}, chips(a))),
    corrScore(a),
  );
}

function chips(a) {
  const left = timeLeft(a.dueAt);
  const urgent = a.myTurn && a.dueAt - Date.now() < URGENT_MS;
  return [
    h("span", { class: "corr-chip" + (urgent ? " urgent" : a.myTurn ? " turn" : "") }, a.myTurn ? `Tu turno · ${left}` : `Su turno · ${left}`),
    a.warned ? h("span.corr-chip.warn", {}, "Último aviso") : null,
    a.fresh ? h("span.corr-chip", {}, "Nueva") : null,
  ];
}

function corrScore(a) {
  const mine = a.myScore ?? 0;
  const rival = a.rivalScore ?? 0;
  return h("div.corr-score", {}, h("span.lead", {}, mine), h("span.dash", {}, " – "), h("span", {}, rival));
}

export function verdictFor(a) {
  const who = `${a.opponent} ${flag(a.country)}`;
  const score = `Marcador: ${a.myScore ?? 0} – ${a.rivalScore ?? 0}.`;
  const title = a.result === "win" ? "¡Ganaste!" : a.result === "loss" ? "Perdiste" : "Empate";
  if (a.reason === "timeout") return [title, a.result === "win" ? `${who} no jugó a tiempo dos turnos seguidos. ${score}` : `No jugaste a tiempo dos turnos seguidos en tu partida con ${who}. ${score}`];
  if (a.reason === "resign") return [title, a.result === "win" ? `${who} se rindió. ${score}` : `Te rendiste en tu partida con ${who}. ${score}`];
  return [title, `Tu partida con ${who} terminó. ${score}`];
}
