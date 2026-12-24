import { h } from "./dom.js";
import { icon } from "./icons.js";
import { trackDialog } from "./dialogBack.js";
import { onlineChip } from "./screens/home.js";

let shared = null;
let small = null;

export function barChip() {
  shared ??= onlineChip();
  return shared.el;
}

export function compactChip() {
  small ??= onlineChip();
  small.el.classList.add("compact");
  return small.el;
}

export function optionsButton(options) {
  const items = options.filter(Boolean);
  if (!items.length) return null;
  const button = h("button.icon-btn.options-btn", { "aria-label": "Opciones", "aria-haspopup": "menu", onclick: () => openMenu(button, items) }, icon("settings"));
  return button;
}

function openMenu(anchor, items) {
  const box = anchor.getBoundingClientRect();
  const scrim = h("div.options-scrim");
  const menu = h("div.options-menu", { role: "menu" });
  menu.style.top = `${box.bottom}px`;
  menu.style.right = `${Math.max(4, innerWidth - box.right)}px`;
  const close = () => (scrim.remove(), menu.remove(), removeEventListener("keydown", escape), untrack());
  const escape = (e) => e.key === "Escape" && close();
  menu.append(...items.map((item) => menuItem(item, close)));
  scrim.onclick = close;
  addEventListener("keydown", escape);
  const untrack = trackDialog({ dismissable: true, close });
  document.body.append(scrim, menu);
}

function menuItem([label, action, danger], close) {
  return h("button", { class: "options-item" + (danger ? " danger" : ""), role: "menuitem", onclick: () => (close(), action()) }, label);
}
