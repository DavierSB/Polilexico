import { request, token } from "./api.js";

const REFRESH_MS = 30_000;
export const NO_ONLINE_PROFILE = "Crea tu perfil en línea para ver los torneos.";
export const SESSION_EXPIRED = "La sesión caducó: vuelve a entrar.";
export const TOUR_MAX = 8;
export const TOUR_LIMIT = 2;

export function watchTours(fn) {
  let stopped = false;
  let timer = null;
  const tick = async () => {
    const key = await token();
    const result = key ? await tours(key) : { error: NO_ONLINE_PROFILE };
    if (stopped) return;
    fn(result);
    if (key) timer = setTimeout(tick, REFRESH_MS);
  };
  tick();
  return () => ((stopped = true), clearTimeout(timer));
}

export async function openTours() {
  const key = await token();
  if (!key) return [];
  const result = await tours(key);
  const list = result.list ?? [];
  return atTourLimit(list) ? [] : list.filter((t) => t.state === "open");
}

function atTourLimit(list) {
  return list.filter((t) => t.joined && !t.test && t.state !== "ended").length >= TOUR_LIMIT;
}

async function tours(key) {
  return request("GET", "/tournaments", null, key).then((d) => ({ list: d.tournaments ?? [] }), (e) => ({ error: e.message }));
}

export async function tourDetail(id) {
  const key = await token();
  if (!key) throw new Error(NO_ONLINE_PROFILE);
  return request("GET", "/tournament?id=" + encodeURIComponent(id), null, key);
}

export async function tourAction(action, id) {
  const key = await token();
  if (!key) throw new Error(NO_ONLINE_PROFILE);
  return request("POST", "/tournament/" + action, { id }, key);
}

export async function ranking(query) {
  return request("GET", "/ranking?q=" + encodeURIComponent(query)).then((d) => ({ list: d.players ?? [] }), (e) => ({ error: e.message }));
}

export function openTour(list) {
  const open = (list ?? []).filter((t) => t.state === "open");
  return open.find((t) => !t.test) ?? open[0] ?? null;
}

export function pointsText(points) {
  const whole = Math.trunc(points);
  const half = points - whole >= 0.5;
  if (whole === 0 && half) return "½";
  return half ? `${whole}½` : `${whole}`;
}

export function tourKind(t) {
  if (t.test) return "Prueba";
  if (t.state === "ended") return "Terminado";
  if (t.state === "open" && t.joined && t.players < 4) return "Inscrito";
  if (t.state === "open" && t.players < 4) return "Inscripción abierta";
  return "Jugando";
}

export function tourDetailLine(t) {
  const ended = t.state === "ended";
  if (ended && t.champion) return `Campeón: ${t.champion}`;
  if (ended) return "Terminado";
  if (t.joined && t.myPlace > 0 && t.players >= 4 && !myPlayed(t)) return `${t.myLeft ?? 0} por jugar`;
  if (t.joined && t.myPlace > 0 && t.players >= 4) return `Vas ${t.myPlace}.º · ${pointsText(t.myPoints ?? 0)} pts · ${t.myLeft ?? 0} por jugar`;
  if (t.state === "open") return `${t.players}/${TOUR_MAX} jugadores`;
  if (t.leader) return `Líder: ${t.leader}`;
  return `${t.players} jugadores`;
}

export function myPlayed(t) {
  return 2 * (t.players - 1) - (t.myLeft ?? 0);
}

export function highlighted(t) {
  return t.state === "open" && !t.joined && !t.test;
}
