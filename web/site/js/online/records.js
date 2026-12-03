import { h, replace } from "../dom.js";
import { openDialog, actions } from "../dialogs.js";
import { nameFlag } from "../parts.js";
import { request } from "./api.js";
import { photoAvatar } from "./profile.js";

const KINDS = [["games", "Más partidas"], ["wins", "Más victorias"], ["bingo", "Scrabble más grande"], ["score", "Mayor puntuación"]];

export function recordsButton() {
  return h("button.icon-btn.records-btn", { "aria-label": "Récords", onclick: recordsDialog }, h("span.glyph", {}, "🏆"));
}

function recordsDialog() {
  const body = h("div.records-grid", {}, h("div.spinner"));
  openDialog((close) => [h("h2", {}, "Récords"), body, actions(h("button.text-btn", { onclick: close }, "Cerrar"))], { wide: true });
  request("GET", "/records").then((r) => replace(body, KINDS.map(([key, title]) => recordCard(title, r[key]))))
    .catch((e) => replace(body, h("p.muted", {}, e.message)));
}

function recordCard(title, holder) {
  return h("div.record-card", {},
    holder ? photoAvatar(holder.name, holder.country, 48) : h("span.glyph-big", {}, "🏆"),
    h("div.grow.record-text", {}, h("span.muted.small", {}, title), holder ? h("div.ellipsis", {}, nameFlag(holder.name, holder.country)) : h("div.muted", {}, "Sin datos")),
    h("b.record-value", {}, holder ? holder.value : "–"),
  );
}
