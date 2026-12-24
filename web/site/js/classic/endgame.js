import { h, replace } from "../dom.js";
import { go } from "../router.js";
import { screenHead, parseDuration, engineGate, setupColumns } from "../parts.js";
import { load, save } from "../store.js";
import { openDialog, actions, toast } from "../dialogs.js";
import { trackDialog } from "../dialogBack.js";
import { icon } from "../icons.js";
import { challengeSection, timeSection, rulesButton, choiceRow } from "./options.js";
import { startEndgame } from "./session.js";
import { savedButtons } from "../savedButtons.js";
import { fitScroll } from "../fit.js";
import { bot } from "./bots.js";

const RULES = [
  ["Tomarás el control de una partida Clásica en sus compases finales, para que intentes ganarla."],
  ["Puedes ajustar ciertas características del final de la partida, como el número de fichas que quedan en la bolsa (por defecto, entre 2 y 8), el margen de diferencia entre tú y tu rival (por defecto, vas perdiendo por entre 0 y 40 puntos) o dónde está la Q (por defecto, puede o no haberse jugado)."],
];
const Q_PLACES = [
  ["anywhere", "Puede o no haberse jugado", "puede o no haberse jugado"],
  ["unplayed", "No se ha jugado", "no se ha jugado"],
  ["played", "Ya se jugó", "ya se jugó"],
  ["yours", "Está en tu atril", "está en tu atril"],
  ["hidden", "No se ha jugado y no está en tu atril", "no se ha jugado y no está en tu atril"],
];
const LEAD_LIMIT = 200;
const NAME_CHARS = 16;
const LAPTOP = "(min-width: 900px) and (min-aspect-ratio: 1/1)";
const DEFAULTS = { minBag: 2, maxBag: 8, minLead: -40, maxLead: 0, q: "anywhere", single: true, timed: false, time: "5:00", overtime: "1:00", starter: 0, first: "Jugador A", second: "Jugador B" };

export function endgameSetupScreen(app) {
  const form = { ...DEFAULTS, ...load("endgameForm", {}), human: false, starter: 0 };
  const screen = h("div.screen");
  const gates = [];
  const view = { shared: false, untrack: null };
  const release = () => (view.untrack?.(), (view.untrack = null));
  const leave = () => view.shared && ((view.shared = false), release(), redraw());
  const enter = () => ((view.shared = true), (view.untrack = trackDialog({ dismissable: true, close: leave })), redraw());
  const redraw = () => {
    gates.splice(0).forEach((stop) => stop());
    const flow = { form, redraw, gates, enter, leave, release };
    screen.classList.toggle("fit-screen", view.shared && !matchMedia(LAPTOP).matches);
    replace(screen, view.shared ? sharedStep(flow) : rivalStep(flow));
  };
  redraw();
  app.append(screen);
  return () => (gates.forEach((stop) => stop()), release());
}

function rivalStep(flow) {
  const { form } = flow;
  return [
    screenHead("Finales", "minijuegos"),
    rivalTabs(flow),
    h("div.stack.setup-narrow", {}, setupColumns(
      [rulesButton("Reglas de Finales", RULES), form.human ? humanRival(flow) : botSettings(flow)],
      [form.human ? null : startButton(flow), savedButtons("endgame", flow.gates, "Terminados")],
    )),
  ];
}

function rivalTabs({ form, redraw }) {
  const tab = (label, human) => h("button", { class: "section-tab" + (form.human === human ? " on" : ""), role: "tab", onclick: () => ((form.human = human), (form.starter = 0), redraw()) }, h("span", {}, label));
  return h("div.section-tabs", { role: "tablist" }, tab("Bot", false), tab("Humano", true));
}

function botSettings(flow) {
  return [positionSettings(flow), challengeSection(flow.form, flow.redraw), timeSection(flow.form, flow.redraw)];
}

function humanRival({ enter }) {
  return [
    h("button.play-mode.selected", { "aria-pressed": true }, "Compartiendo el teléfono"),
    h("button.btn.block", { onclick: enter }, "Seleccionar modo de juego"),
  ];
}

function sharedStep(flow) {
  const { form, redraw } = flow;
  const head = h("header.screen-head", {}, h("button.icon-btn", { "aria-label": "Volver", onclick: flow.leave }, icon("back")), h("h1", {}, "Un solo teléfono"));
  const options = [namesSection(flow), h("p.section-title", {}, "Salidor"), choiceRow(starters(form), form.starter, (i) => ((form.starter = i), redraw())), positionSettings(flow), challengeSection(form, redraw), timeSection(form, redraw)];
  if (!matchMedia(LAPTOP).matches) return fitScroll(head, options, startButton(flow));
  return [head, h("div.stack.setup-narrow", {}, setupColumns(options, [startButton(flow)]))];
}

