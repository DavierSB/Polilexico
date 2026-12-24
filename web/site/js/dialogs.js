import { h, append } from "./dom.js";
import { trackDialog } from "./dialogBack.js";
import { LOOKS, THEMES, choose, chooseLook, swatches, theme } from "./theme.js";

const layer = () => document.getElementById("layer");

export function openDialog(build, { wide = false, full = false, dismissable = true, onClose = null } = {}) {
  const box = h("div", { class: "dialog" + (wide ? " wide" : "") + (full ? " full" : ""), role: "dialog", "aria-modal": "true" });
  const scrim = h("div.scrim", {}, box);
  const close = () => {
    if (!scrim.isConnected) return;
    scrim.remove();
    document.removeEventListener("keydown", onKey, true);
    window.removeEventListener("hashchange", leave);
    untrack();
    onClose?.();
  };
  const leave = () => dismissable && close();
  const onKey = (e) => {
    if (e.key !== "Escape" || !dismissable) return;
    e.stopPropagation();
    close();
  };
  scrim.addEventListener("click", (e) => dismissable && e.target === scrim && close());
  document.addEventListener("keydown", onKey, true);
  window.addEventListener("hashchange", leave);
  const untrack = trackDialog({ dismissable, close });
  append(box, [build(close)]);
  layer().append(scrim);
  box.querySelector("[autofocus]")?.focus();
  return close;
}

export function confirm(question, yes, no = "No") {
  return new Promise((resolve) => {
    openDialog((close) => [
      h("p", {}, question),
      actions(
        h("button.text-btn", { onclick: () => (close(), resolve(false)) }, no),
        h("button.text-btn", { autofocus: true, onclick: () => (close(), resolve(true)) }, yes),
      ),
    ]);
  });
}

export function actions(...buttons) {
  return h("div.dialog-actions", {}, buttons);
}

export function toast(text, ms = 3500) {
  const el = h("div.toast", { role: "status" }, text);
  layer().append(el);
  setTimeout(() => el.remove(), ms);
}

export function themeDialog() {
  openDialog((close) => [
    h("h2", {}, "Tema"),
    themeBody(close),
    actions(h("button.text-btn", { onclick: close }, "Cerrar")),
  ]);
}

function themeBody(close) {
  const body = h("div");
  const render = () => body.replaceChildren(
    h("div.stack", {}, THEMES.map((name) => themeChoice(name, close))),
    h("div.segmented", { role: "radiogroup" }, Object.entries(LOOKS).map(([look, label]) => lookButton(look, label, render))),
  );
  render();
  return body;
}

function themeChoice(name, close) {
  const selected = theme().name === name;
  return h("label.row.theme-choice", {},
    h("input", { type: "radio", name: "theme", checked: selected, onchange: () => (choose(name), close()) }),
    h("span.grow", {}, name),
    h("span.row", {}, swatches(name).map((c) => h("span.dot", { style: { background: c } }))),
  );
}

function lookButton(look, label, render) {
  const selected = theme().look === look;
  return h("button.segment" + (selected ? ".selected" : ""), {
    role: "radio", "aria-checked": String(selected), onclick: () => (chooseLook(look), render()),
  }, label);
}
