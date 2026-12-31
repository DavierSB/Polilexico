import { h } from "../dom.js";
import { drawChanged } from "../drawChanged.js";
import { openDialog, actions } from "../dialogs.js";
import { online } from "./client.js";
import { resumeWith } from "./lobby.js";
import { nextGame } from "./nextGame.js";

export function announcePlayed(session, rival) {
  let seen = session.state?.moves.length ?? 0;
  let close = null;
  const stop = session.subscribe((state) => {
    const mine = state.moves.slice(seen).findLast((m) => m.byMe);
    seen = state.moves.length;
    if (state.result || mine) close?.();
    if (mine && mine.kind !== "invalid" && !state.result) close = playedDialog(mine, session, rival);
  });
  return () => (stop(), close?.());
}

function playedDialog(move, session, rival) {
  const slot = h("div.stack.result-buttons");
  let stop = null;
  return openDialog((close) => {
    stop = online.subscribe((c) => drawNext(slot, c, currentOf(session, rival), close));
    return [...playedLines(move), slot, actions(h("button.text-btn", { onclick: close }, "Cerrar"))];
  }, { onClose: () => stop() });
}

export function currentOf({ state }, rival) {
  return { rival, mine: state.myScore, theirs: state.opponentScore, myTurn: state.myTurn, id: online.room?.adjournedId };
}

function drawNext(slot, c, current, close) {
  const next = nextGame(c.lobby, current);
  drawChanged(slot, next?.id ?? null, () => next && h("button.btn.block", { onclick: () => (close(), resumeWith(c, next)) }, "Ir a la siguiente partida"));
}

function playedLines(move) {
  const [title, detail] = playedText(move);
  return [h("div.result-line", {}, title), h("div.result-line.played-move", {}, detail)];
}

export function playedText(move) {
  if (move.kind === "pass") return ["Pasaste", "0 ptos"];
  if (move.kind === "exchange") return ["Cambiaste", `${move.count} ${move.count === 1 ? "ficha" : "fichas"}`];
  return ["Jugaste", `${move.coords} ${move.word} ${move.score} ptos`];
}
