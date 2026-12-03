import { h } from "../dom.js";
import { go } from "../router.js";
import { openDialog, actions } from "../dialogs.js";
import { nameFlag } from "../parts.js";
import { online } from "./client.js";
import { lobbyRoute, roomRoute } from "./lobby.js";
import { photoAvatar } from "./profile.js";

const TEXT = "Termina la partida en la que estás involucrado primero.";

export function blockedByGame() {
  if (!online.inTimedGame()) return false;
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
  const rival = c.room?.players.find((p) => p !== c.room.me);
  if (!rival) return null;
  const country = c.lobby.people.find((p) => p.name === rival)?.country ?? "";
  const s = c.session?.state;
  return h("div.versus", {},
    photoAvatar(rival, country, 36),
    h("b.grow.ellipsis", {}, nameFlag(rival, country)),
    s ? h("b.versus-score", {}, `${s.myScore} – ${s.opponentScore}`) : null,
  );
}

function backToGame() {
  online.parked = null;
  go(roomRoute(online) ?? lobbyRoute());
}
