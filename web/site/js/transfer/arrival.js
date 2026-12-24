import { server } from "../online/api.js";
import { recall, forget } from "../tabMemory.js";
import { depart, TICKET } from "./departure.js";
import { mergeStore } from "./merge.js";
import { addGames, readStore, writeStore } from "./storage.js";
import { NOTHING } from "./places.js";
import { noteLostTrip, noteNothing, noteSuccess, progress } from "./progress.js";
import { unseal } from "./seal.js";

const COLLECT_MS = 8000;

export async function settle() {
  const ticket = recall(TICKET);
  if (!ticket) return progress().done ? false : depart();
  forget(TICKET);
  const nothing = location.hash === NOTHING;
  if (nothing) history.replaceState(history.state, "", location.pathname);
  if (!location.hash && ticket.hash) history.replaceState(history.state, "", ticket.hash);
  if (nothing) return noteNothing();
  await receive(ticket).catch(noteLostTrip);
  return false;
}

async function receive(ticket) {
  const parcel = await unseal(await collect(ticket.code), ticket.privateKey);
  await addGames(parcel.games);
  if (parcel.store && !progress().stored && !progress().done) writeStore(mergeStore(readStore(), parcel.store));
  noteSuccess(parcel, Date.now() - ticket.at);
}

async function collect(code) {
  const response = await fetch(`${server()}/transfer/${code}`, { cache: "no-store", signal: AbortSignal.timeout(COLLECT_MS) });
  if (!response.ok) throw new Error(String(response.status));
  return new Uint8Array(await response.arrayBuffer());
}
