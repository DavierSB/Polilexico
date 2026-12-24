import { h } from "../dom.js";
import { go } from "../router.js";
import { openDialog, actions } from "../dialogs.js";
import { nameFlag } from "../parts.js";
import { online } from "./client.js";
import { lobbyRoute, roomRoute, reopen } from "./lobby.js";
import { photoAvatar } from "./profile.js";

const TEXT = "Termina la partida en la que estás involucrado primero.";

export function blockedByGame() {
  if (!online.inTimedGame() && !online.hasLive()) return false;
  involvedDialog();
  return true;
}

export function involvedDialog() {
  openDialog((close) => [
    h("p", {}, TEXT),
    versus(online),
    actions(
      h("button.text-btn", { onclick: close }, "Cerrar"),
      h("button.btn", { onclick: () => (close(), backToGame()) }, "Continuar partida"),
    ),
  ]);
}

function versus(c) {
  const live = liveGame(c);
  const rival = c.inTimedGame() ? c.room.players.find((p) => p !== c.room.me) : live?.opponent;
  if (!rival) return null;
  const country = live && !c.inTimedGame() ? live.country : c.lobby.people.find((p) => p.name === rival)?.country ?? "";
  const s = c.inTimedGame() ? c.session?.state : null;
  const score = s ? `${s.myScore} – ${s.opponentScore}` : live ? `${live.myScore ?? 0} – ${live.rivalScore ?? 0}` : null;
  return h("div.versus", {},
    photoAvatar(rival, country, 36),
    h("b.grow.ellipsis", {}, nameFlag(rival, country)),
    score ? h("b.versus-score", {}, score) : null,
  );
}

function liveGame(c) {
  return c.lobby.live.find((g) => !g.result) ?? null;
}

function backToGame() {
  online.parked = null;
  const live = liveGame(online);
  if (!online.inTimedGame() && live) return reopen(online, live.id);
  go(roomRoute(online) ?? lobbyRoute());
}
