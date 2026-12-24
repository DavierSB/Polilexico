package classic

import (
	"lexico/engine/internal/core"
)

const noViewer = -1

func (m *Match) ViewFor(first bool) (string, error) {
	m.mu.Lock()
	defer m.mu.Unlock()
	game, err := m.game.viewFor(first)
	if err != nil {
		return "", err
	}
	return core.JSON(m.saved(game))
}

func (m *Match) SpectatorView() (string, error) {
	m.mu.Lock()
	defer m.mu.Unlock()
	game, err := m.game.openView()
	if err != nil {
		return "", err
	}
	return core.JSON(m.saved(game))
}

func (m *Match) BlindView() (string, error) {
	m.mu.Lock()
	defer m.mu.Unlock()
	game, err := m.game.blindView()
	if err != nil {
		return "", err
	}
	return core.JSON(m.saved(game))
}

func (m *Match) Forfeit(first bool) {
	m.concede(first, false)
}

func (m *Match) Resign(first bool) {
	m.concede(first, true)
}

func (m *Match) concede(first, resigned bool) {
	m.mu.Lock()
	defer m.mu.Unlock()
	if m.closed || m.game.Status().Over {
		return
	}
	m.chargeTime()
	m.game.forfeit(first, resigned)
	m.afterChange()
}

func (c *Game) blindView() (string, error) {
	c.mu.Lock()
	defer c.mu.Unlock()
	if c.over() {
		return c.fullSave()
	}
	history, err := core.RedactedHistoryJSON(c.g, noViewer)
	if err != nil {
		return "", err
	}
	s := c.withoutRecord(c.saved(history))
	s.Moves = withoutExchanged(s.Moves)
	return core.JSON(s)
}

func withoutExchanged(moves []*Move) []*Move {
	out := make([]*Move, len(moves))
	for i, m := range moves {
		out[i] = m
		if m.Kind == core.KindExchange {
			hidden := *m
			hidden.Tiles = ""
			out[i] = &hidden
		}
	}
	return out
}

func (c *Game) viewFor(first bool) (string, error) {
	c.mu.Lock()
	defer c.mu.Unlock()
	if c.over() {
		return c.fullSave()
	}
	viewer := c.humanIdx
	if !first {
		viewer = 1 - c.humanIdx
	}
	history, err := core.RedactedHistoryJSON(c.g, viewer)
	if err != nil {
		return "", err
	}
	return core.JSON(c.withoutRecord(c.saved(history)))
}

func (c *Game) openView() (string, error) {
	c.mu.Lock()
	defer c.mu.Unlock()
	if c.over() {
		return c.fullSave()
	}
	history, err := core.HistoryJSON(c.g)
	if err != nil {
		return "", err
	}
	return core.JSON(c.withoutRecord(c.saved(history)))
}

func (c *Game) fullSave() (string, error) {
	history, err := core.HistoryJSON(c.g)
	if err != nil {
		return "", err
	}
	return core.JSON(c.saved(history))
}

func (c *Game) withoutRecord(s savedGame) savedGame {
	log := *c.log
	log.Turns = nil
	s.Log, s.RecordPath = &log, ""
	return s
}

func (c *Game) forfeit(first, resigned bool) {
	c.mu.Lock()
	defer c.mu.Unlock()
	if c.over() {
		return
	}
	c.lostOnTime, c.rivalLostOnTime = first, !first
	c.resigned = resigned
	c.finish()
}
