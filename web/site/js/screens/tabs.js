import { h } from "../dom.js";
import { icon } from "../icons.js";
import { go } from "../router.js";
import { bareHead } from "../parts.js";
import { deskSide } from "./deskSide.js";

export const TABS = [
  { key: "people", title: "Personas", icon: "people", route: "personas" },
  { key: "minigames", title: "Minijuegos", icon: "puzzle", route: "minijuegos" },
  { key: "tournaments", title: "Torneos", icon: "trophy", route: "torneos" },
  { key: "games", title: "Partidas", icon: "history", route: "partidas" },
  { key: "dictionary", title: "Diccionario", icon: "book", route: "diccionario" },
];

const tabRoutes = new Set(TABS.map((t) => t.route));

export function bottomTabs(current = null) {
  return h("nav.bottom-tabs", { "aria-label": "Secciones" }, TABS.map((t) => tabItem(t, t.key === current)), current && deskSide(current));
}

function tabItem(tab, selected) {
  return h("button.tab-item", { class: selected ? "on" : "", "aria-current": selected ? "page" : null, onclick: () => openTab(tab) },
    h("span.tab-icon", {}, icon(tab.icon, 28)),
    h("span.tab-label", {}, tab.title),
  );
}

export function sideTabs(current = null) {
  return [h("hr.drawer-rule"), TABS.map((t) => h("button.drawer-item.side-tab", { class: t.key === current ? "on" : "", onclick: () => openTab(t) }, icon(t.icon, 22), t.title))];
}

export function openTab(tab) {
  const here = location.hash.replace(/^#\/?/, "").split("/")[0];
  if (here === tab.route) return;
  go(tab.route, tabRoutes.has(here));
}

export function sectionFrame(app, key, content, ...extra) {
  const tab = TABS.find((t) => t.key === key);
  const body = h("div.section-body", {}, content);
  app.append(h("div.section", {}, h("div.section-main", {}, bareHead(tab.title, "", ...extra), body), bottomTabs(key)));
  return body;
}

export function sectionNote(text) {
  return h("p.section-note", {}, text);
}

export function tabRow(names, selected, onSelect) {
  const buttons = names.map((name, i) => h("button.section-tab", { role: "tab", onclick: () => pick(i) }, h("span", {}, name)));
  const pick = (i) => {
    buttons.forEach((b, j) => b.classList.toggle("on", i === j));
    onSelect(i);
  };
  buttons.forEach((b, j) => b.classList.toggle("on", selected === j));
  return { el: h("div.section-tabs", { role: "tablist" }, buttons), pick, buttons };
}
