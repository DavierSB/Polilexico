package classic

import (
	"encoding/json"

	"lexico/engine/internal/core"
)

type savedGame struct {
	HumanIdx         int
	BotName          string
	Log              *gameLog
	Moves            []*Move
	LostOnTime       bool
	RivalLostOnTime  bool `json:",omitempty"`
	Resigned         bool `json:",omitempty"`
	Ending           *Ending
	InvalidLosesTurn bool
	Claims           bool   `json:",omitempty"`
	ClaimedAt        int    `json:",omitempty"`
	FinalPass        bool   `json:",omitempty"`
	LastClaim        *Claim `json:",omitempty"`
	RecordPath       string
	History          json.RawMessage
}

func (c *Game) Save() (string, error) {
	c.mu.Lock()
	defer c.mu.Unlock()
	history, err := core.HistoryJSON(c.g)
	if err != nil {
		return "", err
	}
	return core.JSON(c.saved(history))
}

func Load(text string) (*Game, error) {
	var s savedGame
	if err := json.Unmarshal([]byte(text), &s); err != nil {
		return nil, err
	}
	return s.resume()
}

func (c *Game) saved(history json.RawMessage) savedGame {
	return savedGame{HumanIdx: c.humanIdx, BotName: c.botName, Log: c.log, Moves: c.moves,
		LostOnTime: c.lostOnTime, RivalLostOnTime: c.rivalLostOnTime, Resigned: c.resigned, Ending: c.ending, InvalidLosesTurn: c.invalidLosesTurn, RecordPath: c.recordPath,
		Claims: c.claims, ClaimedAt: c.claimedAt, FinalPass: c.finalPass, LastClaim: c.lastClaim, History: history}
}

func (s savedGame) resume() (*Game, error) {
	g, err := core.GameFromHistory(s.History, nil)
	if err != nil {
		return nil, err
	}
	c, err := newGame(g, s.BotName, s.HumanIdx, s.Log)
	if err != nil {
		return nil, err
	}
	c.restore(s)
	return c, nil
}

func (c *Game) restore(s savedGame) {
	c.moves = s.Moves
	c.lostOnTime = s.LostOnTime
	c.rivalLostOnTime = s.RivalLostOnTime
	c.resigned = s.Resigned
	c.ending = s.Ending
	c.invalidLosesTurn = s.InvalidLosesTurn
	c.recordPath = s.RecordPath
	c.claims, c.claimedAt, c.finalPass, c.lastClaim = s.Claims, s.ClaimedAt, s.FinalPass, s.LastClaim
	c.resumeClaims()
	c.applyEnding()
}