function namesSection(flow) {
  const { form } = flow;
  const field = (label, key, other) => {
    const box = h("div", { class: "field" + (nameError(form[key], form[other]) ? " error" : "") });
    const input = h("input", { value: form[key], maxlength: NAME_CHARS, autocapitalize: "words", oninput: (e) => ((form[key] = e.target.value), refreshNames(flow)) });
    box.append(h("label", {}, label), input);
    return box;
  };
  return [h("p.section-title", {}, "Jugadores"), h("div.stack.name-fields", {}, field("Jugador A", "first", "second"), field("Jugador B", "second", "first"))];
}

function refreshNames({ form }) {
  const [a, b] = document.querySelectorAll(".name-fields .field");
  a?.classList.toggle("error", nameError(form.first, form.second));
  b?.classList.toggle("error", nameError(form.second, form.first));
  const chips = document.querySelector(".screen .chips")?.children;
  if (chips) [...chips].slice(1).forEach((chip, i) => (chip.textContent = starters(form)[i + 1]));
  const start = document.querySelector(".screen .start");
  if (start && !start.dataset.busy) start.disabled = !valid(form);
}

function nameError(name, other) {
  return !name.trim() || !!bot(name.trim()) || name.trim().toLowerCase() === other.trim().toLowerCase();
}

function starters(form) {
  return ["Cualquiera", form.first.trim(), form.second.trim()];
}

function valid(form) {
  const timeOk = !form.timed || (parseDuration(form.time) > 0 && parseDuration(form.overtime) !== null);
  return timeOk && (!form.human || (!nameError(form.first, form.second) && !nameError(form.second, form.first)));
}

function startButton(flow) {
  const start = h("button.btn.block.start", { onclick: () => begin(flow, start) }, "Empezar");
  flow.gates.push(engineGate(start));
  if (flow.form.human && !valid(flow.form)) start.disabled = true;
  return start;
}

function positionSettings({ form, redraw }) {
  const human = form.human;
  return h("div.stack.app-settings", {},
    h("b.app-settings-title", {}, "Ajustes"),
    h("span.muted.small", {}, "Toca un ajuste para cambiarlo"),
    settingRow(bagText(form), bagHighlight(form), () => rangeDialog("Fichas en la bolsa", "Cuántas fichas quedan en la bolsa cuando tomas el control de la partida.", form, "Bag", 0, 20, 1, String, ["Mínimo", "Máximo"], redraw)),
    settingRow(leadText(form), leadHighlight(form), () => rangeDialog(human ? "Ventaja de quien sale" : "Tu ventaja al empezar", human ? "Los puntos de quien sale menos los de su rival: negativa si va perdiendo." : "Tus puntos menos los de Gitana al empezar: negativa si vas perdiendo.", form, "Lead", -LEAD_LIMIT, LEAD_LIMIT, 5, signed, ["Mínima", "Máxima"], redraw)),
    settingRow(`La Q ${qSummary(form)}`, qSummary(form), () => qDialog(form, redraw)),
  );
}

function settingRow(text, highlight, open) {
  const at = highlight ? text.indexOf(highlight) : -1;
  const parts = at < 0 ? [text] : [text.slice(0, at), h("b.setting-strong", {}, highlight), text.slice(at + highlight.length)];
  return h("button.app-setting", { onclick: open }, h("span.setting-dot"), h("span.grow", {}, parts));
}

function qSummary(form) {
  return Q_PLACES.find(([k]) => k === form.q)[2];
}

function bagHighlight({ minBag: min, maxBag: max }) {
  if (min !== max) return `${min} y ${max} fichas`;
  return max === 0 ? "bolsa vacía" : max === 1 ? "1 ficha" : `${max} fichas`;
}

function leadHighlight({ minLead: min, maxLead: max }) {
  const range = (a, b) => (a === b ? `${a}` : `entre ${a} y ${b}`);
  if (max <= 0) return `${range(-max, -min)} puntos`;
  if (min >= 0) return `${range(min, max)} puntos`;
  return null;
}

function bagText({ minBag: min, maxBag: max }) {
  if (min !== max) return `Entre ${min} y ${max} fichas en la bolsa`;
  return max === 0 ? "Con la bolsa vacía" : `${max === 1 ? "1 ficha" : `${max} fichas`} en la bolsa`;
}

