import { readFileSync } from "node:fs";
import { mergeStore } from "../site/js/transfer/merge.js";
import { takenFrom, untaken } from "../site/js/transfer/fallback.js";
import { newKeys, seal, unseal, randomCode } from "../site/js/transfer/seal.js";
import { HOME, OLD_PAGE, SERVER } from "../site/js/transfer/places.js";

const same = (a, b) => JSON.stringify(a) === JSON.stringify(b);
const read = (path) => readFileSync(new URL(path, import.meta.url), "utf8");

const mine = {
  session: { name: "Nueva" }, server: "https://nuevo", sounds: false, abandoned: { classic: 1 },
  statsReset: { at: 900, abandoned: { classic: 1 } },
  savedGames: { a: { text: "nueva" }, c: { text: "c" } },
  wordLists: [{ id: "d-x", name: "X", learned: ["b", "c"], studied: 2, completions: 0, used: 9 }, { id: "n", learned: ["z"] }],
  "duplicateRecord.10_60000_void": 700, "sprintRecord.easy.1.3.true": 9, ignored: ["ana|CU"], tourSeen: ["t2"],
  chatLog: [{ at: 5, text: "hola" }, { at: 7, text: "nuevo" }],
};
const old = {
  session: { name: "Vieja" }, server: "https://viejo", transfer: { done: true }, sounds: true, vibration: false, abandoned: { classic: 4, duplicate: 2 },
  savedGames: { a: { text: "vieja" }, b: { text: "b" } },
  wordLists: [{ id: "d-x", name: "X", learned: ["a", "b"], studied: 5, completions: 1, used: 3 }, { id: "v", learned: ["q"] }],
  "duplicateRecord.10_60000_void": 650, "sprintRecord.easy.1.3.true": 12, "anagramRecord.easy.1.3": 4, ignored: ["ana|CU", "beto|ES"], tourSeen: ["t1"],
  chatLog: [{ at: 1, text: "viejo" }, { at: 5, text: "hola" }],
};
const before = JSON.stringify([mine, old]);
const merged = { ...mine, ...mergeStore(mine, old) };
const list = (id) => merged.wordLists.find((l) => l.id === id);

const keys = await newKeys();
const other = await newKeys();
const parcel = { store: old, games: [{ id: "1", text: "ñandú ".repeat(5000) }], done: true };
const sealed = await seal(parcel, keys.publicKey);
const tampered = sealed.slice();
tampered[200] ^= 1;
const refuses = (bytes, key) => unseal(bytes, key).then(() => false, () => true);
const compression = globalThis.CompressionStream;
delete globalThis.CompressionStream;
const plain = await seal(parcel, keys.publicKey);
globalThis.CompressionStream = compression;

const spare = { session: { name: "R" }, statsReset: { at: 1 }, abandoned: { classic: 2 }, savedGames: { r: { text: "r", updatedAt: 5 } }, wordLists: [{ id: "r", learned: ["a"], studied: 0, completions: 0, used: 1 }] };
const first = untaken(spare);
const second = untaken({ ...spare, abandoned: { classic: 3, duplicate: 1 }, savedGames: { ...spare.savedGames, s: { text: "s", updatedAt: 6 } }, wordLists: [{ ...spare.wordLists[0], learned: ["a", "b"] }] }, takenFrom(spare));
const repeated = untaken(spare, takenFrom(spare));

const checks = {
  respaldoPrivado: !("session" in first) && !("statsReset" in first) && first.abandoned.classic === 2 && !!first.savedGames.r && first.wordLists.length === 1,
  respaldoSoloLoNuevo: same(second.abandoned, { classic: 1, duplicate: 1 }) && same(Object.keys(second.savedGames), ["s"]) && second.wordLists.length === 1,
  respaldoRepetido: repeated.abandoned.classic === 0 && !Object.keys(repeated.savedGames).length && !repeated.wordLists.length,
  sesionNueva: merged.session.name === "Nueva" && merged.sounds === false && merged.vibration === false,
  sesionVieja: mergeStore({}, old).session.name === "Vieja",
  servidorNoSeCopia: merged.server === "https://nuevo" && !("server" in mergeStore({}, old)) && !("transfer" in mergeStore({}, old)),
  partidasEnCurso: merged.savedGames.a.text === "nueva" && merged.savedGames.b.text === "b" && merged.savedGames.c.text === "c",
  listas: same([...list("d-x").learned].sort(), ["a", "b", "c"]) && list("d-x").studied === 5 && list("d-x").completions === 1 && list("d-x").used === 9 && !!list("v") && !!list("n"),
  abandonadas: merged.abandoned.classic === 5 && merged.abandoned.duplicate === 2,
  reinicio: merged.statsReset.at === 900 && merged.statsReset.abandoned.classic === 5 && merged.statsReset.abandoned.duplicate === 2,
  reinicioViejo: mergeStore({ abandoned: { classic: 1 } }, { statsReset: { at: 1, abandoned: { classic: 4 } }, abandoned: { classic: 4 } }).statsReset.abandoned.classic === 4,
  records: merged["duplicateRecord.10_60000_void"] === 700 && merged["sprintRecord.easy.1.3.true"] === 12 && merged["anagramRecord.easy.1.3"] === 4,
  ignorados: same(merged.ignored, ["ana|CU", "beto|ES"]) && merged.tourSeen.length === 2,
  chat: same(merged.chatLog.map((l) => l.text), ["viejo", "hola", "nuevo"]),
  noTocaLosOriginales: before === JSON.stringify([mine, old]),
  cifrado: same(await unseal(sealed, keys.privateKey), parcel) && sealed.length < 2000,
  sinComprimir: plain.length > sealed.length && same(await unseal(plain, keys.privateKey), parcel),
  otraClave: await refuses(sealed, other.privateKey),
  alterado: await refuses(tampered, keys.privateKey),
  codigo: /^[0-9a-f]{64}$/.test(randomCode()) && /^[0-9a-f]{130}$/.test(keys.publicKey),
  direcciones: read("../site/js/online/api.js").includes(`"${SERVER}"`) && read("../site/index.html").includes(`rel="canonical" href="${HOME}"`) && OLD_PAGE.startsWith("https://polilexico.github.io/"),
};
const fails = Object.entries(checks).filter(([, ok]) => !ok).map(([name]) => name);
console.log(`traspaso: ${fails.length ? "falla " + fails.join(", ") : "ok"} (${Object.keys(checks).length} comprobaciones)`);
process.exit(fails.length ? 1 : 0);
