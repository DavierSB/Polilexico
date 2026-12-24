package duplicate

import (
	"lexico/engine/events"
	"lexico/engine/internal/timing"
)

func NewPoliMatch(turnMs int64, invalidLosesTurn, revealAtEnd bool, rounds int, l events.Listener) (*Match, error) {
	g, err := startPoli(rounds)
	if err != nil {
		return nil, err
	}
	g.SetInvalidPlayLosesTurn(invalidLosesTurn)
	g.SetRevealAtEnd(revealAtEnd)
	return startMatch(g, turnDuration(turnMs), timing.Real(), l, false), nil
}

func startPoli(rounds int) (*Game, error) {
	d, err := Start()
	if err != nil {
		return nil, err
	}
	d.noRecord = true
	d.maxRounds = max(rounds, 1)
	d.feed = startFeed()
	return d, nil
}

func (d *Game) poli() bool {
	return d.feed != nil
}

func (d *Game) drawPosition() (*Draw, error) {
	s, err := d.feed.next()
	if err != nil {
		d.turn--
		return nil, err
	}
	d.adopt(s)
	return &Draw{Rack: d.rack}, nil
}

func (d *Game) adopt(s *Game) {
	d.g, d.master, d.plays = s.g, s.master, s.plays
	d.rack, d.boardBefore = s.rack, s.boardBefore
}

func (d *Game) stopFeed() {
	if d.poli() {
		d.feed.stop()
	}
}
