import { call, exit } from "./harness.mjs";

const rackOf = async (m) => (await call("classicRead", m)).Rack;

const first = await call("endgameNew", 2, 8, -200, 200, "anywhere", 0, 0, false);
const rack = await rackOf(first);
await call("classicPlay", first, "pasar");
const retried = await call("endgameRetry", first);
const again = await rackOf(retried);
const classic = await call("classicNew", "HastyBot", 0, 0, 0, false);
const checks = {
  finalReintentable: await call("endgameCanRetry", first),
  mismoAtril: again === rack,
  reintentoReintentable: await call("endgameCanRetry", retried),
  clasicaNo: !(await call("endgameCanRetry", classic)),
};
const fails = Object.entries(checks).filter(([, ok]) => !ok).map(([name]) => name);
console.log(`reintentar final: ${fails.length ? "falla " + fails.join(", ") : "ok"} (${rack} → ${again})`);
exit(fails.length ? 1 : 0);
