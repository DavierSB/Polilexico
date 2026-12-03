import { h } from "../dom.js";
import { nameFlag, flag } from "../parts.js";
import { photoAvatar } from "./profile.js";

export { DEFAULT_DEADLINE, deadlineLabel } from "./deadlines.js";

const HOUR = 3_600_000;
const DAY = 24 * HOUR;
const URGENT_MS = 2 * HOUR;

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
    play: () => `Jugó ${e.word} · ${e.points ?? 0} pts`,
    exchange: () => (e.tiles ? `Cambió ${e.tiles} fichas` : "Cambió fichas"),
    pass: () => "Pasó",
    timeout: () => "No jugó a tiempo, te toca",
  }[e.kind];
  return `${what ? what() : "Jugó"} · ${score}`;
}

export function correspondenceSection(games, open) {
  if (!games.length) return null;
  const sorted = [...games].sort((a, b) => (a.dueAt ?? 0) - (b.dueAt ?? 0));
  const mine = sorted.filter((a) => a.myTurn).length;
  return h("div.lobby-section", {},
    h("div.row.corr-head", {}, h("h3.side-title.grow", {}, "En curso"), mine ? h("span.muted.small", {}, h("b.accent", {}, mine), " te toca") : null),
    h("div.stack", {}, sorted.map((a) => corrCard(a, open))),
  );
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
  return h("div.corr-score", {},
    h("span", { class: mine > rival ? "lead" : "" }, mine), h("span.dash", {}, " – "), h("span", { class: rival > mine ? "lead" : "" }, rival));
}

export function verdictFor(a) {
  const who = `${a.opponent} ${flag(a.country)}`;
  const score = `Marcador: ${a.myScore ?? 0} – ${a.rivalScore ?? 0}.`;
  const title = a.result === "win" ? "¡Ganaste!" : a.result === "loss" ? "Perdiste" : "Empate";
  if (a.reason === "timeout") return [title, a.result === "win" ? `${who} no jugó a tiempo dos turnos seguidos. ${score}` : `No jugaste a tiempo dos turnos seguidos en tu partida con ${who}. ${score}`];
  if (a.reason === "resign") return [title, a.result === "win" ? `${who} se rindió. ${score}` : `Te rendiste en tu partida con ${who}. ${score}`];
  return [title, `Tu partida con ${who} terminó. ${score}`];
}
