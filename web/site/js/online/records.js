import { h, replace } from "../dom.js";
import { go } from "../router.js";
import { openDialog, actions } from "../dialogs.js";
import { nameFlag } from "../parts.js";
import { request } from "./api.js";
import { photoAvatar } from "./profile.js";
import { recordsPager } from "./recordsPager.js";

const KINDS = [["games", "Más partidas"], ["wins", "Más victorias"], ["bingo", "Scrabble más grande"], ["plain", "Mejor jugada sin scrabble"], ["score", "Mayor puntuación"]];
const PERIODS = [["all", "Histórico"], ["month", "Mensual"], ["week", "Semanal"], ["day", "Diario"]];

export function recordsButton() {
  return h("button.text-btn.records-btn", { onclick: recordsDialog }, "Records");
}

function recordsDialog() {
  const body = h("div.records-body", {}, h("div.spinner"));
  let pager = null;
  const close = openDialog((close) => [h("h2", {}, "Récords"), body, actions(h("button.text-btn", { onclick: close }, "Cerrar"))], { wide: true, onClose: () => pager?.stop() });
  request("GET", "/records/periods").then((r) => {
    if (!body.isConnected) return;
    pager = recordsPager(PERIODS.filter(([key]) => r[key]).map(([key, label]) => periodPage(label, r[key], close)));
    replace(body, pager.el);
    pager.start();
  }).catch((e) => replace(body, h("p.muted", {}, e.message)));
}

function periodPage(label, records, close) {
  const cards = KINDS.filter(([key]) => records[key]).map(([key, title]) => recordCard(title, records[key], close));
  const content = cards.length ? h("div.records-grid", {}, cards) : h("div.records-empty", {}, "Sin récords todavía");
  return { label, content, empty: !cards.length };
}

export function recordGame(id) {
  return request("GET", "/records/game?id=" + encodeURIComponent(id))
    .then(({ log, gcg }) => ({ id: "record-" + id, text: log, gcg, online: true, watched: true, finishedAt: Date.now() }));
}

function recordCard(title, holder, close) {
  const open = holder.game ? () => (close(), go("partida-record/" + holder.game)) : null;
  return h(open ? "button.record-card.openable" : "div.record-card", { onclick: open },
    photoAvatar(holder.name, holder.country, 44),
    h("div.grow.record-text", {}, h("span.muted.small", {}, title), h("div.ellipsis", {}, nameFlag(holder.name, holder.country))),
    recordValue(holder),
  );
}

function recordValue(holder) {
  return h("div.record-value-box", {},
    h("b.record-value", {}, holder.value),
    holder.word ? h("span.record-word", {}, holder.word) : null,
  );
}
