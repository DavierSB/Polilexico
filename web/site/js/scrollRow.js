import { h } from "./dom.js";

export const WIDE = "(min-width: 900px) and (min-aspect-ratio: 1/1)";
const TOUCH = "(pointer: coarse)";
const STEP = 0.9;
const kept = new Map();

export function scrollRow(row, key) {
  if (!desktop()) return row;
  const prev = arrow("prev", "Anterior", "‹", () => slide(row, -1));
  const next = arrow("next", "Siguiente", "›", () => slide(row, 1));
  const update = () => {
    kept.set(key, row.scrollLeft);
    prev.hidden = row.scrollLeft <= 1;
    next.hidden = row.scrollLeft + row.clientWidth >= row.scrollWidth - 1;
  };
  row.addEventListener("scroll", update, { passive: true });
  row.addEventListener("wheel", (e) => wheel(row, e), { passive: false });
  new ResizeObserver(() => restore(row, key, update)).observe(row);
  return h("div.row-scroller", {}, prev, row, next);
}

function desktop() {
  return matchMedia(WIDE).matches && !matchMedia(TOUCH).matches;
}

function arrow(side, label, glyph, onclick) {
  return h("button.row-arrow." + side, { "aria-label": label, hidden: true, onclick }, glyph);
}

function restore(row, key, update) {
  if (kept.has(key)) row.scrollLeft = kept.get(key);
  update();
}

function slide(row, direction) {
  row.scrollBy({ left: direction * row.clientWidth * STEP, behavior: "smooth" });
}

function wheel(row, e) {
  if (Math.abs(e.deltaY) <= Math.abs(e.deltaX)) return;
  const end = row.scrollWidth - row.clientWidth - 1;
  const room = e.deltaY > 0 ? row.scrollLeft < end : row.scrollLeft > 1;
  if (!room) return;
  e.preventDefault();
  row.scrollLeft += e.deltaY;
}
