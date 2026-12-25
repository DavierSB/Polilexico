import { h, replace } from "../dom.js";
import { screenHead, nameFlag, flag } from "../parts.js";
import { openDialog, actions } from "../dialogs.js";
import { tabRow } from "../screens/tabs.js";
import { tourDetail, tourAction, tourKind, pointsText, myPlayed, TOUR_MAX } from "./tours.js";
import { rulesButton, scheduleLine } from "./tourRules.js";
import { account } from "./api.js";
import { online } from "./client.js";
import { photoAvatar } from "./profile.js";
import { resumeWith, reopen } from "./lobby.js";
import { go } from "../router.js";

export function tournamentScreen(app, [id]) {
  const ui = { id, detail: null, tab: 0, busy: false, error: null, head: h("div"), body: h("div.tour-body") };
  app.append(h("div.screen.tour-screen", {}, ui.head, ui.body));
  online.acquire();
  draw(ui);
  load(ui);
  const stop = online.subscribe((c) => reloadOnChange(ui, c.lobby, c.tourTick ?? 0));
  return () => (stop(), online.release());
}

function reloadOnChange(ui, lobby, tick) {
  if (!lobby || (lobby === ui.lobby && tick === ui.tick)) return;
  const first = !ui.lobby;
  ui.lobby = lobby;
  ui.tick = tick;
  if (!first) load(ui);
}

async function load(ui) {
  try {
    ui.detail = await tourDetail(ui.id);
  } catch (e) {
    ui.error = e.message;
  }
  draw(ui);
}

function draw(ui) {
  replace(ui.head, screenHead(ui.detail?.name ?? "Torneo", "torneos", rulesButton(), optionsMenu(ui)));
  if (ui.detail) return replace(ui.body, tourBody(ui));
  replace(ui.body, ui.error ? h("p.error-text", {}, ui.error) : h("div.center-spinner", {}, h("div.spinner")));
}

function tourBody(ui) {
  const t = ui.detail;
  const list = h("div.tour-list");
  const tabs = tabRow(["Tabla", "Cuadro", "Partidas"], ui.tab, (i) => ((ui.tab = i), replace(list, tabContent(ui))));
  replace(list, tabContent(ui));
  return [summaryChips(t), scheduleLine(t), enrollButton(ui), tabs.el, list];
}

function summaryChips(t) {
  const stats = summaryStats(t).map(([value, label]) => h("span.tour-stat", {}, h("b", {}, value), h("small", {}, label)));
  return h("div.row.tour-summary", {}, h("div.tour-stats", {}, stats), h(`span.tour-chip.${statusOf(t)}`, {}, tourKind(t)));
}

function summaryStats(t) {
  const ended = t.state === "ended";
  if (t.joined && t.myPlace > 0 && t.players >= 4) return myStats(t, ended);
  if (ended && t.champion) return [["🏆", t.champion]];
  if (t.state === "open") return [[String(t.players), `de ${TOUR_MAX} inscritos`]];
  return [[String(t.players), "jugadores"]];
}

function myStats(t, ended) {
  const place = myPlayed(t) ? [[`${t.myPlace}.º`, "lugar"]] : [];
  const stats = [[pointsText(t.myPoints ?? 0), "ptos"], ...place];
  if (!ended) return [...stats, [String(t.myLeft ?? 0), "por jugar"]];
  return t.champion ? [...stats, ["🏆", t.champion]] : stats;
}

function statusOf(t) {
  if (t.test) return "test";
  if (t.state === "ended") return "ended";
  if (t.state === "open" && t.players < 4) return "open";
  return "playing";
}

function tabContent(ui) {
  if (ui.tab === 0) return standings(ui.detail.standings ?? [], account()?.name ?? "");
  if (ui.tab === 1) return crossTable(ui.detail);
  return matchList(ui.detail, account()?.name ?? "");
}

function enrollButton(ui) {
  const t = ui.detail;
  if (t.test && !t.joined) return h("button.btn.outlined.block", { onclick: () => notice("Estamos haciendo pruebas") }, "Inscribirme");
  if (t.state === "open" && !t.joined) return h("button.btn.block", { disabled: ui.busy, onclick: () => act(ui, "join") }, "Inscribirme");
  return null;
}

function optionsMenu(ui) {
  const t = ui.detail;
  if (!t || !t.joined || t.state !== "open" || t.players >= 4) return null;
  const menu = h("div.tour-menu", { hidden: true }, h("button", { onclick: () => ((menu.hidden = true), askWithdraw(ui, 1)) }, "Retirarse"));
  const toggle = () => (menu.hidden = !menu.hidden);
  return h("div.tour-options", {}, h("button.text-btn.tour-leave", { disabled: ui.busy, onclick: toggle }, "Opciones"), menu);
}

async function act(ui, action) {
  ui.busy = true;
  draw(ui);
  try {
    await tourAction(action, ui.id);
    ui.error = null;
  } catch (e) {
    ui.error = e.message;
  }
  ui.busy = false;
  load(ui);
}

function notice(text) {
  openDialog((close) => [h("p", {}, text), actions(h("button.text-btn", { onclick: close }, "Entendido"))]);
}

