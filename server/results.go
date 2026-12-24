package main

import (
	"context"
	"log"
	"strings"
	"sync"
	"time"

	"lexico/engine/modes/classic"
)

const bingoTiles = 7

var recording sync.WaitGroup

type bests struct {
	bingo     int
	bingoWord string
	play      int
	plain     int
	plainWord string
}

func record(st store, r result) {
	recording.Add(1)
	go func() {
		defer recording.Done()
		ctx, cancel := context.WithTimeout(context.Background(), 30*time.Second)
		defer cancel()
		id, err := st.Record(ctx, r)
		if err != nil {
			log.Printf("no se guardó la partida: %v", err)
			return
		}
		keepReplay(st, id, r.Replay)
	}()
}

func classicResult(r *classicRoom) result {
	g := r.match.Game()
	res := g.Result()
	best := classicBests(g)
	first := placing{UserID: r.seats[0].player.ID, Name: r.seats[0].name, Score: res.HumanScore,
		Result: outcomeResult(res.Outcome)}
	second := placing{UserID: r.seats[1].player.ID, Name: r.seats[1].name, Score: res.BotScore,
		Result: reversed(first.Result)}
	first, second = withBests(first, best[0]), withBests(second, best[1])
	first.Place, second.Place = placeOf(first.Result), placeOf(second.Result)
	return result{Mode: modeClassic, StartedAt: r.started, Players: []placing{first, second}, Replay: replayOf(g),
		Settings: map[string]any{"timeMs": r.timeMs, "overtimeMs": r.overtimeMs}}
}

func classicBests(g *classic.Game) [2]bests {
	var out [2]bests
	for i := range g.MoveCount() {
		m := g.MoveAt(i)
		side := 1
		if m.ByHuman {
			side = 0
		}
		if m.Kind == "play" {
			out[side] = better(out[side], m.Score, m.TileCount, mainWord(m.Words))
		}
	}
	return out
}

func better(b bests, score, tiles int, word string) bests {
	b.play = max(b.play, score)
	if tiles == bingoTiles && score > b.bingo {
		b.bingo, b.bingoWord = score, word
	}
	if tiles != bingoTiles && score > b.plain {
		b.plain, b.plainWord = score, word
	}
	return b
}

func withBests(p placing, b bests) placing {
	p.BestBingo, p.BestBingoWord, p.BestPlay = b.bingo, b.bingoWord, b.play
	p.BestPlain, p.BestPlainWord = b.plain, b.plainWord
	return p
}

func mainWord(words string) string {
	first, _, _ := strings.Cut(words, " ")
	return first
}

func reversed(outcome string) string {
	switch outcome {
	case "win":
		return "loss"
	case "loss":
		return "win"
	}
	return outcome
}

func placeOf(outcome string) int {
	if outcome == "loss" {
		return 2
	}
	return 1
}
