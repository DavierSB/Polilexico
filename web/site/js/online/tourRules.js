import { h } from "../dom.js";
import { openDialog, actions } from "../dialogs.js";
import { TOUR_LIMIT } from "./tours.js";

const DAY = new Intl.DateTimeFormat("es", { day: "numeric", month: "short" });
const PACE = "24 h por jugada";
const RULES = [
  ["Formato", "Todos contra todos, ida y vuelta. De 4 a 8 jugadores."],
  ["Duración", "2 semanas desde que entra el cuarto jugador. Termina antes si se juegan todas las partidas."],
  ["Inscripción", "Abierta hasta los 3 días y medio, hasta que haya 8 jugadores o hasta que alguien termine sus partidas. Después de empezar no se puede salir."],
  ["Límite", `Cada jugador puede estar en ${TOUR_LIMIT} torneos a la vez.`],
  ["Tiempo", "24 horas por jugada. Si se agotan, pierdes el turno; dos veces seguidas, pierdes la partida."],
  ["Jugada inválida", "Pierdes el turno."],
  ["Al terminar el plazo", "Las partidas sin acabar las gana quien vaya delante; si van iguales, tablas."],
  ["Puntos", "Victoria 1, tablas ½, derrota 0."],
  ["Desempate", "Duelo directo, Sonneborn-Berger (SB) y diferencia de puntos (Dif)."],
];

export function rulesButton() {
  return h("button.text-btn.tour-leave", { onclick: rulesDialog }, "Reglas");
}

export function scheduleLine(t) {
  return t.state === "ended" ? null : h("p.tour-schedule", {}, scheduleText(t));
}

export function scheduleText(t) {
  if (!t.endsAt) return `${PACE} · dura 2 semanas`;
  const signUp = t.state === "open" ? ` · inscripción hasta el ${day(t.closesAt)}` : "";
  return `${PACE}${signUp} · termina el ${day(t.endsAt)}`;
}

function rulesDialog() {
  openDialog((close) => [
    h("h2", {}, "Reglas del torneo"),
    h("div.tour-rules", {}, RULES.map(([title, text]) => h("div", {}, h("b.label-medium.primary-text", {}, title), h("div.body-small", {}, text)))),
    actions(h("button.text-btn", { onclick: close }, "Cerrar")),
  ]);
}

function day(ms) {
  return DAY.format(new Date(ms)).replace(".", "");
}
