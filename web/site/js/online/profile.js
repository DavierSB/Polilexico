import { h, replace } from "../dom.js";
import { lobbyRoute, adjournedWith, resumeWith, challenge, watchGame } from "./lobby.js";
import { go } from "../router.js";
import { nameFlag, initialAvatar, flag } from "../parts.js";
import { icon } from "../icons.js";
import { openDialog, actions, confirm, toast } from "../dialogs.js";
import { account, request, token, server, logOut, renamed } from "./api.js";
import { countryName } from "./countries.js";
import { countryField } from "./countryField.js";
import { online } from "./client.js";
import { writeMessage, messagesButton } from "./messages.js";
import { onlineBlock } from "../games/stats.js";
import { zoomable } from "./photoZoom.js";
import { recordsButton } from "./records.js";
import { deleteButton } from "./recovery.js";
import { photoOf, forgetPhoto } from "./photos.js";

const PHOTO_SIDE = 512;
const MAX_BYTES = 150000;
const EMPTY_IMAGE = "data:image/gif;base64,R0lGODlhAQABAAAAACH5BAEKAAEALAAAAAABAAEAAAICTAEAOw==";
let photoVersion = Date.now();

export function photoUrl(name, country) {
  return `${server()}/photo?name=${encodeURIComponent(name)}&country=${encodeURIComponent(country ?? "")}&v=${photoVersion}`;
}

export function photoAvatar(name, country, size = 40) {
  const photo = photoOf(name, country);
  if (photo.src === null) return initialAvatar(name, size);
  const img = h("img.avatar", { src: photo.src ?? EMPTY_IMAGE, alt: "", width: size, height: size, decoding: "sync" });
  if (!photo.src) photo.loading.then(() => (photo.src ? (img.src = photo.src) : img.replaceWith(initialAvatar(name, size))));
  return img;
}

function photoChanged() {
  const me = account();
  if (me) forgetPhoto(me.name, me.country);
  photoVersion = Date.now();
}

export function accountButtons(records = false) {
  if (!account()) return { el: null, stop: () => {} };
  const messages = messagesButton();
  return { el: h("div.row.head-actions", {}, records ? recordsButton() : null, messages.el, profileButton()), stop: messages.stop };
}

export function profileButton() {
  const me = account();
  if (!me) return null;
  return h("button.icon-btn.profile-btn", { "aria-label": "Perfil en línea", onclick: () => go("perfil") }, photoAvatar(me.name, me.country, 32));
}

function mainAction(person, close) {
  const game = person.playing ? online.lobby.games.find((g) => g.players?.includes(person.name)) : null;
  if (game) return h("button.btn.small", { onclick: () => (close(), watchGame(online, game.id)) }, "Ver");
  if (person.playing) return h("button.text-btn", { onclick: close }, "Cerrar");
  const adjourned = adjournedWith(online, person);
  if (adjourned) return h("button.btn.small", { disabled: !!adjourned.busy, onclick: () => (close(), resumeWith(online, adjourned)) }, "Retomar");
  return h("button.btn.small", { onclick: () => (close(), challenge(person)) }, "Retar");
}

const SEAT_COUNTRY = /^(.*) \(([A-Z]{2})\)$/;

export function seatProfile(seat) {
  const found = SEAT_COUNTRY.exec(seat);
  const name = found?.[1] ?? seat;
  const country = found?.[2] ?? online.lobby.people.find((p) => p.name === name)?.country ?? "";
  profileDialog({ name, country, playing: true });
}

export function profileDialog(person, inGame = !!online.room) {
  const body = h("div.stack.profile-stats", {}, h("div.spinner"));
  const me = account();
  const self = me && me.name === person.name && me.country === person.country;
  openDialog((close) => [
    h("div.dialog-icon", {}, zoomable(photoAvatar(person.name, person.country, 72), person.name, person.country)),
    h("h2.center", {}, `${person.name}  ${flag(person.country)}`),
    body,
    actions(
      self ? null : h("button.btn.small.outlined", { onclick: () => (close(), writeMessage(person)) }, "💬 Escribir"),
      self || inGame ? h("button.text-btn", { onclick: close }, "Cerrar") : mainAction(person, close),
    ),
  ]);
  stats(`/profile?name=${encodeURIComponent(person.name)}&country=${encodeURIComponent(person.country)}`, body, "Aún no tiene partidas en línea.");
}

async function stats(path, body, empty = "Aún no hay partidas en línea.") {
  try {
    const data = await request("GET", path, null, await token());
    const rows = [...(data.rows ?? [])].sort((a, b) => (a.mode === "duplicate") - (b.mode === "duplicate"));
    replace(body, rows.length ? rows.map(onlineBlock) : h("p", {}, empty));
  } catch (e) {
    replace(body, h("p.error", {}, e.message));
  }
}

export function profileScreen(app) {
  const me = account();
  if (!me) return go("cuenta", true);
  const ui = { data: { name: me.name, country: me.country, email: "" }, editing: false, busy: false, notice: null };
  ui.screen = h("div.screen.profile-screen");
  ui.draw = () => drawProfile(ui);
  app.append(ui.screen);
  ui.draw();
  checkPhoto(ui);
  token().then((t) => request("GET", "/account", null, t)).then((a) => ((ui.data = { name: a.name, country: a.country, email: a.email ?? "" }), ui.draw())).catch(() => {});
}

async function checkPhoto(ui) {
  const r = await fetch(`${server()}/photo?name=${encodeURIComponent(ui.data.name)}&country=${encodeURIComponent(ui.data.country)}&v=${photoVersion}`).catch(() => null);
  ui.hasPhoto = !!r?.ok;
  ui.draw();
}

