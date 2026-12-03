import { call, readFile, exit } from "./harness.mjs";

const read = (m) => call("classicRead", m);

const pause = () => new Promise((resolve) => setTimeout(resolve, 50));

async function myTurn(m) {
  for (let i = 0; i < 400; i++) {
    const s = await read(m);
    if (s.Result || s.Status.HumanToMove) return s;
    await pause();
  }
  return read(m);
}

const first = await call("endgameNew", 2, 8, -200, 200, "anywhere", 0, 0, false);
const start = await myTurn(first);
let state = start;
for (let i = 0; i < 60 && !state.Result; i++) {
  await call("classicPlay", first, "pasar");
  state = await myTurn(first);
}
const path = state.Result?.RecordPath ?? "";
const text = await readFile(path);
const gcg = await readFile(path.replace(/-log\.json$/, ".gcg"));
const replayable = await call("endgameCanRetryRecord", text);
const replayed = replayable ? await myTurn(await call("endgameRetryRecord", text, gcg, 0, 0, true)) : {};
const checks = {
  terminada: !!state.Result,
  reintentableDesdeRegistro: replayable,
  mismoAtril: replayed.Rack === start.Rack,
  mismoTablero: JSON.stringify(replayed.Board) === JSON.stringify(start.Board),
  sinResultado: !replayed.Result,
};
const fails = Object.entries(checks).filter(([, ok]) => !ok).map(([name]) => name);
console.log(`volver a jugar final: ${fails.length ? "falla " + fails.join(", ") : "ok"} (${start.Rack} → ${replayed.Rack})`);
exit(fails.length ? 1 : 0);
