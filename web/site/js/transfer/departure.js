import { server } from "../online/api.js";
import { remember, recall } from "../tabMemory.js";
import { FALLBACK_CURSOR, HOME, OLD_PAGE } from "./places.js";
import { newKeys, randomCode } from "./seal.js";
import { fallbackWaiting, noteAttempt, progress } from "./progress.js";

const PROBE_MS = 2500;
const PLAYING = /^#\/((sala|partida)([-/]|$)|[a-z]+-partida)/;
const CRAWLER = /bot|crawl|spider|slurp|inspection|lighthouse|pagespeed|google-read|facebookexternalhit|preview/i;

export const TICKET = "transfer";

export async function depart() {
  if (!due() || !(await reachable())) return false;
  const { publicKey, privateKey } = await newKeys();
  const code = randomCode();
  const { done, budget } = progress();
  remember(TICKET, { code, privateKey, hash: location.hash, at: Date.now(), fallback: !!done });
  if (!recall(TICKET)) return false;
  location.replace(OLD_PAGE + "#" + [code, publicKey, budget, nextCursor()].join("."));
  return true;
}

function due() {
  const { done, retryAt } = progress();
  return (!done || fallbackWaiting()) && Date.now() >= retryAt && welcome() && noteAttempt();
}

function nextCursor() {
  const { done, cursor, fallbackCursor } = progress();
  return done ? FALLBACK_CURSOR + (fallbackCursor ?? "") : cursor ?? "";
}

function welcome() {
  return location.origin + "/" === HOME && !location.search && window === window.top && navigator.onLine
    && !!globalThis.crypto?.subtle && !CRAWLER.test(navigator.userAgent) && !PLAYING.test(location.hash);
}

async function reachable() {
  const signal = AbortSignal.timeout?.(PROBE_MS);
  if (!signal) return false;
  const answers = [ask(OLD_PAGE, "HEAD", signal), ask(server() + "/transfer", "GET", signal)];
  return Promise.all(answers).then(() => true, () => false);
}

async function ask(url, method, signal) {
  const response = await fetch(url, { method, cache: "no-store", signal });
  if (!response.ok || response.redirected) throw new Error(url);
}
