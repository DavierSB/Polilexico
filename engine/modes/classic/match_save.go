package classic

import (
	"encoding/json"

	"lexico/engine/events"
	"lexico/engine/internal/core"
	"lexico/engine/internal/timing"
)

type savedMatch struct {
	Game         string
	TimeMs       int64
	OvertimeMs   int64
	HumanSpentMs int64
	BotSpentMs   int64
	Start        string `json:",omitempty"`
}

func (m *Match) Save() (string, error) {
	m.mu.Lock()
	defer m.mu.Unlock()
	game, err := m.game.Save()
	if err != nil {
		return "", err
	}
	return core.JSON(m.saved(game))
}

func LoadMatch(text string, l events.Listener) (*Match, error) {
	var s savedMatch
	if err := json.Unmarshal([]byte(text), &s); err != nil {
		return nil, err
	}
	g, err := Load(s.Game)
	if err != nil {
		return nil, err
	}
	clock := timing.Real()
	m := startMatch(g, s.clockPair(clock), clock, l, true)
	m.start = s.Start
	return m, nil
}

type Progress struct {
	BotName     string
	HumanName   string
	Local       bool
	HumanTotal  int
	BotTotal    int
	HumanStarts bool
}

func ReadProgress(text string) (*Progress, error) {
	var m savedMatch
	if err := json.Unmarshal([]byte(text), &m); err != nil {
		return nil, err
	}
	var g savedGame
	if err := json.Unmarshal([]byte(m.Game), &g); err != nil {
		return nil, err
	}
	return g.progress(), nil
}

func (s savedGame) progress() *Progress {
	p := &Progress{BotName: s.BotName, HumanStarts: s.HumanIdx == 0}
	if s.Log != nil {
		p.HumanName, p.Local = s.Log.HumanName, s.Log.isLocal()
	}
	if n := len(s.Moves); n > 0 {
		p.HumanTotal, p.BotTotal = s.Moves[n-1].HumanTotal, s.Moves[n-1].BotTotal
	}
	return p
}

func (m *Match) saved(game string) savedMatch {
	s := savedMatch{Game: game, Start: m.start}
	if p := m.clocks; p != nil {
		s.TimeMs, s.OvertimeMs = p.time.Milliseconds(), p.overtime.Milliseconds()
		s.HumanSpentMs, s.BotSpentMs = p.human.Spent().Milliseconds(), p.bot.Spent().Milliseconds()
	}
	return s
}

func (s savedMatch) clockPair(clock timing.Clock) *clockPair {
	return newClockPair(clock, s.TimeMs, s.OvertimeMs, s.HumanSpentMs, s.BotSpentMs)
}
