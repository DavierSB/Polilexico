package main

import (
	"encoding/json"
	"strings"

	"lexico/engine"
	"lexico/engine/modes/classic"
)

func bestInput(g *classic.Game, first bool) string {
	rack := g.Rack()
	if !first {
		rack = g.OpponentRack()
	}
	text, err := engine.BestMoves(g.Board(), engineRack(rack), 1)
	if err != nil {
		return "pasar"
	}
	var cs []struct {
		Description string `json:"description"`
	}
	json.Unmarshal([]byte(text), &cs)
	if len(cs) == 0 {
		return "pasar"
	}
	return inputOf(cs[0].Description)
}

func engineRack(spaced string) string {
	var b strings.Builder
	for _, t := range strings.Fields(spaced) {
		if len([]rune(t)) > 1 {
			b.WriteString("[" + t + "]")
		} else {
			b.WriteString(t)
		}
	}
	return b.String()
}

func inputOf(d string) string {
	if tiles, ok := strings.CutPrefix(d, "(Cambiar "); ok {
		return "cambiar " + strings.TrimSuffix(tiles, ")")
	}
	if i := strings.Index(d, " ("); i > 0 {
		return d[:i]
	}
	return "pasar"
}
