import assert from "node:assert/strict";
import { nextGame } from "../site/js/online/nextGame.js";

const current = { rival: "Ana", mine: 20, theirs: 0, myTurn: false };
const game = (id, opponent, start, more = {}) => ({ id, opponent, untimed: true, myTurn: true, deadlineMs: 100, dueAt: start + (more.deadlineMs ?? 100), ...more });
const next = (...adjourned) => nextGame({ adjourned }, current)?.id ?? null;

assert.equal(next(game("new", "Beto", 50, { deadlineMs: 10 }), game("old", "Carla", 5, { deadlineMs: 900 })), "old");
assert.equal(next(game("a", "Beto", 1, { myTurn: false }), game("b", "Beto", 1, { untimed: false }), game("c", "Beto", 1, { result: "win" }), game("d", "Beto", 1, { duplicate: true })), null);
assert.equal(next(game("here", "Ana", 1)), null);
assert.equal(next(game("here", "Ana", 9, { myScore: 20, myTurn: undefined }), game("back", "Ana", 3)), "back");
console.log("siguiente partida: ok");
