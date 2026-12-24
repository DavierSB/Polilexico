import { h, replace } from "../dom.js";
import { go } from "../router.js";
import { screenHead, parseDuration, engineGate, recordText } from "../parts.js";
import { toast } from "../dialogs.js";
import { sectionTitle, stepper, rulesButton } from "../classic/options.js";
import { startPoliDuplicate, bestFor, efficiencyText } from "./session.js";
import { playCheckSection } from "./setup.js";

const RULES = [["Una duplicada donde en cada ronda te enfrentas a un tablero diferente."]];
const DEFAULTS = { check: 1, rounds: 10, turn: "3:00" };

export function poliSetupScreen(app) {
  const form = { ...DEFAULTS };
  const body = h("div.setup-step");
  const gates = [];
  const redraw = () => {
    gates.splice(0).forEach((stop) => stop());
    replace(body, h("div.setup-scroll", {}, h("div.fit-inner", {}, fields(form, redraw))), startButton(form, gates));
  };
  redraw();
  app.append(h("div.screen.wide.fit-screen", {}, screenHead("PoliDupli", "minijuegos"), body));
  return () => gates.forEach((stop) => stop());
}

function fields(form, redraw) {
  return [
    rulesButton("PoliDupli", RULES),
    sectionTitle("Rondas"),
    stepper(form.rounds, 1, 40, (n) => ((form.rounds = n), redraw())),
    playCheckSection(form, redraw),
    sectionTitle("Tiempo", "Si no juegas a tiempo, 0 puntos esa ronda."),
    turnField(form),
    recordLine(form),
  ];
}

function setupOf(form) {
  const turnMs = parseDuration(form.turn);
  return turnMs ? { turnMs, single: form.check !== 0, atEnd: form.check === 2, rounds: form.rounds, poli: true } : null;
}

function recordLine(form) {
  const setup = setupOf(form);
  const best = setup ? bestFor(setup) : 0;
  return h("div.record-slot", {}, best > 0 ? recordText(efficiencyText(best)) : null);
}

function turnField(form) {
  const field = h("div.field", {},
    h("label", { for: "poli-turn" }, "Tiempo por ronda (min o min:seg)"),
    h("input", { id: "poli-turn", value: form.turn, inputmode: "numeric", oninput: (e) => typed(form, field, e.target.value) }),
  );
  return field;
}

function typed(form, field, value) {
  form.turn = value;
  field.classList.toggle("error", !setupOf(form));
  field.parentElement?.querySelector(".record-slot")?.replaceWith(recordLine(form));
}

function startButton(form, gates) {
  const start = h("button.btn.block.start", { onclick: () => begin(form, start) }, "Empezar");
  gates.push(engineGate(start));
  return start;
}

async function begin(form, button) {
  const setup = setupOf(form);
  if (!setup) return toast("Revisa el tiempo por ronda.");
  button.disabled = true;
  button.textContent = "Preparando posiciones…";
  try {
    const session = await startPoliDuplicate(setup);
    go("duplicada-partida/" + session.id, true);
  } catch (e) {
    toast(e.message);
    button.disabled = false;
    button.textContent = "Empezar";
  }
}
