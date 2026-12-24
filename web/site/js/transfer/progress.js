import { load, save } from "../store.js";

const KEY = "transfer";
const COOLDOWN_MS = 10 * 60 * 1000;
const LONGEST_COOLDOWN_MS = 24 * 60 * 60 * 1000;
const TARGET_MS = 2500;
const FIRST_BUDGET = 3_000_000;
const SMALLEST_BUDGET = 300_000;
const LARGEST_BUDGET = 40_000_000;

export function progress() {
  return { budget: FIRST_BUDGET, fails: 0, retryAt: 0, ...load(KEY, {}) };
}

export function noteAttempt() {
  const p = progress();
  const wait = Math.min(COOLDOWN_MS * 2 ** p.fails, LONGEST_COOLDOWN_MS);
  save(KEY, { ...p, fails: p.fails + 1, retryAt: Date.now() + wait });
  return load(KEY, null) !== null;
}

export function noteLostTrip() {
  const p = progress();
  save(KEY, { ...p, budget: within(p.budget / 2) });
}

export function noteNothing() {
  save(KEY, { done: true });
  return false;
}

export function noteSuccess(parcel, tookMs) {
  if (parcel.done) return save(KEY, { done: true });
  const pace = Math.min(4, Math.max(0.25, TARGET_MS / tookMs));
  save(KEY, { ...progress(), budget: within(progress().budget * pace), fails: 0, retryAt: 0, stored: true, cursor: parcel.cursor });
}

function within(budget) {
  return Math.round(Math.min(LARGEST_BUDGET, Math.max(SMALLEST_BUDGET, budget)));
}
