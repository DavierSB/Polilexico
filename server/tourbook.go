package main

import (
	"context"
	"log"
	"slices"
	"strconv"
	"sync"
	"time"
)

type tourBook struct {
	mu    sync.Mutex
	list  []*tournament
	saves chan tournament
	ready bool
}

func newTourBook(st store) *tourBook {
	tb := &tourBook{saves: make(chan tournament, 256)}
	go tb.saveLoop(st)
	return tb
}

func (tb *tourBook) saveLoop(st store) {
	for t := range tb.saves {
		ctx, cancel := context.WithTimeout(context.Background(), 30*time.Second)
		if err := st.SaveTournament(ctx, t); err != nil {
			log.Printf("guardar torneo %s: %v", t.ID, err)
		}
		cancel()
	}
}

func (tb *tourBook) save(t *tournament) {
	copied := *t
	copied.Entrants = slices.Clone(t.Entrants)
	copied.Games = slices.Clone(t.Games)
	select {
	case tb.saves <- copied:
	default:
		log.Printf("cola de torneos llena: %s", t.ID)
	}
}

func (tb *tourBook) find(id string) *tournament {
	for _, t := range tb.list {
		if t.ID == id {
			return t
		}
	}
	return nil
}

func (tb *tourBook) open() *tournament {
	for _, t := range tb.list {
		if !t.Test && t.registering() {
			return t
		}
	}
	return nil
}

func (tb *tourBook) count(test bool) int {
	n := 0
	for _, t := range tb.list {
		if t.Test == test {
			n++
		}
	}
	return n
}

func (tb *tourBook) joinedBy(playerID string) int {
	n := 0
	for _, t := range tb.list {
		if !t.Test && t.Ended == 0 && t.entrant(playerID) != nil {
			n++
		}
	}
	return n
}

func (tb *tourBook) ensureOpen(now time.Time) {
	if tb.open() != nil {
		return
	}
	t := &tournament{ID: tourID(now), Name: tourName(tb.count(false)), Created: now.UnixMilli(), Entrants: []entrant{}, Games: []tourGame{}}
	tb.list = append(tb.list, t)
	tb.save(t)
}

func tourID(now time.Time) string {
	return "t" + strconv.FormatInt(now.UnixNano(), 36)
}

func (h *hub) loadTournaments(ctx context.Context) {
	list, err := h.store.Tournaments(ctx)
	if err != nil {
		log.Printf("torneos apagados: %v", err)
		return
	}
	h.tours.mu.Lock()
	h.tours.ready = true
	for i := range list {
		h.tours.list = append(h.tours.list, &list[i])
	}
	h.tours.ensureOpen(time.Now())
	ids := h.tours.livePlayers()
	h.tours.mu.Unlock()
	for _, id := range ids {
		h.loadAdjourned(id)
	}
}

func (tb *tourBook) livePlayers() []string {
	var ids []string
	for _, t := range tb.list {
		if t.Ended != 0 {
			continue
		}
		for _, e := range t.Entrants {
			if !slices.Contains(ids, e.ID) {
				ids = append(ids, e.ID)
			}
		}
	}
	return ids
}

func (h *hub) toursReady() bool {
	h.tours.mu.Lock()
	defer h.tours.mu.Unlock()
	return h.tours.ready
}
