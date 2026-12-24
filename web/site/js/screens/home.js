import { h, replace } from "../dom.js";
import { go } from "../router.js";
import { brand } from "../parts.js";
import { icon } from "../icons.js";
import { startDemo } from "./demo.js";
import { onPresence } from "../online/presence.js";
import { peopleDialog } from "../online/lobby.js";
import { account } from "../online/api.js";
import { drawerButton } from "./drawer.js";
import { online } from "../online/client.js";
import { messagesButton } from "../online/messages.js";
import { setting } from "../settings.js";
import { offerProfile } from "./profileOffer.js";
import { bottomTabs } from "./tabs.js";
import { sideMenu } from "./deskSide.js";
import { watchTours, openTour, TOUR_MAX } from "../online/tours.js";

export function homeScreen(app) {
  const chip = onlineChip();
  const messages = account() ? messagesButton() : null;
  const stay = stayOnline();
  const offer = offerProfile();
  const tour = tourSlot();
  const head = [drawerButton(), brand(), h("div.row.head-actions", {}, messages?.el, chip.el)];
  const done = homeFrame(app, head, [...menu(offer.go), tour.el], bottomTabs());
  return () => (done(), chip.stop(), messages?.stop(), stay(), offer.stop(), tour.stop());
}

export function homeFrame(app, head, buttons, tabs = null) {
  const demo = startDemo();
  app.append(h("div.home", { class: tabs ? "with-tabs" : "" },
    h("aside.home-side", {}, h("div.drawer-brand", {}, brand()), h("nav.home-drawer", { "aria-label": "Menú" }, sideMenu())),
    h("header.home-head", {}, head),
    h("div.home-board", {}, demo.el),
    h("nav.home-menu", {}, buttons),
    tabs,
  ));
  return () => demo.stop();
}

function stayOnline() {
  if (!account() || setting("hidden")) return () => {};
  online.acquire();
  return () => online.release();
}

export function onlineChip() {
  const dot = h("span.status-dot");
  const label = h("b.chip-label", {}, "En línea");
  const short = h("b.chip-short", {}, "En línea");
  const el = h("button.online-chip", { onclick: () => (account() ? peopleDialog() : go("cuenta")) }, dot, label, short);
  const stop = onPresence((n) => {
    dot.classList.toggle("on", n != null);
    label.textContent = n == null ? "En línea" : `En línea · ${n}`;
    short.textContent = n == null ? "En línea" : String(n);
  });
  return { el, stop };
}

function menu(offered) {
  return [
    h("button.btn.block", { onclick: () => offered("clasica") }, "Clásica"),
    h("button.btn.block", { onclick: () => offered("duplicada") }, "Duplicada"),
    h("button.btn.block", { onclick: () => go("estudiar") }, "Estudiar"),
  ];
}

function tourSlot() {
  const el = h("div.home-tour");
  const stop = watchTours((r) => replace(el, homeTourCard(openTour(r.list))));
  return { el, stop };
}

function homeTourCard(t) {
  if (!t) return null;
  const open = () => go("torneo/" + encodeURIComponent(t.id));
  return h("div.card.tour-home", { role: "button", tabindex: 0, onclick: open },
    h("span.tour-icon", {}, icon("trophy", 38)),
    h("div.grow.stack.tight", {}, h("b.tour-title", {}, `Torneo ${t.name}`), h("span.muted.body-medium", {}, `${t.players} de ${TOUR_MAX} inscritos`)),
    joinState(t, open),
  );
}

function joinState(t, open) {
  if (t.joined) return h("span.label-large.primary-text", {}, "Inscrito ✓");
  if (t.test) return h("span.label-large.muted", {}, "Prueba");
  return h("button.btn.join-btn", { onclick: (e) => (e.stopPropagation(), open()) }, "Inscribirme");
}
