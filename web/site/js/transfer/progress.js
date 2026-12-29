import { load, save } from "../store.js";
import { FALLBACK_ROUND } from "./places.js";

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

export function fallbackWaiting() {
  const { fallback, round } = progress();
  return !!fallback || (round ?? 0) < FALLBACK_ROUND;
}

export function noteFallback() {
  save(KEY, { ...progress(), fallback: true, fallbackCursor: undefined, fails: 0, retryAt: 0 });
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
  save(KEY, { ...kept(), done: true, ...settled() });
  return false;
}

export function noteSuccess(parcel, tookMs) {
  if (parcel.done) return save(KEY, { ...kept(), done: true });
  save(KEY, { ...paced(tookMs), stored: true, cursor: parcel.cursor });
}

export function noteFallbackSuccess(parcel, tookMs) {
  if (parcel.done) return save(KEY, { ...kept(), done: true, ...settled() });
  save(KEY, { ...paced(tookMs), fallbackCursor: parcel.cursor });
}

export function withTaken(taken) {
  return { [KEY]: { ...progress(), taken } };
}

function kept() {
  const { taken, round, fallback } = progress();
  return { taken, round, fallback };
}

function settled() {
  return { fallback: undefined, round: FALLBACK_ROUND || undefined };
}

function paced(tookMs) {
  const pace = Math.min(4, Math.max(0.25, TARGET_MS / tookMs));
  return { ...progress(), budget: within(progress().budget * pace), fails: 0, retryAt: 0 };
}

function within(budget) {
  return Math.round(Math.min(LARGEST_BUDGET, Math.max(SMALLEST_BUDGET, budget)));
}
