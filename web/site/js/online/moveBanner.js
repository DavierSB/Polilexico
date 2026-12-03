import { h } from "../dom.js";
import { online } from "./client.js";
import { photoAvatar } from "./profile.js";
import { moveText } from "./correspondence.js";
import { resumeWith } from "./lobby.js";

const BANNER_MS = 6000;
const banner = { el: null, last: null, hidden: null, timer: 0 };

export function watchMoves() {
  online.subscribe(show);
}

function show(c) {
  const last = c.moves.at(-1);
  if (!last || c.inbox.length) return hide();
  if (last !== banner.hidden && last !== banner.last) draw(c, last);
}

function draw(c, last) {
  hide();
  banner.last = last;
  const count = c.moves.length > 1 ? h("span.banner-count", {}, String(c.moves.length)) : null;
  banner.el = h("div.chat-banner", { role: "status" },
    photoAvatar(last.name, last.country, 36),
    h("div.grow.banner-text", {}, h("div.row.banner-title", {}, h("b.ellipsis", {}, last.name), count), h("div.ellipsis.banner-quote", {}, moveText(last))),
    h("button.btn.small", { onclick: () => play(c, last) }, "Jugar"),
    h("button.icon-btn.banner-close", { "aria-label": "Cerrar", onclick: () => online.closeMoves() }, "✕"),
    h("span.banner-timer", { style: `animation-duration:${BANNER_MS}ms` }),
  );
  document.body.append(banner.el);
  banner.timer = setTimeout(() => ((banner.hidden = last), hide()), BANNER_MS);
}

function hide() {
  clearTimeout(banner.timer);
  banner.el?.remove();
  banner.el = null;
  banner.last = null;
}

function play(c, last) {
  c.moves = c.moves.filter((m) => m.code !== last.code);
  hide();
  resumeWith(c, { id: last.code });
}
