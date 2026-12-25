package main

import (
	"net/http"
	"slices"
	"strconv"
	"strings"
)

const errNotEntrant = userError("Ese jugador no está en ese torneo.")

func (h *hub) removeFromTour(name string, p player) error {
	dropped, err := h.expel(name, p.ID)
	if err != nil {
		return err
	}
	h.dropTourGames(dropped)
	h.tellRemovals(p.ID)
	return nil
}

func (h *hub) expel(name, playerID string) ([]string, error) {
	tb := h.tours
	tb.mu.Lock()
	defer tb.mu.Unlock()
	t := tb.named(name)
	switch {
	case t == nil:
		return nil, errTourMissing
	case t.entrant(playerID) == nil:
		return nil, errNotEntrant
	}
	dropped := h.withdraw(t, playerID)
	if t.Champion == playerID {
		t.Champion = ""
	}
	t.Removed = append(t.Removed, playerID)
	tb.save(t)
	return dropped, nil
}

func (tb *tourBook) named(name string) *tournament {
	for _, t := range tb.list {
		if t.Ended == 0 && !t.Test && strings.EqualFold(t.Name, strings.TrimSpace(name)) {
			return t
		}
	}
	return nil
}

func (h *hub) tellRemovals(playerID string) {
	c := h.clientOf(playerID)
	if c == nil {
		return
	}
	tb := h.tours
	tb.mu.Lock()
	defer tb.mu.Unlock()
	for _, t := range tb.list {
		if i := slices.Index(t.Removed, playerID); i >= 0 {
			c.send(removalNotice(t))
			t.Removed = slices.Delete(slices.Clone(t.Removed), i, i+1)
			tb.save(t)
		}
	}
}

func removalNotice(t *tournament) message {
	return message{T: "tourNotice", Kind: "removed", Code: t.ID, Name: t.Name,
		Text: "Te retiramos de " + t.Name + " porque estabas en demasiados torneos a la vez."}
}

func (t *tournament) nextGameID() string {
	for _, g := range t.Games {
		t.LastGame = max(t.LastGame, gameNumber(g.ID))
	}
	t.LastGame++
	return t.ID + "-" + strconv.Itoa(t.LastGame)
}

func gameNumber(id string) int {
	n, _ := strconv.Atoi(id[strings.LastIndex(id, "-")+1:])
	return n
}

func adminRemoveFromTour(h *hub, st store) http.HandlerFunc {
	return adminOnly(func(w http.ResponseWriter, r *http.Request) {
		var body struct{ Tournament, Name, Country string }
		if !decode(w, r, &body) {
			return
		}
		p, err := st.Find(r.Context(), body.Name, body.Country)
		if err == nil {
			err = h.removeFromTour(body.Tournament, p)
		}
		reply(w)(map[string]bool{"ok": true}, err)
	})
}
