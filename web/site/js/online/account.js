import { h, replace } from "../dom.js";
import { lobbyRoute } from "./lobby.js";
import { back } from "../router.js";
import { screenHead } from "../parts.js";
import { logIn, signUp } from "./api.js";
import { DEFAULT_COUNTRY } from "./countries.js";
import { countryField } from "./countryField.js";
import { choiceRow } from "../classic/options.js";
import { shrink, savePhoto } from "./profile.js";
import { forgotButton } from "./recovery.js";

export function accountScreen(app, [tab] = []) {
  const form = { mode: tab === "entrar" ? 1 : 0, name: "", country: DEFAULT_COUNTRY, password: "", email: "", photo: null };
  const body = h("div.stack.account-form.account-card");
  const redraw = () => replace(body, fields(form, redraw));
  redraw();
  app.append(h("div.screen", {}, screenHead("En línea", lobbyRoute()), body));
}

function photoPicker(form, redraw) {
  const file = h("input", { type: "file", accept: "image/*", hidden: true, onchange: (e) => pick(e.target.files[0], form, redraw) });
  const shown = form.photo ? h("img.account-photo", { src: "data:image/jpeg;base64," + form.photo, alt: "Foto" })
    : /^\p{L}/u.test(form.name) ? h("span.account-photo.initial", {}, form.name[0].toUpperCase()) : h("span.account-photo.empty", {}, "Sin foto");
  return h("div.stack.account-photo-box", {}, file,
    h("button.account-photo-btn", { type: "button", onclick: () => file.click() }, shown),
    h("button.text-btn", { type: "button", onclick: () => file.click() }, form.photo ? "Cambiar foto" : "Elegir foto"));
}

async function pick(f, form, redraw) {
  if (!f) return;
  try {
    form.photo = await shrink(f);
  } catch {
    form.photo = null;
  }
  redraw();
}

function fields(form, redraw) {
  const signing = form.mode === 0;
  const error = h("p.error", { role: "alert" });
  const submit = h("button.btn.block.account-submit", { type: "submit", disabled: !valid(form) }, signing ? "Crear cuenta" : "Entrar");
  const check = () => (submit.disabled = !valid(form));
  return h("form.stack", { onsubmit: (e) => send(e, form, error, submit) },
    choiceRow(["Crear cuenta", "Ya tengo cuenta"], form.mode, (i) => ((form.mode = i), redraw())),
    signing ? photoPicker(form, redraw) : null,
    input("Usuario", "text", form, "name", check, { autocomplete: "username", required: true, maxlength: NAME_CHARS, onchange: () => signing && !form.photo && redraw() }),
    countryField(form.country, (code) => ((form.country = code), check())),
    input("Contraseña", "password", form, "password", check, { autocomplete: signing ? "new-password" : "current-password", required: true, minlength: signing ? 6 : null }),
    signing ? input("Correo (opcional)", "email", form, "email", check, { autocomplete: "email" }) : null,
    error,
    submit,
    signing ? null : forgotButton(),
  );
}

const NAME_CHARS = 15;

function input(label, type, form, key, changed, extra) {
  const id = "account-" + key;
  return h("div.field", {},
    h("label", { for: id }, label),
    h("input", { id, type, placeholder: " ", value: form[key], oninput: (e) => ((form[key] = e.target.value), changed()), ...extra }),
  );
}

function valid(form) {
  const name = form.name.trim();
  return name.length >= 3 && /^\p{L}/u.test(name) && form.country.length === 2 && form.password.length >= 6;
}

async function send(e, form, error, submit) {
  e.preventDefault();
  submit.disabled = true;
  error.textContent = "";
  const data = { name: form.name.trim(), country: form.country, password: form.password, email: form.email.trim() };
  try {
    await (form.mode === 0 ? signUp(data) : logIn(data));
    if (form.mode === 0 && form.photo) await savePhoto(form.photo).catch(() => {});
    back(lobbyRoute());
  } catch (err) {
    error.textContent = err.message;
    submit.disabled = false;
  }
}
