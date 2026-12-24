package main

import (
	"net/http"

	"lexico/engine/modes/classic"
)

const errTourGameMissing = userError("Esa partida ya no se puede ver.")

type tourGameSnapshot struct {
	Save      string   `json:"save"`
	Names     []string `json:"names"`
	Countries []string `json:"countries"`
}

func showTourGame(h *hub) playerHandler {
	return func(w http.ResponseWriter, r *http.Request, _ player) {
		q := r.URL.Query()
		reply(w)(h.tourGameSnapshot(q.Get("tour"), q.Get("id")))
	}
}

func (h *hub) tourGameSnapshot(tourID, gameID string) (tourGameSnapshot, error) {
	names, countries, ok := h.tourGameSeats(tourID, gameID)
	if !ok {
		return tourGameSnapshot{}, errTourGameMissing
	}
	save, err := h.blindViewOf(gameID)
	if err != nil {
		return tourGameSnapshot{}, errTourGameMissing
	}
	return tourGameSnapshot{Save: save, Names: names, Countries: countries}, nil
}

func (h *hub) tourGameSeats(tourID, gameID string) ([]string, []string, bool) {
	tb := h.tours
	tb.mu.Lock()
	defer tb.mu.Unlock()
	t := tb.find(tourID)
	if t == nil {
		return nil, nil, false
	}
	for _, g := range t.Games {
		if g.ID == gameID {
			return seatsOf(t.entrant(g.A), t.entrant(g.B))
		}
	}
	return nil, nil, false
}

func seatsOf(a, b *entrant) ([]string, []string, bool) {
	if a == nil || b == nil {
		return nil, nil, false
	}
	return []string{a.Name, b.Name}, []string{a.Country, b.Country}, true
}

func (h *hub) blindViewOf(id string) (string, error) {
	if r := h.corrRoomOf(id); r != nil {
		if save, ok := r.blindView(); ok {
			return save, nil
		}
	}
	h.mu.Lock()
	a, ok := h.adjourned[id]
	h.mu.Unlock()
	if !ok {
		return "", errTourGameMissing
	}
	m, err := classic.LoadMatch(a.Save, listener(func() {}))
	if err != nil {
		return "", err
	}
	defer m.Close()
	return m.BlindView()
}

func (r *classicRoom) blindView() (string, bool) {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.match == nil {
		return "", false
	}
	save, err := r.match.BlindView()
	return save, err == nil
}
