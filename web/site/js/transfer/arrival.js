import { server } from "../online/api.js";
import { recall, forget } from "../tabMemory.js";
import { depart, TICKET } from "./departure.js";
import { mergeStore } from "./merge.js";
import { takenFrom, untaken } from "./fallback.js";
import { addGames, readStore, writeStore } from "./storage.js";
import { FALLBACK_MARK, NOTHING } from "./places.js";
import { fallbackWaiting, noteFallback, noteFallbackSuccess, noteLostTrip, noteNothing, noteSuccess, progress, withTaken } from "./progress.js";
import { unseal } from "./seal.js";

const COLLECT_MS = 8000;

export async function settle() {
  adoptMark();
  const ticket = recall(TICKET);
  if (!ticket) return progress().done && !fallbackWaiting() ? false : depart();
  forget(TICKET);
  const nothing = location.hash === NOTHING;
  if (nothing) history.replaceState(history.state, "", location.pathname);
  if (!location.hash && ticket.hash) history.replaceState(history.state, "", ticket.hash);
  if (nothing) return noteNothing();
  await receive(ticket).catch(noteLostTrip);
  return false;
}

function adoptMark() {
  if (location.hash !== FALLBACK_MARK && !location.hash.startsWith(FALLBACK_MARK + "/")) return;
  const screen = location.hash.slice(FALLBACK_MARK.length);
  history.replaceState(history.state, "", screen ? "#" + screen : location.pathname);
  noteFallback();
}

async function receive(ticket) {
  const parcel = await unseal(await collect(ticket.code), ticket.privateKey);
  await addGames(parcel.games);
  return ticket.fallback ? receiveFallback(parcel, ticket) : receiveOld(parcel, ticket);
}

function receiveFallback(parcel, ticket) {
  if (parcel.store) addFallback(parcel.store);
  noteFallbackSuccess(parcel, Date.now() - ticket.at);
}

function addFallback(store) {
  const { statsReset, ...changes } = mergeStore(readStore(), untaken(store, progress().taken));
  writeStore({ ...changes, ...withTaken(takenFrom(store)) });
}

function receiveOld(parcel, ticket) {
  if (parcel.store && !progress().stored && !progress().done) writeStore(mergeStore(readStore(), parcel.store));
  noteSuccess(parcel, Date.now() - ticket.at);
}

async function collect(code) {
  const response = await fetch(`${server()}/transfer/${code}`, { cache: "no-store", signal: AbortSignal.timeout(COLLECT_MS) });
  if (!response.ok) throw new Error(String(response.status));
  return new Uint8Array(await response.arrayBuffer());
}
