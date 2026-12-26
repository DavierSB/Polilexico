import { h, replace } from "../dom.js";
import { drawChanged, thisMinute } from "../drawChanged.js";
import { go } from "../router.js";
import { nameFlag, formatClock, flag } from "../parts.js";
import { icon } from "../icons.js";
import { openDialog, actions } from "../dialogs.js";
import { account, logOut } from "./api.js";
import { online } from "./client.js";
import { onPresence } from "./presence.js";
import { photoAvatar, profileDialog } from "./profile.js";
import { onlineGames, smallGameCard, tickLiveChips } from "./gameCards.js";
import { watchTours, highlighted, pointsText, myPlayed, TOUR_MAX } from "./tours.js";
import { isCorrespondence, verdictFor, deadlineLabel, DEFAULT_DEADLINE } from "./correspondence.js";
import { roomRoute, watchGame, resumeWith, reopen, challenge } from "./lobby.js";
import { scrollRow, WIDE } from "../scrollRow.js";
import { deskFrame, offerTile, watchTile } from "./deskLobby.js";

const OFFERS_SHOWN = 2;
const OTHERS_SHOWN = 3;
const MIN_SCALE = 0.6;
const TICK_MS = 1000;
const REDRAW_MS = 60_000;
const DESK_TOURS = 2;
const STACKED = ["status", "offers", "games", "others", "people", "tours"];
const wide = matchMedia(WIDE);
const peopleSeed = (Math.random() * 2 ** 31) | 0;

export function classicLobby(duplicate, toLocal) {
  if (!account()) return noProfileCard();
  const ui = { duplicate, toLocal, tours: [], sections: h("div.lobby-fit"), bottom: h("div.lobby-bottom") };
  const el = h("div.classic-lobby", {}, h("div.lobby-fit-box", {}, ui.sections), ui.bottom);
  online.acquire();
  const redraw = () => draw(online, ui);
  const stop = online.subscribe(redraw);
  const stopTours = watchTours((r) => ((ui.tours = (r.list ?? []).filter((t) => t.state !== "ended")), redraw()));
  const fit = new ResizeObserver(() => fitSections(ui));
  fit.observe(ui.sections.parentElement);
  wide.addEventListener("change", redraw);
  const ticker = setInterval(() => tickLiveChips(ui.sections), TICK_MS);
  const slow = setInterval(redraw, REDRAW_MS);
  return { el, destroy: () => (stop(), stopTours(), fit.disconnect(), wide.removeEventListener("change", redraw), clearInterval(ticker), clearInterval(slow), online.release()) };
}

function noProfileCard() {
  const count = h("span.muted");
  const el = h("div.no-profile-card", {}, h("span.glyph-big", {}, "👥"), h("b", {}, "Jugar en línea"), count,
    h("button.btn.block", { onclick: () => go("cuenta") }, "Crear perfil"));
  const stop = onPresence((n) => {
    count.textContent = n > 0 ? (n === 1 ? "1 persona conectada" : `${n} personas conectadas`) : "";
    count.classList.toggle("hidden", !(n > 0));
  });
  return { el, destroy: stop };
}

function draw(c, ui) {
  const room = roomRoute(c);
  const inRoom = !!room && !c.ended && !c.finished();
  if (inRoom && c.parked !== c.room.id) return go(room);
  const offers = offersOf(c);
  const games = onlineGames(c.lobby);
  const others = othersGames(c);
  const people = shuffledPeople(othersPeople(c));
  const found = { inRoom, room, offers, games, others, people };
  const changed = drawSections(c, ui, found);
  const bottomChanged = drawChanged(ui.bottom, ui.duplicate || people, () => bottomButton(ui, people));
  verdictNotice(c);
  if (changed || bottomChanged) fitSections(ui);
}

function bottomButton(ui, people) {
  if (ui.duplicate) return h("button.btn.block", { onclick: () => go("crear-duplicada") }, "Crear duplicada");
  return randomRivalButton(people);
}

function drawSections(c, ui, found) {
  const reframed = frameSections(ui);
  const parts = { status: statusPart(c, found), ...(ui.wide ? deskParts : stackedParts)(c, ui, found) };
  const changed = Object.entries(parts).filter(([name, [data, build]]) => drawChanged(ui.slots[name], data, build));
  return reframed || changed.length > 0;
}

function frameSections(ui) {
  if (ui.slots && ui.wide === wide.matches) return false;
  ui.wide = wide.matches;
  const { el, slots } = ui.wide ? deskFrame() : stackedFrame();
  ui.slots = slots;
  replace(ui.sections, el);
  return true;
}

