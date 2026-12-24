import { h, replace } from "../dom.js";
import { nameFlag } from "../parts.js";
import { sectionFrame, sectionNote } from "./tabs.js";
import { ranking } from "../online/tours.js";
import { account } from "../online/api.js";
import { photoAvatar, profileDialog } from "../online/profile.js";
import { recordsButton } from "../online/records.js";

const TYPING_MS = 300;
const MEDALS = ["#FFC85A", "#D9D9D9", "#D08A4E"];

export function peopleScreen(app) {
  const list = h("div.section-scroll", {}, sectionNote("Cargando…"));
  const input = h("input", { type: "search", placeholder: "Buscar jugador", autocomplete: "off", spellcheck: false });
  sectionFrame(app, "people", [h("label.search-field", {}, input), list], recordsButton());
  let timer = null;
  let asked = 0;
  const search = (query, wait) => {
    clearTimeout(timer);
    const turn = ++asked;
    timer = setTimeout(() => ranking(query.trim()).then((r) => turn === asked && show(list, r)), wait);
  };
  input.addEventListener("input", () => search(input.value, input.value ? TYPING_MS : 0));
  search("", 0);
  return () => ((asked = -1), clearTimeout(timer));
}

function show(list, result) {
  if (!result.list) return replace(list, sectionNote(result.error ?? "Cargando…"));
  if (!result.list.length) return replace(list, sectionNote("Nadie con ese nombre."));
  const me = account()?.name ?? "";
  replace(list, result.list.map((r, i) => rankRow(i + 1, r, r.name === me)));
}

function rankRow(place, r, mine) {
  return h("button", { class: "rank-row" + (mine ? " mine" : ""), onclick: () => profileDialog({ name: r.name, country: r.country }) },
    h("b.rank-place", { style: MEDALS[place - 1] ? { color: MEDALS[place - 1] } : null }, String(place)),
    photoAvatar(r.name, r.country, 40),
    nameFlag(r.name, r.country),
    h("div.rank-score", {}, h("b", {}, String(r.wins)), h("span.label-small.muted", {}, `de ${r.games}`)),
  );
}
