import assert from "node:assert/strict";
import { nextGame, neighbours } from "../site/js/online/nextGame.js";

const current = { rival: "Ana", mine: 20, theirs: 0, myTurn: false };
const game = (id, opponent, start, more = {}) => ({ id, opponent, untimed: true, myTurn: true, deadlineMs: 100, dueAt: start + (more.deadlineMs ?? 100), ...more });
const next = (...adjourned) => nextGame({ adjourned }, current)?.id ?? null;

assert.equal(next(game("new", "Beto", 50, { deadlineMs: 10 }), game("old", "Carla", 5, { deadlineMs: 900 })), "old");
assert.equal(next(game("a", "Beto", 1, { myTurn: false }), game("b", "Beto", 1, { untimed: false }), game("c", "Beto", 1, { result: "win" }), game("d", "Beto", 1, { duplicate: true })), null);
assert.equal(next(game("here", "Ana", 1)), null);
assert.equal(next(game("here", "Ana", 9, { myScore: 20, myTurn: undefined }), game("back", "Ana", 3)), "back");

const around = (...adjourned) => {
  const found = neighbours({ adjourned }, current);
  return found && [found.previous.id, found.next.id];
};
const here = game("here", "Ana", 5, { myScore: 20, myTurn: undefined });
assert.deepEqual(around(game("d", "Dora", 7), game("a", "Beto", 1), here, game("b", "Carla", 3), game("e", "Eva", 9)), ["b", "d"]);
assert.deepEqual(around(game("a", "Beto", 1), game("b", "Carla", 3), here), ["b", "a"]);
const twins = { adjourned: [game("first", "Ana", 1), game("second", "Ana", 2), game("third", "Beto", 3)] };
const from = (id) => neighbours(twins, { rival: "Ana", mine: 0, theirs: 0, myTurn: true, id }).next.id;
assert.deepEqual([from("first"), from("second"), from(null)], ["second", "third", "third"]);
twins.adjourned.pop();
assert.equal(from(null), "second");
assert.equal(around(here, game("a", "Beto", 1, { myTurn: false })), null);
console.log("siguiente partida: ok");
