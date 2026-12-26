export function nextGame(lobby, current) {
  const waiting = lobby.adjourned.filter((a) => a.untimed && !a.duplicate && !a.result && a.myTurn);
  const others = waiting.filter(notCurrent(lobby, current));
  return others.sort((a, b) => turnStart(a) - turnStart(b))[0] ?? null;
}

function turnStart(a) {
  return (a.dueAt ?? 0) - (a.deadlineMs ?? 0);
}

function notCurrent(lobby, current) {
  const played = lobby.adjourned.find((a) => isCurrent(a, current));
  if (played) return (a) => a.id !== played.id;
  return (a) => a.opponent !== current.rival;
}

function isCurrent(a, { rival, mine, theirs, myTurn }) {
  return a.untimed && !a.duplicate && !a.result && a.opponent === rival && (a.myScore ?? 0) === mine && (a.rivalScore ?? 0) === theirs && !!a.myTurn === myTurn;
}
