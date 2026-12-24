import { h, replace } from "../dom.js";
import { openDialog, actions } from "../dialogs.js";
import { flag } from "../parts.js";
import { countries, countryName, plainText } from "./countries.js";

export function countryField(code, onChange) {
  const shown = h("input", { type: "text", readonly: true, value: countryText(code), onclick: () => pickCountry(choose) });
  const choose = (picked) => ((shown.value = countryText(picked)), onChange(picked));
  return h("div.field.country-field", {}, h("label", {}, "País"), shown, h("span.field-trailing", {}, "▾"));
}

function countryText(code) {
  return `${flag(code)}  ${countryName(code)}`;
}

function pickCountry(choose) {
  const list = h("div.country-list");
  const search = h("input", { type: "text", placeholder: " ", oninput: () => fill(list, search.value, pick) });
  const pick = (code) => (close(), choose(code));
  const close = openDialog((close) => [
    h("h2", {}, "País"),
    h("div.field", {}, h("label", {}, "Buscar"), search),
    list,
    actions(h("button.text-btn", { onclick: close }, "Cancelar")),
  ]);
  fill(list, "", pick);
}

function fill(list, query, pick) {
  const wanted = plainText(query);
  const shown = countries().filter((c) => plainText(c.name).includes(wanted));
  replace(list, shown.map((c) => h("button.country-row", { onclick: () => pick(c.code) }, `${flag(c.code)}  ${c.name}`)));
}
