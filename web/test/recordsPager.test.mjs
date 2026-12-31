import test from "node:test";
import assert from "node:assert/strict";
import { nextPage } from "../site/js/online/recordsPager.js";

const pages = (...empty) => empty.map((e) => ({ empty: e }));

test("records rotate through every period and start again", () => {
  assert.equal(nextPage(pages(false, false, false), 0), 1);
  assert.equal(nextPage(pages(false, false, false), 2), 0);
});

test("rotation skips empty periods", () => {
  assert.equal(nextPage(pages(false, false, true), 1), 0);
  assert.equal(nextPage(pages(false, true, true), 0), 0);
});
