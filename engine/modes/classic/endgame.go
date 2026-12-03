package classic

import (
	"errors"
	"sync/atomic"

	"lexico/engine/events"
	"lexico/engine/internal/core"
)

const ModeEndgame = "endgame"

const (
	EndgameMinBag  = 2
	EndgameMaxBag  = 8
	EndgameMinLead = -40
	EndgameMaxLead = 0
	LeadLimit      = 200
)

var (
	errSearchStopped = errors.New("búsqueda detenida")
	errLeadRange     = errors.New("la ventaja mínima no puede superar a la máxima")
	errBagRange      = errors.New("las fichas en la bolsa deben ir de un mínimo a un máximo, sin negativos")
)

type EndgameSearch struct {
	minBag, maxBag, minLead, maxLead int
	q                                string
	stopped                          atomic.Bool
}

func NewEndgameSearch(minBag, maxBag, minLead, maxLead int, q string) *EndgameSearch {
	return &EndgameSearch{minBag: minBag, maxBag: maxBag, minLead: minLead, maxLead: maxLead, q: q}
}

func (s *EndgameSearch) Stop() {
	s.stopped.Store(true)
}

func (s *EndgameSearch) Match(timeMs, overtimeMs int64, invalidLosesTurn bool, l events.Listener) (*Match, error) {
	g, err := s.Find()
	if err != nil {
		return nil, err
	}
	return rememberStart(newMatch(g, timeMs, overtimeMs, invalidLosesTurn, l))
}

func (s *EndgameSearch) LocalMatch(first, second string, starter int, timeMs, overtimeMs int64, invalidLosesTurn bool, l events.Listener) (*Match, error) {
	g, err := s.FindLocal(first, second, starter)
	if err != nil {
		return nil, err
	}
	return rememberStart(newMatch(g, timeMs, overtimeMs, invalidLosesTurn, l))
}

func (s *EndgameSearch) Find() (*Game, error) {
	sim, err := s.found()
	if err != nil {
		return nil, err
	}
	return sim.game()
}

func (s *EndgameSearch) FindLocal(first, second string, starter int) (*Game, error) {
	sim, err := s.found()
	if err != nil {
		return nil, err
	}
	return sim.localGame(first, second, starter)
}

func (s *EndgameSearch) found() (*simulation, error) {
	if err := s.check(); err != nil {
		return nil, err
	}
	for !s.stopped.Load() {
		sim, err := s.simulate()
		if err != nil {
			return nil, err
		}
		if sim != nil {
			return sim, nil
		}
	}
	return nil, errSearchStopped
}

func (s *EndgameSearch) check() error {
	switch {
	case s.minLead > s.maxLead:
		return errLeadRange
	case s.minBag < 0 || s.minBag > s.maxBag:
		return errBagRange
	case !validQ(s.q):
		return errQPlace
	}
	return core.Ready()
}

func (s *EndgameSearch) simulate() (*simulation, error) {
	sim, err := newSimulation()
	if err != nil {
		return nil, err
	}
	for !sim.reached(s.maxBag) {
		if sim.over() || s.stopped.Load() {
			return nil, nil
		}
		if err := sim.step(); err != nil {
			return nil, err
		}
	}
	return s.accept(sim), nil
}

func (s *EndgameSearch) accept(sim *simulation) *simulation {
	lead := sim.lead()
	if sim.over() || sim.bag() < s.minBag || lead < s.minLead || lead > s.maxLead || !sim.qMatches(s.q) {
		return nil
	}
	return sim
}
