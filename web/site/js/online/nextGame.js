export function nextGame(lobby, current) {
  return waitingGames(untimedGames(lobby), current)[0] ?? null;
}

export function neighbours(lobby, current) {
  const untimed = untimedGames(lobby);
  const waiting = waitingGames(untimed, current);
  if (!waiting.length) return null;
  const played = untimed.find((a) => isCurrent(a, current));
  return {
    previous: (played && waiting.findLast((a) => oldestFirst(a, played) < 0)) ?? waiting.at(-1),
    next: (played && waiting.find((a) => oldestFirst(a, played) > 0)) ?? waiting[0],
  };
}

function untimedGames(lobby) {
  return lobby.adjourned.filter((a) => a.untimed && !a.duplicate && !a.result);
}

function waitingGames(untimed, current) {
  const stale = !current.id && !untimed.some((a) => isCurrent(a, current));
  const others = untimed.filter((a) => a.myTurn && !isCurrent(a, current) && !(stale && a.opponent === current.rival));
  return (others.length ? others : twins(untimed, current)).sort(oldestFirst);
}

function twins(untimed, current) {
  const alike = untimed.filter((a) => !current.id && a.myTurn && isCurrent(a, current));
  return alike.length > 1 ? alike : [];
}

function oldestFirst(a, b) {
  return turnStart(a) - turnStart(b) || (a.id === b.id ? 0 : a.id < b.id ? -1 : 1);
}

function turnStart(a) {
  return (a.dueAt ?? 0) - (a.deadlineMs ?? 0);
}

function isCurrent(a, current) {
  return current.id ? a.id === current.id : looksLike(a, current);
}

function looksLike(a, { rival, mine, theirs, myTurn }) {
  return a.opponent === rival && (a.myScore ?? 0) === mine && (a.rivalScore ?? 0) === theirs && !!a.myTurn === myTurn;
}
