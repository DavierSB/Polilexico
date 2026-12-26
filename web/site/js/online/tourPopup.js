import { h } from "../dom.js";
import { go } from "../router.js";
import { icon } from "../icons.js";
import { openDialog } from "../dialogs.js";
import { load, save } from "../store.js";
import { account } from "./api.js";
import { online } from "./client.js";
import { inGame } from "./invites.js";
import { openTours, tourAction, TOUR_MAX } from "./tours.js";

const ENROLL_MS = 8_000;
const INFO_MS = 5_000;
const RETRY_MS = 3_000;
const SEEN = "tourSeen";
const queue = [];
let showing = false;

export function watchTourPopups() {
  online.subscribe(drain);
  if (account()) announce();
}

function drain(c) {
  if (c.tourPopups?.length) c.tourPopups.splice(0).forEach((e) => enqueue(noticeItem(e)));
}

async function announce() {
  const seen = load(SEEN, []);
  const t = (await openTours()).find((t) => !t.joined && !t.test && !t.blocked && !seen.includes(t.id));
  if (t) enqueue(announcement(t));
}

function enqueue(item) {
  queue.push(item);
  if (!showing) next();
}

function next() {
  const item = queue.shift();
  showing = !!item;
  if (!item) return;
  if (inGame()) return (queue.unshift(item), setTimeout(next, RETRY_MS));
  show(item);
}

function show(item) {
  const bar = h("div.tour-pop-bar", { style: `animation-duration:${item.ms}ms` });
  const close = openDialog((close) => popupBody(item, bar, close), { onClose: () => (item.done?.(), next()) });
  setTimeout(close, item.ms);
}

function popupBody(item, bar, close) {
  return h("div.tour-pop", {},
    h("button.text-btn.tour-pop-x", { onclick: close, "aria-label": "Cerrar" }, "✕"),
    h("span.tour-pop-icon", {}, icon("trophy", 64)),
    h("h2", {}, item.title),
    h("p", {}, item.text),
    item.enroll && h("button.btn", { onclick: () => (close(), item.enroll()) }, "Inscribirme"),
    h("div.progress.tour-pop-track", {}, bar),
  );
}

function announcement(t) {
  return {
    title: `Comienza torneo ${t.name}`, text: `Inscríbete: hasta ${TOUR_MAX} jugadores.`, ms: ENROLL_MS,
    done: () => save(SEEN, [...load(SEEN, []), t.id]),
    enroll: () => tourAction("join", t.id).catch(() => null).then(() => go("torneo/" + encodeURIComponent(t.id))),
  };
}

function noticeItem(e) {
  return { title: noticeTitle(e), text: noticeText(e), ms: INFO_MS };
}

function noticeTitle(e) {
  if (e.kind === "started") return `Empezó el torneo ${e.name}`;
  if (e.kind === "removed") return `Fuera de ${e.name}`;
  if (e.kind === "ending") return `${e.name} termina pronto`;
  return `${e.name} terminó`;
}

function noticeText(e) {
  if (e.kind === "started") return "Ya puedes jugar tus partidas.";
  if (e.kind !== "final") return e.text;
  const rest = e.text.split(": ").slice(1).join(": ") || e.text;
  return rest.charAt(0).toUpperCase() + rest.slice(1);
}
