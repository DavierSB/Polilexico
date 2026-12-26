import { h } from "../dom.js";
import { drawChanged, thisMinute } from "../drawChanged.js";
import { go } from "../router.js";
import { sectionFrame, sectionNote, tabRow } from "./tabs.js";
import { online } from "../online/client.js";
import { account } from "../online/api.js";
import { onlineGames, wideGameCard, tickLiveChips } from "../online/gameCards.js";
import { resumeWith, reopen } from "../online/lobby.js";
import { listSaved, savedProgress } from "../savedGames.js";
import { listRecords } from "../records.js";
import { gameTitle, scoreText } from "../games/list.js";
import { bot, botPhoto } from "../classic/bots.js";

const TICK_MS = 1000;

export function gamesScreen(app) {
  const ui = { tab: null, bots: null, history: null, list: h("div.section-scroll") };
  const tabs = h("div");
  sectionFrame(app, "games", [tabs, ui.list]);
  const draw = () => {
    if (!ui.bots) return;
    const ongoing = [...(account() ? onlineGames(online.lobby) : []), ...ui.bots];
    if (ui.tab === null) ui.tab = ongoing.length ? 0 : 1;
    drawChanged(tabs, [ongoing.length, ui.tab], () => tabRow([`En curso (${ongoing.length})`, "Históricas"], ui.tab, (i) => ((ui.tab = i), draw())).el);
    const shown = ui.tab === 0 ? [ongoing, thisMinute()] : [ui.history];
    drawChanged(ui.list, [ui.tab, shown], () => (ui.tab === 0 ? ongoingList(ongoing) : historyList(ui.history)));
  };
  const stop = account() ? (online.acquire(), online.subscribe(draw)) : null;
  botGames().then((games) => ((ui.bots = games), draw()));
  listRecords().then((records) => ((ui.history = [...records].sort((a, b) => b.finishedAt - a.finishedAt)), draw()));
  const ticker = setInterval(() => tickLiveChips(ui.list), TICK_MS);
  return () => (stop?.(), stop && online.release(), clearInterval(ticker));
}

function ongoingList(games) {
  if (!games.length) return sectionNote("No tienes partidas en curso.");
  return games.map((g) => wideGameCard(g, () => openGame(g)));
}

function historyList(records) {
  if (!records) return sectionNote("Buscando tus partidas…");
  if (!records.length) return sectionNote("Aún no has terminado partidas.");
  return records.map(historyRow);
}

const pad = (n) => String(n).padStart(2, "0");

function finishedAt(ms) {
  const d = new Date(ms);
  return `${d.getDate()}/${d.getMonth() + 1}/${d.getFullYear()} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function historyRow(r) {
  const s = r.summary;
  const won = s.Mode === "duplicate" ? null : s.Outcome === "win" ? true : s.Outcome === "loss" ? false : null;
  const detail = finishedAt(r.finishedAt) + (s.Mode === "duplicate" ? ` · ${s.Hits} aciertos` : "");
  return h("button.history-row", { onclick: () => go("partida-revision/" + r.id) },
    h("span", { class: "history-mark" + (won === true ? " won" : won === false ? " lost" : "") }),
    h("div.history-body", {},
      h("div.grow.stack.tight", {}, h("b.ellipsis", {}, gameTitle(s)), h("span.label-medium.muted.ellipsis", {}, detail)),
      h("b.history-score", {}, scoreText(s)),
    ),
  );
}

async function botGames() {
  const saved = listSaved("classic");
  const games = await Promise.all(saved.map(async (game) => botGame(game, await savedProgress(game))));
  return games.filter(Boolean);
}

function botGame(game, p) {
  if (!p?.BotName || p.Local) return null;
  const b = bot(p.BotName);
  return {
    id: game.id, rival: gameTitle({ Mode: "classic", Opponent: p.BotName }), country: "", mine: p.HumanTotal, theirs: p.BotTotal, myTurn: true,
    origin: "🤖 Contra bot", live: null, result: "", paused: false, scored: true, saved: true,
    face: (size) => h("img.avatar", { src: b ? botPhoto(b) : "img/logo.svg", alt: "", width: size, height: size }),
  };
}

function openGame(g) {
  if (g.saved) return go("partida/" + g.id);
  if (g.live) return reopen(online, g.id);
  resumeWith(online, g.source);
}
