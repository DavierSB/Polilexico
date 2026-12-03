import { readFileSync } from "node:fs";
import { Lexicon } from "../site/js/study/lexicon.js";
import { spec } from "../site/js/study/filter.js";

const dir = new URL("../../android/game/src/main/assets/lexicon/", import.meta.url);
const read = (name) => readFileSync(new URL(name, dir), "utf8");
const lexicon = new Lexicon({ "families.tsv": read("families.tsv"), "words.tsv": read("words.tsv"), "similar.tsv": read("similar.tsv") });

const lengths = [[2, 3], [4, 5], [2, 6], [6, 6], [7, 7], [8, 9]];
const handless = lengths.flatMap(([minLength, maxLength]) => {
  const s = spec({ contains: "q", minLength, maxLength });
  const filter = s.filter();
  return lexicon.filter(s).filter((f) => !lexicon.forms(f).some((w) => filter.matches(w.head))).map((f) => `${minLength}-${maxLength} ${f.key}`);
});
const qShort = lexicon.filter(spec({ contains: "q", minLength: 4, maxLength: 5 })).map((f) => f.key);
const checks = {
  todasDanMano: handless.length === 0,
  sinJaquir: !qShort.includes("v:jaquir"),
  sinLamber: !qShort.includes("v:lamber"),
};
const fails = Object.entries(checks).filter(([, ok]) => !ok).map(([name]) => name);
console.log(`listas: ${fails.length ? "falla " + fails.join(", ") + " " + handless.slice(0, 5).join(", ") : "ok"} (con Q 4–5: ${qShort.length})`);
process.exit(fails.length ? 1 : 0);