function askWithdraw(ui, step) {
  const next = () => (step === 1 ? askWithdraw(ui, 2) : act(ui, "leave"));
  openDialog((close) => [
    h("h2", {}, step === 1 ? "¿Seguro que deseas retirarte?" : "¿De verdad te retiras?"),
    h("p", {}, `Perderás tu plaza en ${ui.detail.name} y se borrarán tus partidas del torneo.`),
    actions(h("button.text-btn", { onclick: close }, "Cancelar"), h("button.btn.small", { onclick: () => (close(), next()) }, "Retirarme")),
  ]);
}

function standings(rows, me) {
  return [tableHead(), rows.map((r, i) => standingRow(i + 1, r, r.name === me))];
}

function tableHead() {
  return h("div.tour-row.tour-head", {},
    h("span.tour-place"), h("span.grow.tour-head-name", {}, "Jugador"),
    h("span.tour-cell", {}, "Pts"), h("span.tour-cell", {}, "SB"), h("span.tour-cell.wide", {}, "Dif"));
}

function standingRow(place, r, mine) {
  return h("div", { class: "tour-row tour-standing" + (mine ? " mine" : "") },
    h("b.tour-place", {}, String(place)),
    photoAvatar(r.name, r.country, 32),
    h("span.grow.row.tour-name-cell", {}, nameFlag(r.name, r.country), r.champion ? " 🏆" : null),
    h("b.tour-cell", {}, pointsText(r.points ?? 0)),
    h("span.tour-cell", {}, pointsText(r.berger ?? 0)),
    h("span.tour-cell.wide", {}, signed(r.spread ?? 0)),
  );
}

function signed(n) {
  return n > 0 ? `+${n}` : `${n}`;
}

function crossTable(detail) {
  const full = crossGrid(detail, false);
  requestAnimationFrame(() => full.scrollWidth > full.clientWidth && full.replaceWith(crossGrid(detail, true)));
  return full;
}

function crossGrid(detail, compact) {
  const players = detail.entrants ?? [];
  const games = detail.games ?? [];
  const cell = (row, col) => {
    if (col === row) return h("span.cross-cell.self");
    const points = pairPoints(games, row, col);
    return compact ? totalCell(points) : h("span.cross-cell", {}, points.map(gameBox));
  };
  const head = h("div.cross-row", {}, h("span.cross-name"), players.map((_, i) => h("b.cross-cell", {}, String(i + 1))));
  const rows = players.map((p, row) => h("div.cross-row", {},
    h("b.cross-name.ellipsis", {}, `${row + 1}. ${flag(p.country)} ${p.name}`),
    players.map((_, col) => cell(row, col)),
  ));
  return h("div", { class: "cross-table" + (compact ? " compact" : ""), style: `--cross-count:${players.length}` }, head, rows);
}

function totalCell(points) {
  const played = points.filter((p) => p !== "·");
  const total = played.reduce((sum, p) => sum + ({ 1: 1, "½": 0.5 }[p] ?? 0), 0);
  return h(`span.cross-cell.cross-total.${totalKind(total, played.length, points.length)}`, {}, played.length ? pointsText(total) : "·");
}

function totalKind(total, played, games) {
  if (!played) return "pending";
  const kind = total * 2 > played ? "win" : total * 2 < played ? "loss" : "even";
  return played === games ? kind : kind + " partial";
}

function pairPoints(games, row, col) {
  return games.filter((g) => (g.a === row && g.b === col) || (g.a === col && g.b === row)).sort((x, y) => x.leg - y.leg).map((g) => pointsOf(g, row));
}

function gameBox(points) {
  const kind = { 1: "win", 0: "loss", "½": "draw" }[points] ?? "pending";
  return h(`span.cross-game.${kind}`, {}, points);
}

function pointsOf(g, side) {
  if (!g.result) return "·";
  if (g.result === "none") return "½";
  return (g.result === "a") === (side === g.a) ? "1" : "0";
}

function matchList(detail, me) {
  const players = detail.entrants ?? [];
  const mine = players.findIndex((p) => p.name === me);
  const involves = (g) => g.a === mine || g.b === mine;
  const sorted = [...(detail.games ?? [])].sort((x, y) => !!x.result - !!y.result || involves(y) - involves(x));
  return sorted.map((g) => matchRow(g, players, involves(g), detail.id)).filter(Boolean);
}

function matchRow(g, players, mine, tourId) {
  const a = players[g.a];
  const b = players[g.b];
  if (!a || !b) return null;
  const own = mine && !g.result;
  const open = own ? () => openMatch(g.id) : g.view ? () => go(`partida-torneo/${tourId}/${g.id}`) : null;
  return h("button", { class: "tour-row tour-match" + (mine ? " mine" : ""), disabled: !open, onclick: open },
    h("span.grow", {}, nameFlag(a.name, a.country)),
    h("b", {}, `${g.scoreA ?? 0} – ${g.scoreB ?? 0}`),
    h("span.grow", {}, nameFlag(b.name, b.country)),
    h("span.label-small.muted", {}, matchState(g)),
  );
}

function matchState(g) {
  if (g.reason === "adjudicated") return "Adjudicada";
  if (g.result) return "Final";
  return g.leg === 2 ? "Vuelta" : "Ida";
}

function openMatch(id) {
  if (online.lobby.live.some((l) => l.id === id)) return reopen(online, id);
  const game = online.lobby.adjourned.find((a) => a.id === id);
  if (game) resumeWith(online, game);
}
