import { h } from "../dom.js";
import { openDialog, actions } from "../dialogs.js";
import { request } from "./api.js";

export const SUPPORT_EMAIL = "polilexico@gmail.com";
export const SUPPORT_PHONE = "+53 55722267";

export function forgotButton() {
  return h("button.text-btn.block", { type: "button", onclick: forgotDialog }, "¿Olvidaste tu contraseña?");
}

export function supportLinks() {
  return h("div.stack.support-links", {},
    h("a.support-link", { href: "mailto:" + SUPPORT_EMAIL }, "✉  " + SUPPORT_EMAIL),
    h("a.support-link", { href: "https://wa.me/" + SUPPORT_PHONE.replace(/\D/g, ""), target: "_blank", rel: "noopener" }, "☎  WhatsApp " + SUPPORT_PHONE));
}

function forgotDialog() {
  openDialog((close) => [
    h("h2", {}, "¿Olvidaste tu contraseña?"),
    h("p", {}, "Escribe tu usuario y país a:"),
    supportLinks(),
    actions(h("button.text-btn", { onclick: close }, "Cerrar")),
  ]);
}

export function deleteButton(me, onDeleted) {
  return h("button.text-btn.block.danger", { onclick: () => deleteDialog(me, onDeleted) }, "Borrar la cuenta");
}

function deleteDialog(me, onDeleted) {
  const password = h("input", { id: "delete-password", type: "password", autocomplete: "current-password" });
  const error = h("p.error", { role: "alert" });
  const confirmBtn = h("button.btn.small.danger-fill", { disabled: true }, "Borrar");
  password.addEventListener("input", () => (confirmBtn.disabled = password.value.length < 6));
  openDialog((close) => {
    confirmBtn.onclick = () => deleteAccount({ ...me, password: password.value }, confirmBtn, error, () => (close(), onDeleted()));
    return [
      h("h2", {}, "¿Seguro que quieres borrar la cuenta?"),
      h("p", {}, "Se borran perfil, foto y estadísticas. Las partidas pendientes se pierden."),
      h("div.field", {}, h("label", { for: "delete-password" }, "Contraseña"), password),
      error,
      actions(h("button.text-btn", { onclick: close }, "Cancelar"), confirmBtn),
    ];
  });
}

export async function deleteAccount(form, button, error, done) {
  button.disabled = true;
  error.textContent = "";
  try {
    await request("POST", "/account/delete", { name: form.name, country: form.country, password: form.password });
    done();
  } catch (e) {
    error.textContent = e.message;
    button.disabled = false;
  }
}
