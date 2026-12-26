import { h } from "../dom.js";
import { nameFlag } from "../parts.js";
import { photoAvatar } from "./profile.js";

export function deskFrame() {
  const slots = { status: h("div.lobby-slot"), games: h("section.desk-games"), people: h("section.desk-people"), tours: h("section.desk-tours") };
  const el = h("div.desk-lobby", {}, slots.status, slots.games, h("div.desk-lower", {}, slots.people, slots.tours));
  return { el, slots };
}

export function offerTile(s, detail, button) {
  const sent = s.mine && s.mode !== "duplicate";
  const name = sent ? s.to : s.host;
  const country = sent ? "" : s.country;
  return h("div", { class: "game-card small offer-tile" + (s.mine ? "" : " lit") },
    h("div.row.small-card-who", {}, photoAvatar(name, country, 32), nameFlag(name, country)),
    h("span.body-small.muted.two-lines", {}, detail),
    button,
  );
}

export function watchTile(g, onClick) {
  return h("button.game-card.small.watch-tile", { onclick: onClick },
    g.mode === "duplicate" ? duplicateLines(g) : g.players?.map((_, i) => playerLine(g, i)),
    h("span.watch-link.primary-text", {}, "Ver ›"),
  );
}

function playerLine(g, i) {
  const country = g.countries?.[i] ?? "";
  return h("div.watch-line", {},
    photoAvatar(g.players[i], country, 26),
    h("span.grow.ellipsis", {}, nameFlag(g.players[i], country)),
    h("b", {}, g.scores?.[i] ?? ""),
  );
}

function duplicateLines(g) {
  const round = g.leader ? g.round : 0;
  return [
    h("b", {}, "Duplicada"),
    h("span.ellipsis", {}, `Ronda ${round || 1} · ${g.players.length} jugadores`),
    round ? h("span.ellipsis", {}, leading(g)) : null,
  ];
}

function leading(g) {
  if (g.tied > 1) return h("b.accent", {}, `${g.tied} empatados`);
  return ["Gana ", h("b.accent", {}, g.leader)];
}
