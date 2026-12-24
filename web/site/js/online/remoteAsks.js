import { preferOnline } from "../modeTabs.js";
import { h } from "../dom.js";
import { go } from "../router.js";
import { flag } from "../parts.js";
import { openDialog, actions } from "../dialogs.js";
import { online } from "./client.js";
import { photoAvatar } from "./profile.js";

const shown = { adjourn: null, resume: null };

export function watchRemoteAsks() {
  online.subscribe(remoteAsks);
}

function remoteAsks(c) {
  const far = c.adjournAsk?.code && c.adjournAsk.code !== c.room?.id ? c.adjournAsk : null;
  if (far && far !== shown.adjourn) adjournDialog(c, far);
  shown.adjourn = far;
  if (c.resumeAsk && c.resumeAsk !== shown.resume) resumeDialog(c, c.resumeAsk);
  shown.resume = c.resumeAsk;
}

function adjournDialog(c, ask) {
  openDialog((close) => [
    h("h2", {}, `${ask.name} propone aplazar`),
    h("p", {}, "La partida se guarda 3 días para retomarla."),
    actions(
      h("button.text-btn", { onclick: () => (close(), c.answerAdjourn(false)) }, "Rechazar"),
      h("button.text-btn", { onclick: () => (close(), c.answerAdjourn(true)) }, "Aceptar"),
    ),
  ], { dismissable: false });
}

function resumeDialog(c, ask) {
  openDialog((close) => [
    h("div.resume-icon", {}, photoAvatar(ask.name, ask.country, 56)),
    h("h2.resume-title", {}, `${ask.name} ${flag(ask.country)} quiere retomar la partida`),
    actions(
      h("button.text-btn", { onclick: () => (close(), c.answerResume(false)) }, "Rechazar"),
      h("button.btn", { onclick: () => (close(), accept(c)) }, "Aceptar"),
    ),
  ], { dismissable: false });
}

function accept(c) {
  c.answerResume(true);
  preferOnline("classic");
  go("clasica");
}
