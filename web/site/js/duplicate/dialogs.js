import { h } from "../dom.js";
import { openDialog, actions } from "../dialogs.js";
import { totals } from "./state.js";
import { moveCell } from "../classic/moves.js";

export function movesDialog(rounds, who = "Tú") {
  const body = h("div.moves-scroll", {}, roundLines(rounds, who));
  openDialog((close) => [h("h2", {}, "Movidas"), body, actions(h("button.text-btn", { onclick: close }, "Cerrar"))], { wide: true });
  body.scrollTop = body.scrollHeight;
}

function roundLines(rounds, who) {
  if (!rounds.length) return h("p.muted.moves-empty", {}, "Todavía no hay movidas.");
  let master = 0, mine = 0;
  return h("div.turns", {},
    h("div.turn-line.turn-head", {}, h("b.turn-number", {}, "#"), h("b.turn-cell", {}, "Máster"), h("span.turn-sep", {}, "|"), h("b.turn-cell", {}, who)),
    rounds.map((r) => h("div.turn-line", {}, h("span.turn-number", {}, r.number),
      roundCell(r.master, (master += r.master.score)), h("span.turn-sep", {}, "|"), roundCell(r.mine, (mine += r.mine.score), r.hit))),
  );
}

function roundCell(play, total, hit = false) {
  return moveCell({ text: play.text, struck: !!play.struck, score: play.score, total, hit, bingo: play.bingo });
}

export function roundDialog(round) {
  openDialog((close) => [
    h("h2", {}, `Ronda ${round.number}`),
    playLine("Máster", round.master),
    playLine("Tú", round.mine),
    round.hit ? h("p.hit-label", {}, "¡Acierto!") : null,
    actions(h("button.text-btn", { autofocus: true, onclick: close }, "Seguir")),
  ]);
}

function playLine(who, play) {
  return h("div.round-line", {}, h("span.muted", {}, who), h("div.row", {}, h("span", { class: "grow round-play" + (play.struck ? " struck" : "") }, play.text), h("b.round-points", {}, play.score)));
}

export function endDialogs(state, skipInvalids = false) {
  if (state.revealAtEnd && !skipInvalids) return invalidsDialog(state);
  summaryDialog(state);
}

function invalidsDialog(state) {
  const plays = state.invalidPlays;
  openDialog((close) => [
    h("h2", {}, "Jugadas inválidas"),
    plays.length ? h("p", {}, `${plays.length} de tus jugadas no eran válidas y valen 0 puntos:`) : h("p", {}, "No hubo jugadas inválidas."),
    plays.map((p) => h("div.row.invalid-play", {}, h("span.muted", {}, p.number), h("span.grow", {}, p.text), h("b.error.struck", {}, p.score))),
    actions(h("button.text-btn", { onclick: close }, "Ver resultados")),
  ], { onClose: () => summaryDialog(state) });
}

function summaryDialog(state) {
  const t = totals(state.rounds);
  openDialog((close) => [
    h("h2", {}, "Partida terminada"),
    h("div.efficiency", {},
      h("span.muted", {}, "Eficiencia"),
      h("b.efficiency-value", {}, `${t.efficiency.toLocaleString("es", { minimumFractionDigits: 1, maximumFractionDigits: 1 })} %`),
      h("span.muted.small", {}, `${t.mine} de ${t.master} puntos del máster`),
      h("b", {}, `${t.hits} aciertos de ${state.rounds.length} rondas`),
    ),
    actions(h("button.text-btn", { onclick: close }, "Cerrar")),
  ]);
}
