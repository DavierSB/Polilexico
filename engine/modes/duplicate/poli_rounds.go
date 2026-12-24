package duplicate

import (
	"github.com/domino14/macondo/move"

	"lexico/engine/internal/core"
)

const poliTopPlays = 10

type poliRound struct {
	board string
	top   []*move.Move
}

func (d *Game) RoundBoard(i int) string {
	d.mu.Lock()
	defer d.mu.Unlock()
	if r := d.roundAt(i); r != nil {
		return r.board
	}
	return ""
}

func (d *Game) RoundTopCount(i int) int {
	d.mu.Lock()
	defer d.mu.Unlock()
	if r := d.roundAt(i); r != nil {
		return len(r.top)
	}
	return 0
}

func (d *Game) RoundTopAt(i, j int) *Attempt {
	d.mu.Lock()
	defer d.mu.Unlock()
	r := d.roundAt(i)
	if r == nil || j < 0 || j >= len(r.top) {
		return nil
	}
	p := core.PlayOf(r.top[j])
	return attemptOf(p, p.Score)
}

func (d *Game) keepRound() {
	if d.poli() {
		d.rounds = append(d.rounds, poliRound{board: core.BoardText(d.g), top: placements(d.plays)})
	}
}

func placements(plays []*move.Move) []*move.Move {
	var out []*move.Move
	for _, m := range plays {
		if len(out) == poliTopPlays {
			break
		}
		if m.Action() == move.MoveTypePlay {
			out = append(out, m)
		}
	}
	return out
}

func (d *Game) roundAt(i int) *poliRound {
	if i < 0 || i >= len(d.rounds) {
		return nil
	}
	return &d.rounds[i]
}
