const CURVE = { name: "ECDH", namedCurve: "P-256" };
const PUBLIC_BYTES = 65;
const IV_BYTES = 12;
const PLAIN = 0;
const GZIP = 1;

export const canCompress = () => typeof CompressionStream === "function";

export async function newKeys() {
  const pair = await crypto.subtle.generateKey(CURVE, true, ["deriveKey"]);
  return { publicKey: hex(await exportPublic(pair)), privateKey: await crypto.subtle.exportKey("jwk", pair.privateKey) };
}

export function randomCode() {
  return hex(crypto.getRandomValues(new Uint8Array(32)));
}

export async function seal(value, publicKey) {
  const pair = await crypto.subtle.generateKey(CURVE, true, ["deriveKey"]);
  const key = await sharedKey(await importPublic(unhex(publicKey)), pair.privateKey);
  const iv = crypto.getRandomValues(new Uint8Array(IV_BYTES));
  const body = await crypto.subtle.encrypt({ name: "AES-GCM", iv }, key, await pack(value));
  return joined([await exportPublic(pair), iv, new Uint8Array(body)]);
}

export async function unseal(bytes, privateKey) {
  const own = await crypto.subtle.importKey("jwk", privateKey, CURVE, false, ["deriveKey"]);
  const key = await sharedKey(await importPublic(bytes.slice(0, PUBLIC_BYTES)), own);
  const iv = bytes.slice(PUBLIC_BYTES, PUBLIC_BYTES + IV_BYTES);
  return unpack(new Uint8Array(await crypto.subtle.decrypt({ name: "AES-GCM", iv }, key, bytes.slice(PUBLIC_BYTES + IV_BYTES))));
}

function sharedKey(publicKey, privateKey) {
  return crypto.subtle.deriveKey({ name: "ECDH", public: publicKey }, privateKey, { name: "AES-GCM", length: 256 }, false, ["encrypt", "decrypt"]);
}

function importPublic(raw) {
  return crypto.subtle.importKey("raw", raw, CURVE, false, []);
}

async function exportPublic(pair) {
  return new Uint8Array(await crypto.subtle.exportKey("raw", pair.publicKey));
}

async function pack(value) {
  const text = new TextEncoder().encode(JSON.stringify(value));
  if (!canCompress()) return joined([Uint8Array.of(PLAIN), text]);
  return joined([Uint8Array.of(GZIP), await through(text, new CompressionStream("gzip"))]);
}

async function unpack(bytes) {
  const body = bytes.subarray(1);
  const text = bytes[0] === GZIP ? await through(body, new DecompressionStream("gzip")) : body;
  return JSON.parse(new TextDecoder().decode(text));
}

async function through(bytes, stream) {
  return new Uint8Array(await new Response(new Blob([bytes]).stream().pipeThrough(stream)).arrayBuffer());
}

function joined(parts) {
  const out = new Uint8Array(parts.reduce((n, p) => n + p.length, 0));
  parts.reduce((at, p) => (out.set(p, at), at + p.length), 0);
  return out;
}

function hex(bytes) {
  return [...bytes].map((b) => b.toString(16).padStart(2, "0")).join("");
}

function unhex(text) {
  return Uint8Array.from(text.match(/../g) ?? [], (pair) => parseInt(pair, 16));
}
