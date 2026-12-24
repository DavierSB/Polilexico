import { HOME, NOTHING, SERVER } from "./js/transfer/places.js";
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

async function deliver([, code, publicKey, budget, before]) {
  const share = canCompress() ? 1 : UNCOMPRESSED_SHARE;
  const { games, done } = await newestGames(before, Number(budget) / share);
  const parcel = { store: before ? null : readStore(), games, done, cursor: games.at(-1)?.id ?? before };
  if (isEmpty(parcel)) return NOTHING;
  const body = await seal(parcel, publicKey);
  await fetch(`${SERVER}/transfer/${code}`, { method: "PUT", body, signal: abort.signal });
  return "";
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
