const PRIVATE = new Set(["session", "statsReset"]);

const RULES = { abandoned: addedCounts, savedGames: changedGames, wordLists: changedLists };

export function untaken(store, taken = {}) {
  const shared = Object.entries(store).filter(([key]) => !PRIVATE.has(key));
  return Object.fromEntries(shared.map(([key, value]) => [key, RULES[key]?.(value, taken[key] ?? {}) ?? value]));
}

export function takenFrom({ abandoned = {}, savedGames = {}, wordLists = [] }) {
  return {
    abandoned,
    savedGames: Object.fromEntries(Object.entries(savedGames).map(([id, game]) => [id, game.updatedAt])),
    wordLists: Object.fromEntries(wordLists.map((list) => [list.id, stateOf(list)])),
  };
}

function addedCounts(counts, before) {
  return Object.fromEntries(Object.entries(counts).map(([mode, n]) => [mode, Math.max(0, n - (before[mode] ?? 0))]));
}

function changedGames(games, before) {
  return Object.fromEntries(Object.entries(games).filter(([id, game]) => before[id] !== game.updatedAt));
}

function changedLists(lists, before) {
  return lists.filter((list) => before[list.id] !== stateOf(list));
}

function stateOf({ learned = [], studied, completions, used }) {
  return [learned.length, studied, completions, used].join(".");
}
