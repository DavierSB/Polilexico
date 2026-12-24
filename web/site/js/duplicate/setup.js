import { h, replace } from "../dom.js";
import { go } from "../router.js";
import { bareHead, parseDuration, engineGate, recordText } from "../parts.js";
import { load, save } from "../store.js";
import { toast } from "../dialogs.js";
import { modeTabs } from "../modeTabs.js";
import { fitScroll } from "../fit.js";
import { accountButtons } from "../online/profile.js";
import { choiceRow, sectionTitle, stepper, rulesButton, challengeInfo } from "../classic/options.js";
import { startDuplicate, bestFor, efficiencyText } from "./session.js";
import { savedButtons, keepScroll } from "../savedButtons.js";
import { DUPLICATE_RULES, ROUNDS_TEXT, VOID_HINT, SINGLE_HINT, AT_END_HINT } from "./rules.js";

const CHECKS = ["Void", "Single", "Al Final"];
const DEFAULTS = { check: 1, fixed: false, rounds: 12, turn: "3:00" };

export function duplicateSetupScreen(app) {
  const form = { ...DEFAULTS, ...load("duplicateForm", {}) };
  const body = h("div.setup-step");
  const gates = [];
  const redraw = () => {
    gates.splice(0).forEach((stop) => stop());
    keepScroll(body, () => replace(body, fitScroll(fields(form, redraw)), startButton(form, gates), savedButtons("duplicate", gates)));
  };
  redraw();
  const tabs = modeTabs("duplicate", () => ({ el: body }));
  const account = accountButtons(true);
  app.append(h("div.screen.wide.fit-screen", {}, bareHead("Duplicada", "", account.el), tabs.el));
  return () => (gates.forEach((stop) => stop()), tabs.destroy(), account.stop());
}

function startButton(form, gates) {
  const start = h("button.btn.block.start", { onclick: () => begin(form, start) }, "Empezar");
  gates.push(engineGate(start));
  return start;
}

function fields(form, redraw) {
  return [
    rulesButton("Reglas de la Duplicada", DUPLICATE_RULES),
    sectionTitle("Rondas", ROUNDS_TEXT),
    choiceRow(["Bolsa completa", "Nº de rondas fijo"], form.fixed ? 1 : 0, (i) => ((form.fixed = i === 1), redraw())),
    form.fixed ? stepper(form.rounds, 1, 40, (n) => ((form.rounds = n), redraw())) : null,
    playCheckSection(form, redraw),
    sectionTitle("Tiempo", "Si no juegas a tiempo, 0 puntos ese turno."),
    turnField(form),
    recordLine(form),
  ];
}

function setupOf(form) {
  const turnMs = parseDuration(form.turn);
  return turnMs ? { turnMs, single: form.check !== 0, atEnd: form.check === 2, rounds: form.fixed ? form.rounds : 0 } : null;
}

function recordLine(form) {
  const setup = setupOf(form);
  const best = setup ? bestFor(setup) : 0;
  return h("div.record-slot", {}, best > 0 ? recordText(efficiencyText(best)) : null);
}

export function playCheckSection(form, redraw) {
  return [
    sectionTitle("Comprobación de jugadas", challengeInfo([["Void", VOID_HINT], ["Single", SINGLE_HINT], ["Al Final", AT_END_HINT]])),
    choiceRow(CHECKS, form.check, (i) => ((form.check = i), redraw())),
  ];
}

function turnField(form) {
  const field = h("div.field", {},
    h("label", { for: "turn-time" }, "Tiempo por turno (min o min:seg)"),
    h("input", { id: "turn-time", value: form.turn, inputmode: "numeric", oninput: (e) => typed(form, field, e.target.value) }),
  );
  return field;
}

function typed(form, field, value) {
  form.turn = value;
  field.classList.toggle("error", !setupOf(form));
  const slot = field.parentElement?.querySelector(".record-slot");
  if (slot) slot.replaceWith(recordLine(form));
}

async function begin(form, button) {
  const setup = setupOf(form);
  if (!setup) return toast("Revisa el tiempo por turno.");
  save("duplicateForm", form);
  button.disabled = true;
  try {
    const session = await startDuplicate(setup);
    go("duplicada-partida/" + session.id, true);
  } catch (e) {
    toast(e.message);
    button.disabled = false;
  }
}