function stackedFrame() {
  const slots = Object.fromEntries(STACKED.map((name) => [name, h("div.lobby-slot")]));
  return { el: Object.values(slots), slots };
}

function statusPart(c, { inRoom, room }) {
  return [[c.refused, c.status, inRoom, room], () => lobbyStatus(c, inRoom, room)];
}

function stackedParts(c, ui, { offers, games, others, people }) {
  const quiet = !offers.length && !games.length && !others.length;
  return {
    offers: [offers, () => offersSection(c, offers)],
    games: [[games, thisMinute()], () => gamesSection(games)],
    others: [others, () => othersSection(c, others)],
    people: [[people, quiet], () => peopleSection(people, quiet, ui.toLocal)],
    tours: [ui.tours, () => toursSection(ui.tours)],
  };
}

function deskParts(c, ui, { offers, games, others, people }) {
  return {
    games: [[offers, games, others, thisMinute()], () => deskGames(c, offers, games, others)],
    people: [people, () => peopleSection(people, true, ui.toLocal)],
    tours: [ui.tours, () => [toursHead(ui.tours), ui.tours.slice(0, DESK_TOURS).map(compactTour)]],
  };
}

function deskGames(c, offers, games, others) {
  const tiles = [
    ...offers.map((s) => offerTile(s, offerDetail(s), offerButton(c, s))),
    ...games.map((g) => smallGameCard(g, () => openOngoing(g))),
    ...others.map((g) => watchTile(g, () => watchGame(c, g.id))),
  ];
  return tiles.length ? [deskGamesHead(games, others), scrollRow(h("div.lobby-row", {}, tiles), "games")] : null;
}

function deskGamesHead(games, others) {
  const total = games.length + others.length;
  if (!total) return sectionHead("Ofertas de partidas");
  const title = `Partidas en curso (${total})`;
  return games.length ? myGamesHead(title, games) : sectionHead(title);
}

function myGamesHead(title, games) {
  return moreHead(title, games.filter((g) => g.myTurn).length, "Ver todas", () => go("partidas"));
}

function fitSections(ui) {
  const box = ui.sections.parentElement;
  ui.sections.style.zoom = "1";
  const room = box.clientHeight;
  const needed = ui.sections.scrollHeight;
  const scale = needed > room && room > 0 ? Math.max(MIN_SCALE, room / needed) : 1;
  ui.sections.style.zoom = String(scale);
}

function lobbyStatus(c, inRoom, room) {
  const status = c.refused ?? c.status;
  return [
    status ? h("span.label-medium.muted", {}, status) : null,
    c.refused ? h("button.btn", { onclick: () => (logOut(), go("cuenta/entrar")) }, "Entrar de nuevo") : null,
    inRoom ? h("button.btn.block.back-to-game", { onclick: () => ((c.parked = null), go(room)) }, "Volver a la partida") : null,
  ];
}

function offersOf(c) {
  const challenges = [...c.lobby.invites.filter((s) => s.mode !== "duplicate" && !s.resume), ...c.lobby.seeks.filter((s) => s.mode !== "duplicate" && s.mine && s.to)];
  return [...challenges, ...c.lobby.seeks.filter((s) => s.mode === "duplicate")];
}

function offersSection(c, offers) {
  if (!offers.length) return null;
  return [
    sectionHead("Ofertas de partidas"),
    offers.slice(0, OFFERS_SHOWN).map((s) => offerRow(c, s)),
    offers.length > OFFERS_SHOWN ? seeMore(offers.length - OFFERS_SHOWN, () => listDialog("Ofertas de partidas", () => offers.map((s) => offerRow(c, s)))) : null,
  ];
}

function offerRow(c, s) {
  const dup = s.mode === "duplicate";
  const sent = s.mine && !dup;
  const name = sent ? s.to : s.host;
  const country = sent ? "" : s.country;
  return h("div.offer-row", {}, photoAvatar(name, country, 40),
    h("div.grow.offer-text", {}, nameFlag(name, country), h("span.body-small.muted.two-lines", {}, offerDetail(s))), offerButton(c, s));
}

function offerDetail(s) {
  return s.mode === "duplicate" ? `Duplicada · ${seekDetail(s)}` : seekDetail(s);
}

function offerButton(c, s) {
  if (s.mine) return h("button.btn.outlined.offer-btn", { onclick: () => c.roomAction("cancel", s.id) }, "Cancelar");
  return h("button.btn.offer-btn", { onclick: () => c.accept(s) }, s.mode === "duplicate" ? "Jugar" : "Aceptar");
}

