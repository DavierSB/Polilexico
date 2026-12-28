package main

import (
	"log"
	"time"

	"lexico/engine/modes/classic"
)

func (h *hub) joinTour(id string, p player) error {
	tb := h.tours
	tb.mu.Lock()
	defer tb.mu.Unlock()
	t := tb.find(id)
	switch {
	case t == nil:
		return errTourMissing
	case t.Test:
		return errTesting
	case !t.registering():
		return errTourClosed
	case t.entrant(p.ID) != nil:
		return nil
	case h.tooManyGames(p.ID):
		return errTourLimit
	}
	h.enter(t, entrant{ID: p.ID, Name: p.Name, Country: p.Country}, time.Now())
	tb.save(t)
	return nil
}

func (h *hub) tooManyGames(playerID string) bool {
	return h.unfinishedGames(playerID) > tourGamesLimit
}

func (h *hub) unfinishedGames(playerID string) int {
	h.mu.Lock()
	defer h.mu.Unlock()
	n := 0
	for _, a := range h.adjourned {
		if a.has(playerID) && a.pending() {
			n++
		}
	}
	return n
}

func (h *hub) enter(t *tournament, e entrant, now time.Time) {
	for _, rival := range t.Entrants {
		h.pairUp(t, rival, e, legOut)
		h.pairUp(t, e, rival, legBack)
	}
	t.Entrants = append(t.Entrants, e)
	h.tellTour(t, e.ID, "joined", e.Name+" entró en "+t.Name+".")
	if len(t.Entrants) == tourMin && t.Started == 0 {
		t.Started = now.UnixMilli()
		h.tellTour(t, "", "started", "Empezó el torneo "+t.Name+".")
	}
	h.closeIfDue(t, now)
	h.refreshTour(t)
}

func (h *hub) pairUp(t *tournament, first, second entrant, leg int) {
	a, err := newTourGame(t, first, second, leg)
	if err != nil {
		log.Printf("partida de torneo %s: %v", t.ID, err)
		return
	}
	t.Games = append(t.Games, tourGame{ID: a.ID, A: a.PlayerA, B: a.PlayerB, Leg: leg})
	h.keepAdjourned(a)
}

func newTourGame(t *tournament, first, second entrant, leg int) (adjourned, error) {
	m, err := classic.NewLocalMatch(first.Name, second.Name, classic.StarterHuman, 0, 0, true, listener(func() {}))
	if err != nil {
		return adjourned{}, err
	}
	defer m.Close()
	m.SetIdentity(true, first.Country, first.ID)
	m.SetIdentity(false, second.Country, second.ID)
	save, err := m.Save()
	if err != nil {
		return adjourned{}, err
	}
	a := adjourned{ID: t.nextGameID(), Mode: modeClassic, PlayerA: first.ID, PlayerB: second.ID,
		NameA: first.Name, NameB: second.Name, CountryA: first.Country, CountryB: second.Country, Untimed: true,
		DeadlineMs: defaultDeadline.Milliseconds(), TurnAt: nowText(), CreatedAt: nowText(), Tournament: t.ID, TourName: t.Name, Leg: leg}
	a.refresh(m, save)
	return a, nil
}

func (h *hub) leaveTour(id string, p player) error {
	dropped, err := h.quitTour(id, p)
	h.dropTourGames(dropped)
	return err
}

func (h *hub) quitTour(id string, p player) ([]string, error) {
	tb := h.tours
	tb.mu.Lock()
	defer tb.mu.Unlock()
	t := tb.find(id)
	switch {
	case t == nil:
		return nil, errTourMissing
	case t.entrant(p.ID) == nil:
		return nil, nil
	case t.Started != 0:
		return nil, errTourStarted
	}
	dropped := h.withdraw(t, p.ID)
	tb.save(t)
	return dropped, nil
}

func (h *hub) withdraw(t *tournament, playerID string) []string {
	var dropped []string
	kept := t.Games[:0]
	for _, g := range t.Games {
		t.LastGame = max(t.LastGame, gameNumber(g.ID))
		if g.has(playerID) {
			dropped = append(dropped, g.ID)
			continue
		}
		kept = append(kept, g)
	}
	t.Games = kept
	entrants := t.Entrants[:0]
	for _, e := range t.Entrants {
		if e.ID != playerID {
			entrants = append(entrants, e)
		}
	}
	t.Entrants = entrants
	return dropped
}

func (h *hub) dropTourGames(ids []string) {
	for _, id := range ids {
		h.dropTourGame(id)
	}
	if len(ids) > 0 {
		h.changed()
	}
}

func (h *hub) dropTourGame(id string) {
	h.closeTourRoom(id, "Tu rival salió del torneo.")
	h.forgetAdjourned(id)
}

func (h *hub) closeTourRoom(id, reason string) {
	h.corrMu.Lock()
	defer h.corrMu.Unlock()
	if r := h.corrRoomOf(id); r != nil {
		r.mu.Lock()
		r.corr = nil
		r.closeAll(reason)
		r.mu.Unlock()
	}
}

func (h *hub) refreshTour(t *tournament) {
	for _, e := range t.Entrants {
		if c := h.clientOf(e.ID); c != nil {
			go c.send(h.lobbyFor(c.player))
		}
	}
}

func (h *hub) tellTour(t *tournament, except, kind, text string) {
	for _, e := range t.Entrants {
		if e.ID != except {
			h.notify(e.ID, message{T: "tourNotice", Kind: kind, Code: t.ID, Name: t.Name, Text: text})
		}
	}
}
