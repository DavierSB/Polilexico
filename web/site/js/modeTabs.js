import { h, replace } from "./dom.js";
import { onPresence, onlineLabel } from "./online/presence.js";
import { classicLobby } from "./online/classicLobby.js";
import { online } from "./online/client.js";
import { tabRow } from "./screens/tabs.js";

const chosenOnline = {};

export function preferOnline(mode) {
  chosenOnline[mode] = true;
}

export function modeTabs(mode, local) {
  const duplicate = mode === "duplicate";
  let panel = null;
  const body = h("div.mode-body");
  const localView = local();
  const show = (remote) => {
    chosenOnline[mode] = remote;
    panel?.destroy();
    panel = remote ? classicLobby(duplicate, () => tabs.pick(0)) : null;
    replace(body, panel ? panel.el : localView.el);
  };
  const tabs = tabRow(["Local", "En línea"], -1, (i) => show(i === 1));
  const stopPresence = onPresence((n) => (tabs.buttons[1].firstChild.textContent = onlineLabel(n)));
  tabs.pick(chosenOnline[mode] === true || hasOwnGame(duplicate) ? 1 : 0);
  return {
    el: h("div.mode-tabs-wrap", {}, tabs.el, body),
    destroy: () => (stopPresence(), panel?.destroy(), localView.destroy?.()),
  };
}

function hasOwnGame(duplicate) {
  const room = online.room;
  const seated = !!room && !room.watching && !!room.duplicate === duplicate;
  return seated || online.lobby.seeks.some((s) => s.mine && (s.mode === "duplicate") === duplicate);
}
