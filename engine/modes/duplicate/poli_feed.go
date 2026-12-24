package duplicate

import (
	"errors"
	"math/rand/v2"
	"sync"
)

const (
	minPositionRound = 3
	maxPositionRound = 20
	fullRack         = 7
	feedAhead        = 2
	maxSimulations   = 50
)

var (
	errFeedStopped = errors.New("búsqueda de posiciones detenida")
	errNoPosition  = errors.New("no se encontró ninguna posición")
)

type feed struct {
	ready    chan simulated
	done     chan struct{}
	stopOnce sync.Once
}

type simulated struct {
	game *Game
	err  error
}

func startFeed() *feed {
	f := &feed{ready: make(chan simulated, feedAhead), done: make(chan struct{})}
	go f.run()
	return f
}

func (f *feed) stop() {
	f.stopOnce.Do(func() { close(f.done) })
}

func (f *feed) next() (*Game, error) {
	select {
	case s := <-f.ready:
		return s.game, s.err
	case <-f.done:
		return nil, errFeedStopped
	}
}

func (f *feed) run() {
	for {
		s, err := simulatePosition()
		select {
		case f.ready <- simulated{s, err}:
		case <-f.done:
			return
		}
		if err != nil {
			return
		}
	}
}

func simulatePosition() (*Game, error) {
	for range maxSimulations {
		s, err := simulateGame(minPositionRound + rand.IntN(maxPositionRound-minPositionRound+1))
		if s != nil || err != nil {
			return s, err
		}
	}
	return nil, errNoPosition
}

func simulateGame(round int) (*Game, error) {
	s, err := Start()
	if err != nil {
		return nil, err
	}
	s.noRecord = true
	if !s.playMasterRounds(round) || !s.drawFullRack() {
		return nil, nil
	}
	return s, nil
}

func (d *Game) playMasterRounds(rounds int) bool {
	for d.TurnCount() < rounds {
		draw, err := d.DrawRack()
		if err != nil || draw.GameOver {
			return false
		}
		if _, err := d.TimeOut(); err != nil {
			return false
		}
	}
	return true
}

func (d *Game) drawFullRack() bool {
	draw, err := d.DrawRack()
	return err == nil && !draw.GameOver && len(d.g.RackFor(masterIdx).TilesOn()) == fullRack
}
