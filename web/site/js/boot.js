const TRIES = "lexico.tab.bootTries";
const MOST_TRIES = 4;
const PAUSE_MS = 1000;

start();

async function start() {
  if (await leaving()) return;
  await import("./main.js").then(forgetTries, retry);
}

function leaving() {
  return import("./transfer/arrival.js").then((arrival) => arrival.settle()).catch(() => false);
}

function retry(error) {
  const tries = countTry();
  if (tries < MOST_TRIES) setTimeout(() => location.reload(), PAUSE_MS * tries);
  throw error;
}

function countTry() {
  try {
    const tries = Number(sessionStorage.getItem(TRIES)) + 1;
    sessionStorage.setItem(TRIES, tries);
    return tries;
  } catch {
    return MOST_TRIES;
  }
}

function forgetTries() {
  try {
    sessionStorage.removeItem(TRIES);
  } catch {
    return;
  }
}