function seekDetail(s) {
  const dup = s.mode === "duplicate";
  if (s.resume && dup) return "Partida aplazada · duplicada";
  if (s.resume) return `Partida aplazada · ${classicTime(s)}`;
  if (dup) return `👥 ${s.players} en la sala · ${formatClock(s.turnMs)} por ronda`;
  const kind = s.void ? "Void" : "Single";
  if (s.mine && s.to) return `Reto a ${s.to} · ${classicTime(s)} · ${kind}`;
  return `Clásica · ${classicTime(s)} · ${kind}`;
}

function classicTime(s) {
  return s.untimed ? `Correspondencia · ${deadlineLabel(s.deadlineMs || DEFAULT_DEADLINE)}` : `${formatClock(s.timeMs)} + ${formatClock(s.overtimeMs)}`;
}

function gamesSection(games) {
  if (!games.length) return null;
  return [
    myGamesHead(`Tus partidas (${games.length})`, games),
    scrollRow(h("div.lobby-row", {}, games.map((g) => smallGameCard(g, () => openOngoing(g)))), "games"),
  ];
}

function openOngoing(g) {
  if (g.live) return reopen(online, g.id);
  resumeWith(online, g.source);
}

function othersGames(c) {
  const me = account();
  const plays = (g) => (g.players ?? []).some((name, i) => name === me?.name && (g.countries?.[i] ?? "") === (me?.country ?? ""));
  return c.lobby.games.filter((g) => !plays(g)).sort((a, b) => (hashOf(a.id) ^ peopleSeed) - (hashOf(b.id) ^ peopleSeed));
}

function othersSection(c, games) {
  if (!games.length) return null;
  return [
    sectionHead(`Partidas en curso (${games.length})`),
    games.slice(0, OTHERS_SHOWN).map((g) => compactGameRow(c, g)),
    games.length > OTHERS_SHOWN ? seeMore(games.length - OTHERS_SHOWN, () => listDialog("Partidas en curso", () => games.map((g) => compactGameRow(c, g)))) : null,
  ];
}

export function compactGameRow(c, g) {
  const watch = () => watchGame(c, g.id);
  if (g.mode === "duplicate") return h("button.compact-game", { onclick: watch }, duplicateLine(g));
  if (g.players?.length !== 2) return h("button.compact-game", { onclick: watch }, h("span.grow.ellipsis", {}, (g.players ?? []).join("  vs  ")));
  const side = (i, end) => h("span", { class: "game-side-cell" + (end ? " end" : "") }, nameFlag(g.players[i], g.countries?.[i]));
  return h("button.compact-game", { onclick: watch },
    side(0, false),
    g.scores?.length === 2 ? h("b.game-score-cell", {}, `${g.scores[0]} – ${g.scores[1]}`) : null,
    side(1, true),
  );
}

function duplicateLine(g) {
  const round = g.leader ? g.round : 0;
  const i = g.players.indexOf(g.leader);
  const summary = !round ? [h("b", {}, "Ronda 1"), `  ·  ${g.players.length} jugadores`]
    : g.tied > 1 ? [h("b", {}, `Ronda ${round}`), "  ·  ", h("b.accent", {}, `${g.tied} empatados`)]
    : [h("b", {}, `Ronda ${round}`), "  ·  gana ", h("b.accent.ellipsis.leader-name", {}, g.leader), ` ${flag(g.countries?.[i] ?? "")}`];
  return [h("span.grow.dup-summary", {}, summary), h("b.dup-efficiency", {}, round ? `${g.efficiency} %` : "–")];
}

function othersPeople(c) {
  const me = account();
  return c.lobby.people.filter((p) => !(p.name === me?.name && p.country === me?.country));
}

function shuffledPeople(people) {
  const key = (p) => hashOf(p.name.toLowerCase() + "|" + p.country) ^ peopleSeed;
  return [...people].sort((a, b) => !!a.playing - !!b.playing || key(a) - key(b));
}

function hashOf(text) {
  let x = 0;
  for (const ch of text) x = (Math.imul(x, 31) + ch.codePointAt(0)) | 0;
  return x;
}

function peopleSection(people, alone, toLocal) {
  if (!people.length && !alone) return null;
  return [
    sectionHead(`Conectados (${people.length})`),
    people.length ? scrollRow(h("div.lobby-row", {}, people.map(personCard)), "people") : nobodyCard(toLocal),
  ];
}

