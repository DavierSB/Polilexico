import { h, replace } from "../dom.js";
import { go } from "../router.js";
import { icon } from "../icons.js";
import { sectionFrame, sectionNote } from "./tabs.js";
import { watchTours, tourKind, tourDetailLine, highlighted, NO_ONLINE_PROFILE, SESSION_EXPIRED } from "../online/tours.js";
import { logOut } from "../online/api.js";

export function tournamentsScreen(app) {
  const list = h("div.section-scroll", {}, sectionNote("Cargando torneos…"));
  sectionFrame(app, "tournaments", list);
  return watchTours((r) => replace(list, rows(r)));
}

function rows(r) {
  if (r.error === NO_ONLINE_PROFILE) return [sectionNote(r.error), h("button.btn.tour-profile", { onclick: () => go("cuenta") }, "Crear perfil")];
  if (r.error === SESSION_EXPIRED) return [sectionNote(r.error), h("button.btn.tour-profile", { onclick: () => (logOut(), go("cuenta/entrar")) }, "Entrar")];
  if (!r.list) return sectionNote(r.error ?? "Cargando torneos…");
  if (!r.list.length) return sectionNote("No hay torneos.");
  return r.list.map((t) => wideTourCard(t, () => go("torneo/" + encodeURIComponent(t.id))));
}

export function wideTourCard(t, onClick) {
  const lit = highlighted(t);
  return h("div", { class: "card tour-wide" + (lit ? " lit" : ""), role: "button", tabindex: 0, onclick: onClick },
    h("span.tour-icon", {}, icon("trophy", 34)),
    h("div.grow.stack.tight", {},
      h("span.label-medium.muted", {}, tourKind(t)),
      h("b.tour-name.ellipsis", {}, t.name),
      h("span.body-small", {}, tourDetailLine(t)),
    ),
    h("span.label-large.primary-text", {}, lit ? "Inscribirme ›" : "Ver tabla ›"),
  );
}
