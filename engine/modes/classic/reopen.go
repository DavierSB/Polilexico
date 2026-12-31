package classic

import (
	"encoding/json"
	"errors"

	"lexico/engine/internal/core"
)

var errNotResigned = errors.New("the game was not resigned")

func Reopen(text string) (string, error) {
	var m savedMatch
	if err := json.Unmarshal([]byte(text), &m); err != nil {
		return "", err
	}
	game, err := withoutResignation(m.Game)
	if err != nil {
		return "", err
	}
	m.Game = game
	return core.JSON(m)
}

func withoutResignation(text string) (string, error) {
	var g savedGame
	if err := json.Unmarshal([]byte(text), &g); err != nil {
		return "", err
	}
	if !g.Resigned || g.Log == nil {
		return "", errNotResigned
	}
	g.Resigned, g.LostOnTime, g.RivalLostOnTime = false, false, false
	g.Log.FinalScores, g.Log.Winner, g.RecordPath = [2]int{}, "", ""
	return core.JSON(g)
}
