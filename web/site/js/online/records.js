import { h, replace } from "../dom.js";
import { go } from "../router.js";
import { openDialog, actions } from "../dialogs.js";
import { nameFlag } from "../parts.js";
import { request } from "./api.js";
import { photoAvatar } from "./profile.js";

const KINDS = [["games", "Más partidas"], ["wins", "Más victorias"], ["bingo", "Scrabble más grande"], ["plain", "Mejor jugada sin scrabble"], ["score", "Mayor puntuación"]];

export function recordsButton() {
  return h("button.text-btn.records-btn", { onclick: recordsDialog }, "Records");
}

function recordsDialog() {
  const body = h("div.records-grid", {}, h("div.spinner"));
  const close = openDialog((close) => [h("h2", {}, "Récords"), body, actions(h("button.text-btn", { onclick: close }, "Cerrar"))], { wide: true });
  request("GET", "/records").then((r) => replace(body, KINDS.map(([key, title]) => recordCard(title, r[key], close))))
    .catch((e) => replace(body, h("p.muted", {}, e.message)));
}

export function recordGame(id) {
  return request("GET", "/records/game?id=" + encodeURIComponent(id))
    .then(({ log, gcg }) => ({ id: "record-" + id, text: log, gcg, online: true, watched: true, finishedAt: Date.now() }));
}

function recordCard(title, holder, close) {
  const open = holder?.game ? () => (close(), go("partida-record/" + holder.game)) : null;
  return h(open ? "button.record-card.openable" : "div.record-card", { onclick: open },
    holder ? photoAvatar(holder.name, holder.country, 44) : h("span.glyph-big", {}, "🏆"),
    h("div.grow.record-text", {}, h("span.muted.small", {}, title), holder ? h("div.ellipsis", {}, nameFlag(holder.name, holder.country)) : h("div.muted", {}, "Sin datos")),
    recordValue(holder),
  );
}

function recordValue(holder) {
  return h("div.record-value-box", {},
    h("b.record-value", {}, holder ? holder.value : "–"),
    holder?.word ? h("span.record-word", {}, holder.word) : null,
  );
}
