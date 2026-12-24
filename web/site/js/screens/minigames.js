import { h } from "../dom.js";
import { go } from "../router.js";
import { engineGate } from "../parts.js";
import { sectionFrame } from "./tabs.js";

const GAMES = [
  ["Scrabble Sprint", "S", 1, "sprint"],
  ["Finales", "F", 4, "finales"],
  ["¿Cuántas recuerdas?", "R", 1, "recuerdas"],
  ["Anagrama", "A", 1, "anagrama"],
  ["PoliDupli", "D", 2, "polidupli"],
];

export function minigamesScreen(app) {
  const gates = [];
  const squares = GAMES.map((g) => square(g, gates));
  sectionFrame(app, "minigames", h("div.section-scroll", {}, h("div.minigame-grid", {}, squares)));
  return () => gates.forEach((stop) => stop());
}

function square([name, letter, value, route], gates) {
  const el = h("button.minigame", { onclick: () => go(route) },
    h("span.big-tile", {}, letter, h("small", {}, String(value))),
    h("b", {}, name),
  );
  gates.push(engineGate(el));
  return el;
}
