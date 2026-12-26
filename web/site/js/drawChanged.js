import { replace } from "./dom.js";

const CLOCKS = new Set(["at", "myMs", "rivalMs"]);
const drawn = new WeakMap();

export function drawChanged(el, data, build) {
  const key = JSON.stringify(data, (name, value) => (CLOCKS.has(name) ? undefined : value));
  if (drawn.get(el) === key) return false;
  drawn.set(el, key);
  replace(el, build());
  return true;
}

export function thisMinute() {
  return Math.floor(Date.now() / 60_000);
}
