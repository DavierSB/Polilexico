import { h } from "../dom.js";
import { online } from "./client.js";
import { neighbours } from "./nextGame.js";
import { currentOf } from "./played.js";
import { onSwipe } from "../swipe.js";

export function gameSwitcher(el, session, rival, open) {
  const around = () => (session.state ? neighbours(online.lobby, currentOf(session, rival)) : null);
  const move = (side) => {
    const game = around()?.[side];
    if (game) open(game);
  };
  const buttons = h("div.game-switch", { hidden: true }, arrow("previous", "‹", "Anterior", move), arrow("next", "›", "Siguiente", move));
  const refresh = () => (buttons.hidden = !around());
  el.append(buttons);
  const stops = [online.subscribe(refresh), session.subscribe(refresh), onSwipe(el, (leftwards) => move(leftwards ? "next" : "previous"))];
  return () => stops.forEach((stop) => stop());
}

function arrow(side, glyph, label, move) {
  return h("button.btn.small.outlined.game-arrow." + side, { "aria-label": label, title: label, onclick: () => move(side) }, h("span.glyph", {}, glyph), h("span.label", {}, label));
}
