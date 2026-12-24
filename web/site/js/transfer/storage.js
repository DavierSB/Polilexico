import { openRecords, STORE } from "../recordsDb.js";

const PREFIX = "lexico.";

export function readStore() {
  const keys = Object.keys(localStorage).filter((k) => k.startsWith(PREFIX));
  return Object.fromEntries(keys.map((k) => [k.slice(PREFIX.length), parsed(localStorage.getItem(k))]).filter(([, v]) => v !== undefined));
}

export function writeStore(changes) {
  const before = Object.keys(changes).map((key) => [PREFIX + key, localStorage.getItem(PREFIX + key)]);
  try {
    Object.entries(changes).forEach(([key, value]) => localStorage.setItem(PREFIX + key, JSON.stringify(value)));
  } catch (e) {
    before.forEach(([key, text]) => text === null && localStorage.removeItem(key));
    before.forEach(([key, text]) => text !== null && localStorage.setItem(key, text));
    throw e;
  }
}

export async function newestGames(before, budget) {
  const base = await openRecords();
  return new Promise((resolve, reject) => {
    const games = [];
    let bytes = 0;
    const range = before ? IDBKeyRange.upperBound(before, true) : null;
    const request = base.transaction(STORE, "readonly").objectStore(STORE).openCursor(range, "prev");
    request.onerror = () => reject(request.error);
    request.onsuccess = () => {
      const cursor = request.result;
      if (!cursor) return resolve({ games, done: true });
      if (games.length && bytes >= budget) return resolve({ games, done: false });
      games.push(cursor.value);
      bytes += weight(cursor.value);
      cursor.continue();
    };
  });
}

export async function addGames(games) {
  const base = await openRecords();
  return new Promise((resolve, reject) => {
    const work = base.transaction(STORE, "readwrite");
    work.oncomplete = () => (base.close(), resolve());
    work.onabort = () => (base.close(), reject(work.error));
    games.forEach((game) => addMissing(work.objectStore(STORE), game));
  });
}

function addMissing(store, game) {
  store.getKey(game.id).onsuccess = (e) => e.target.result === undefined && store.add(game);
}

function weight(game) {
  return (game.text?.length ?? 0) + (game.gcg?.length ?? 0);
}

function parsed(text) {
  try {
    return JSON.parse(text);
  } catch {
    return undefined;
  }
}
