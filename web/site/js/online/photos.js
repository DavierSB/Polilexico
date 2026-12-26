import { server } from "./api.js";

const RECHECK_MS = 10 * 60_000;
const RETRY_MS = 30_000;
const entries = new Map();

export function photoOf(name, country) {
  const key = keyOf(name, country);
  const entry = entries.get(key) ?? { src: undefined, etag: null, dueAt: 0, loading: null, kept: null };
  entries.set(key, entry);
  if (Date.now() >= entry.dueAt) check(entry, address(name, country));
  return entry;
}

export function forgetPhoto(name, country) {
  entries.delete(keyOf(name, country));
}

function check(entry, url) {
  entry.dueAt = Date.now() + RECHECK_MS;
  entry.loading = load(entry, url).catch(() => failed(entry));
}

async function load(entry, url) {
  const response = await fetch(url, { cache: "no-cache" });
  if (response.status === 404) return (entry.src = null);
  if (!response.ok) return failed(entry);
  const etag = response.headers.get("ETag");
  if (entry.src && etag && etag === entry.etag) return;
  await keep(entry, URL.createObjectURL(await response.blob()));
  entry.etag = etag;
}

async function keep(entry, src) {
  const image = new Image();
  image.src = src;
  await image.decode();
  entry.kept = image;
  entry.src = src;
}

function failed(entry) {
  entry.dueAt = Date.now() + RETRY_MS;
}

function address(name, country) {
  return `${server()}/photo?name=${encodeURIComponent(name)}&country=${encodeURIComponent(country ?? "")}`;
}

function keyOf(name, country) {
  return name.trim().toLowerCase() + "|" + (country ?? "");
}
