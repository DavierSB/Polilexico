const KEEP_CHAT = 300;
const BEST = /^(duplicate|poli|recall|sprint|anagram)Record\./;
const NEVER = new Set(["server", "transfer"]);

const RULES = {
  savedGames: (mine, old) => ({ ...old, ...mine }),
  wordLists: mergeLists,
  abandoned: addCounts,
  ignored: union,
  tourSeen: union,
  chatLog: mergeChat,
};

export function mergeStore(mine, old) {
  const kept = Object.entries(old).filter(([key]) => !NEVER.has(key));
  const changes = Object.fromEntries(kept.map(([key, value]) => [key, key in mine ? mergeValue(key, mine[key], value) : value]));
  if (mine.statsReset) changes.statsReset = shiftReset(mine.statsReset, old.abandoned);
  return changes;
}

function mergeValue(key, mine, old) {
  if (BEST.test(key)) return Math.max(mine, old);
  return RULES[key]?.(mine, old) ?? mine;
}

function mergeLists(mine, old) {
  const olds = new Map(old.map((l) => [l.id, l]));
  const own = new Set(mine.map((l) => l.id));
  return [...old.filter((l) => !own.has(l.id)), ...mine.map((l) => (olds.has(l.id) ? mergeList(l, olds.get(l.id)) : l))];
}

function mergeList(mine, old) {
  const most = (field) => Math.max(mine[field] ?? 0, old[field] ?? 0);
  return { ...mine, learned: union(old.learned ?? [], mine.learned ?? []), studied: most("studied"), completions: most("completions"), used: most("used") };
}

function addCounts(mine, old) {
  const sum = { ...old };
  Object.entries(mine).forEach(([mode, n]) => (sum[mode] = (sum[mode] ?? 0) + n));
  return sum;
}

function shiftReset(reset, oldAbandoned) {
  return { ...reset, abandoned: addCounts(reset.abandoned ?? {}, oldAbandoned ?? {}) };
}

function mergeChat(mine, old) {
  const lines = new Map([...old, ...mine].map((line) => [JSON.stringify(line), line]));
  return [...lines.values()].sort((a, b) => a.at - b.at).slice(-KEEP_CHAT);
}

function union(a, b) {
  return [...new Set([...a, ...b])];
}