function drawProfile(ui) {
  const back = ui.editing ? () => ((ui.editing = false), (ui.notice = null), ui.draw()) : () => history.length > 1 ? history.back() : go(lobbyRoute());
  replace(ui.screen,
    h("header.screen-head", {}, h("button.icon-btn", { "aria-label": "Volver", onclick: back }, icon("back")), h("h1", {}, ui.editing ? "Editar perfil" : "Mi perfil")),
    h("div.stack.big-identity", {}, photoAvatar(ui.data.name, ui.data.country, 120), h("h2", {}, `${ui.data.name}  ${flag(ui.data.country)}`)),
    ui.editing ? editFields(ui) : profileView(ui),
    ui.notice ? h("p.error", {}, ui.notice) : null,
  );
}

function profileView(ui) {
  const d = ui.data;
  const row = (label, value) => h("div.row.data-row", {}, h("span.grow.muted", {}, label), h("b.ellipsis", {}, value));
  return [
    h("div.stack.data-card", {}, row("Usuario", d.name), row("País", `${flag(d.country)}  ${countryName(d.country)}`), row("Correo", d.email || "Sin correo"), row("Contraseña", "••••••")),
    h("div.row.two-buttons", {},
      h("button.btn.outlined.grow", { onclick: () => statsDialog() }, "Estadísticas"),
      h("button.btn.grow", { onclick: () => ((ui.editing = true), (ui.notice = null), ui.draw()) }, "Editar")),
    h("button.text-btn.block", { onclick: () => leave() }, "Cerrar sesión"),
    deleteButton({ name: d.name, country: d.country }, signOut),
  ];
}

function editFields(ui) {
  const edited = { ...ui.data, password: "" };
  const file = h("input", { type: "file", accept: "image/*", hidden: true, onchange: (e) => upload(e.target.files[0], () => checkPhoto(ui), (m) => ((ui.notice = m), ui.draw())) });
  const save = h("button.btn.grow", { disabled: ui.busy, onclick: () => saveProfile(ui, edited) }, ui.busy ? h("div.spinner.tiny") : "Guardar");
  const valid = () => (save.disabled = ui.busy || edited.name.trim().length < 3 || (edited.password && edited.password.length < 6));
  const field = (label, key, type = "text", extra = {}) => h("div.field", {}, h("label", {}, label), h("input", { type, value: edited[key], oninput: (e) => ((edited[key] = e.target.value), valid()), ...extra }));
  return [
    h("div.row.photo-buttons", {}, file,
      h("button.text-btn", { onclick: () => file.click() }, ui.hasPhoto ? "Cambiar foto" : "Poner foto"),
      ui.hasPhoto ? h("button.text-btn", { onclick: () => removePhoto(() => checkPhoto(ui), (m) => ((ui.notice = m), ui.draw())) }, "Quitar foto") : null),
    field("Usuario", "name", "text", { maxlength: 15 }),
    countryField(edited.country, (code) => (edited.country = code)),
    field("Correo (opcional)", "email", "email"),
    field("Contraseña nueva (opcional)", "password", "password", { autocomplete: "new-password" }),
    h("div.row.two-buttons", {}, h("button.btn.outlined.grow", { onclick: () => ((ui.editing = false), ui.draw()) }, "Cancelar"), save),
  ];
}

async function saveProfile(ui, edited) {
  ui.busy = true;
  ui.draw();
  try {
    const saved = await request("PUT", "/account", { name: edited.name.trim(), country: edited.country, password: edited.password, email: edited.email.trim() }, await token());
    renamed(saved.name, saved.country);
    online.shutDown();
    ui.data = { name: saved.name, country: saved.country, email: saved.email ?? "" };
    ui.editing = false;
    ui.notice = null;
  } catch (e) {
    ui.notice = e.message;
  }
  ui.busy = false;
  ui.draw();
}

function statsDialog() {
  const body = h("div.stack.stats-dialog", {}, h("div.spinner"));
  openDialog((close) => [h("h2", {}, "Estadísticas"), body, actions(h("button.text-btn", { onclick: close }, "Cerrar"))]);
  stats("/stats", body);
}

async function removePhoto(done, fail) {
  try {
    await request("PUT", "/photo", { data: "" }, await token());
    photoChanged();
    done();
  } catch (e) {
    fail(e.message);
  }
}

async function upload(f, done, fail = toast) {
  if (!f) return;
  try {
    const data = await shrink(f);
    await request("PUT", "/photo", { data }, await token());
    photoChanged();
    done();
  } catch (e) {
    fail(e.message || "No se pudo leer esa foto.");
  }
}

export async function savePhoto(data) {
  await request("PUT", "/photo", { data }, await token());
  photoChanged();
}

export async function shrink(f) {
  const bitmap = await createImageBitmap(f);
  const side = Math.min(bitmap.width, bitmap.height);
  const canvas = Object.assign(document.createElement("canvas"), { width: PHOTO_SIDE, height: PHOTO_SIDE });
  canvas.getContext("2d").drawImage(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side, 0, 0, PHOTO_SIDE, PHOTO_SIDE);
  for (let quality = 0.85; quality > 0.3; quality -= 0.1) {
    const url = canvas.toDataURL("image/jpeg", quality);
    const data = url.slice(url.indexOf(",") + 1);
    if (data.length * 0.75 < MAX_BYTES) return data;
  }
  throw new Error("La foto es demasiado grande.");
}

async function leave() {
  if (await confirm("¿Seguro que quieres cerrar sesión?", "Cerrar sesión")) signOut();
}

function signOut() {
  online.shutDown();
  logOut();
  go("", true);
}