function personCard(p) {
  const open = () => profileDialog(p);
  return h("div.person-card", { role: "button", tabindex: 0, onclick: open },
    photoAvatar(p.name, p.country, 44),
    nameFlag(p.name, p.country),
    h(p.playing ? "button.btn.outlined.person-btn" : "button.btn.person-btn", { onclick: (e) => (e.stopPropagation(), open()) }, p.playing ? "Ver" : "Retar"),
  );
}

function nobodyCard(toLocal) {
  return h("div.nobody-card", {},
    h("span.nobody-icon", {}, icon("people", 32)),
    h("b.grow", {}, "No hay nadie en línea"),
    h("button.btn.nobody-btn", { onclick: toLocal }, "Jugar contra un bot"),
  );
}

function toursSection(tours) {
  return [
    toursHead(tours),
    tours.length ? scrollRow(h("div.lobby-row", {}, tours.map(compactTour)), "tours") : null,
  ];
}

function toursHead(tours) {
  return moreHead(`Torneos (${tours.length})`, null, "Ver todos", () => go("torneos"));
}

function compactTour(t) {
  const lit = highlighted(t);
  return h("div", { class: "compact-tour" + (lit ? " lit" : ""), role: "button", tabindex: 0, onclick: () => go("torneo/" + encodeURIComponent(t.id)) },
    h("span.tour-icon", {}, icon("trophy", 22)),
    h("div", {}, h("b.compact-tour-name", {}, t.name), h("span", { class: "label-medium " + (lit ? "primary-text" : "muted") }, tourShort(t))),
  );
}

function tourShort(t) {
  const ended = t.state === "ended";
  const open = t.state === "open";
  if (ended && t.champion) return `🏆 ${t.champion}`;
  if (t.joined && t.myPlace > 0 && t.players >= 4 && !myPlayed(t)) return `${t.myLeft ?? 0} por jugar`;
  if (t.joined && t.myPlace > 0 && t.players >= 4) return `${t.myPlace}.º · ${pointsText(t.myPoints ?? 0)} pts`;
  if (open && t.joined) return `Inscrito · ${t.players}/${TOUR_MAX}`;
  if (open && !t.test) return `${t.players}/${TOUR_MAX} · Inscribirme ›`;
  if (t.test) return `Prueba · ${t.players} jugadores`;
  return `${t.players} jugadores`;
}

function sectionHead(title) {
  return h("span.lobby-head.label-large", {}, title);
}

function moreHead(title, mine, more, onMore) {
  return h("div.lobby-more", { role: "button", tabindex: 0, onclick: onMore },
    h("span.label-large", {}, title),
    mine > 0 ? [h("span.muted", {}, "  ·  "), h("span.label-medium.muted", {}, h("b.primary-text", {}, String(mine)), " te toca")] : null,
    h("span.grow"),
    h("span.label-large.primary-text", {}, `${more} ›`),
  );
}

function seeMore(hidden, onClick) {
  return h("button.btn.outlined.block.see-more", { onclick: onClick }, `Ver más (${hidden})`);
}

function listDialog(title, rows) {
  openDialog((close) => {
    const list = h("div.stack.dialog-list", {}, rows());
    list.addEventListener("click", (e) => e.target.closest("button") && close());
    return [h("h2", {}, title), list, actions(h("button.text-btn", { onclick: close }, "Cerrar"))];
  }, { wide: true });
}

function randomRivalButton(people) {
  const free = people.filter((p) => !p.playing);
  return h("button.btn.block", { disabled: !free.length, onclick: () => challenge(free[Math.floor(Math.random() * free.length)]) }, "Jugar contra rival al azar");
}

const VERDICTS = {
  win: ["¡Ganaste!", "se adjudicó a tu favor."],
  loss: ["Perdiste", "se adjudicó en tu contra."],
  void: ["Partida anulada", "se anuló al pasar los 3 días."],
};
let verdictShown = null;

function verdictNotice(c) {
  const a = c.lobby.adjourned.find((x) => x.result);
  if (!a || verdictShown === a.id) return;
  verdictShown = a.id;
  const [title, text] = isCorrespondence(a) ? verdictFor(a) : adjudication(a);
  openDialog((close) => [
    h("div.resume-icon", {}, photoAvatar(a.opponent, a.country, 56)),
    h("h2.resume-title", {}, title),
    h("p", {}, text),
    actions(h("button.text-btn", { onclick: close }, "Entendido")),
  ], { onClose: () => c.seen(a.id) });
}

function adjudication(a) {
  const [title, text] = VERDICTS[a.result] ?? VERDICTS.void;
  return [title, `Tu partida aplazada con ${a.opponent} ${flag(a.country)} ${text}`];
}
