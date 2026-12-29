import { FALLBACK_AREA, MAIN_AREA } from "./js/area.js";
import { FALLBACK_CURSOR, HOME, NOTHING, SERVER } from "./js/transfer/places.js";
import { seal, canCompress } from "./js/transfer/seal.js";
import { readStore, newestGames } from "./js/transfer/storage.js";

const LIMIT_MS = 8000;
const UNCOMPRESSED_SHARE = 8;
const REQUEST = /^#([0-9a-f]{64})\.([0-9a-f]{130})\.(\d+)\.(\d*)$/;

const asked = trusted() ? location.hash.match(REQUEST) : null;
history.replaceState(null, "", location.pathname);
const abort = new AbortController();
Promise.race([asked && deliver(asked), timeUp()]).catch(() => "").then(leave);

function trusted() {
  return window === window.top && document.referrer !== "" && new URL(document.referrer).origin + "/" === HOME;
}

async function deliver([, code, publicKey, budget, cursor]) {
  const { from, before } = asksFallback(cursor) ? { from: FALLBACK_AREA, before: cursor.slice(1) } : { from: MAIN_AREA, before: cursor };
  const parcel = await parcelOf(from, before, Number(budget));
  if (isEmpty(parcel) && isEmpty(await parcelOf(FALLBACK_AREA, "", 0))) return NOTHING;
  const body = await seal(parcel, publicKey);
  await fetch(`${SERVER}/transfer/${code}`, { method: "PUT", body, signal: abort.signal });
  return "";
}

function asksFallback(cursor) {
  return cursor.startsWith(FALLBACK_CURSOR);
}

async function parcelOf(from, before, budget) {
  const share = canCompress() ? 1 : UNCOMPRESSED_SHARE;
  const { games, done } = await newestGames(before, budget / share, from);
  return { store: before ? null : readStore(from), games, done, cursor: games.at(-1)?.id ?? before };
}

function isEmpty({ store, games, done }) {
  return done && !games.length && !!store && !Object.keys(store).length;
}

function timeUp() {
  return new Promise((resolve) => asked && setTimeout(resolve, LIMIT_MS, ""));
}

function leave(news) {
  abort.abort();
  location.replace(HOME + (news || ""));
}