function leadText({ minLead: min, maxLead: max, human }) {
  const range = (a, b) => (a === b ? `${a}` : `entre ${a} y ${b}`);
  const goes = human ? "Quien sale va" : "Vas";
  if (max <= 0) return `${goes} perdiendo por ${range(-max, -min)} puntos`;
  if (min >= 0) return `${goes} ganando por ${range(min, max)} puntos`;
  return `Entre ir perdiendo por ${-min} y ganando por ${max} puntos`;
}

function signed(n) {
  return n > 0 ? `+${n}` : String(n);
}

function rangeDialog(title, text, form, key, lo, hi, step, label, names, redraw) {
  const draft = { min: form["min" + key], max: form["max" + key] };
  const lowText = h("b.range-label"), highText = h("b.range-label");
  const shown = h("div.row.range-labels", {}, lowText, highText);
  const track = h("div.dual-range");
  const at = (v) => `${((v - lo) / (hi - lo)) * 100}%`;
  const show = () => {
    lowText.textContent = `${names[0]}: ${label(draft.min)}`;
    highText.textContent = `${names[1]}: ${label(draft.max)}`;
    track.style.setProperty("--lo", at(draft.min));
    track.style.setProperty("--hi", at(draft.max));
  };
  const slider = (side) => h("input", {
    type: "range", min: lo, max: hi, step, value: draft[side], "aria-label": side === "min" ? "Mínimo" : "Máximo",
    oninput: (e) => {
      draft[side] = Number(e.target.value);
      if (draft.min > draft.max) draft[side === "min" ? "max" : "min"] = draft[side];
      e.target.parentElement.querySelectorAll("input").forEach((i, n) => (i.value = n ? draft.max : draft.min));
      show();
    },
  });
  track.append(slider("min"), slider("max"));
  show();
  openDialog((close) => [
    h("h2", {}, title), h("p.muted", {}, text), shown,
    track,
    h("div.row.range-scale", {}, [lo, (lo + hi) / 2, hi].map((v) => h("span", {}, label(v)))),
    actions(h("button.text-btn", { onclick: close }, "Cancelar"), h("button.text-btn", { onclick: () => ((form["min" + key] = draft.min), (form["max" + key] = draft.max), close(), redraw()) }, "Aceptar")),
  ]);
}

function qDialog(form, redraw) {
  let draft = form.q;
  openDialog((close) => [
    h("h2", {}, "La Q"), h("p.muted", {}, "Dónde está la Q cuando tomas el control de la partida."),
    h("div.stack", {}, Q_PLACES.map(([k, option]) => h("label.row.theme-choice", {}, h("input", { type: "radio", name: "q", checked: k === draft, onchange: () => (draft = k) }), option))),
    actions(h("button.text-btn", { onclick: close }, "Cancelar"), h("button.text-btn", { onclick: () => ((form.q = draft), close(), redraw()) }, "Aceptar")),
  ]);
}

export function savedSetup() {
  const setup = setupOf({ ...DEFAULTS, ...load("endgameForm", {}), human: false });
  return { ...setup, timeMs: setup.timeMs || 0, overtimeMs: setup.overtimeMs || 0 };
}

function setupOf(form) {
  const timeMs = form.timed ? parseDuration(form.time) : 0;
  const overtimeMs = form.timed ? parseDuration(form.overtime) : 0;
  const endgame = { minBag: form.minBag, maxBag: form.maxBag, minLead: form.minLead, maxLead: form.maxLead, q: form.q };
  const players = form.human ? [form.first.trim(), form.second.trim()] : null;
  return { bot: "HastyBot", starter: form.human ? form.starter : 0, single: form.single, timeMs, overtimeMs, endgame, players };
}

async function begin(flow, button) {
  const { form } = flow;
  const setup = setupOf(form);
  if (form.timed && (!setup.timeMs || setup.overtimeMs === null)) return toast("Revisa los tiempos.");
  if (!valid(form)) return;
  const { human, starter, ...kept } = form;
  save("endgameForm", kept);
  button.disabled = true;
  button.dataset.busy = "1";
  button.firstChild.textContent = "Buscando un final…";
  try {
    const session = await startEndgame(setup);
    flow.release();
    go("partida/" + session.id, true);
  } catch (e) {
    toast(e.message);
    button.disabled = false;
    delete button.dataset.busy;
    button.firstChild.textContent = "Empezar";
  }
}
