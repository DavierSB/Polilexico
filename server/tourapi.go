package main

import (
	"crypto/subtle"
	"net/http"
	"os"
	"slices"
	"time"
)

type tourSummary struct {
	ID        string  `json:"id"`
	Name      string  `json:"name"`
	Test      bool    `json:"test,omitempty"`
	State     string  `json:"state"`
	Players   int     `json:"players"`
	Joined    bool    `json:"joined,omitempty"`
	Blocked   bool    `json:"blocked,omitempty"`
	Champion  string  `json:"champion,omitempty"`
	Leader    string  `json:"leader,omitempty"`
	MyPlace   int     `json:"myPlace,omitempty"`
	MyPoints  float64 `json:"myPoints,omitempty"`
	MyLeft    int     `json:"myLeft,omitempty"`
	StartedAt int64   `json:"startedAt,omitempty"`
	ClosesAt  int64   `json:"closesAt,omitempty"`
	EndsAt    int64   `json:"endsAt,omitempty"`
	EndedAt   int64   `json:"endedAt,omitempty"`
}

type tourView struct {
	tourSummary
	Players   []entrantView  `json:"entrants"`
	Standings []standing     `json:"standings"`
	Games     []tourGameView `json:"games"`
}

type entrantView struct {
	Name    string `json:"name"`
	Country string `json:"country"`
}

type tourGameView struct {
	ID      string `json:"id"`
	A       int    `json:"a"`
	B       int    `json:"b"`
	Leg     int    `json:"leg"`
	ScoreA  int    `json:"scoreA"`
	ScoreB  int    `json:"scoreB"`
	Result  string `json:"result,omitempty"`
	Reason  string `json:"reason,omitempty"`
	AToMove bool   `json:"aToMove,omitempty"`
	View    bool   `json:"view,omitempty"`
}

func tourRoutes(mux *http.ServeMux, h *hub, st store) {
	mux.HandleFunc("GET /tournaments", authed(st, listTours(h)))
	mux.HandleFunc("GET /tournament", authed(st, showTour(h)))
	mux.HandleFunc("GET /tournament/game", authed(st, showTourGame(h)))
	mux.HandleFunc("POST /tournament/join", authed(st, tourAction(h.joinTour)))
	mux.HandleFunc("POST /tournament/leave", authed(st, tourAction(h.leaveTour)))
	mux.HandleFunc("POST /tournament/test", testTour(h, st))
	mux.HandleFunc("POST /admin/tournament/remove", adminRemoveFromTour(h, st))
	mux.HandleFunc("POST /admin/tournament/reopen", adminReopenTourGame(h))
	mux.HandleFunc("GET /ranking", ranking(st))
}

func listTours(h *hub) playerHandler {
	return func(w http.ResponseWriter, r *http.Request, p player) {
		reply(w)(map[string]any{"tournaments": h.tourList(p.ID)}, nil)
	}
}

func showTour(h *hub) playerHandler {
	return func(w http.ResponseWriter, r *http.Request, p player) {
		reply(w)(h.tourDetail(r.URL.Query().Get("id"), p.ID))
	}
}

func tourAction(act func(string, player) error) playerHandler {
	return func(w http.ResponseWriter, r *http.Request, p player) {
		var body struct{ ID string }
		if decode(w, r, &body) {
			reply(w)(map[string]bool{"ok": true}, act(body.ID, p))
		}
	}
}

func ranking(st store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		rows, err := st.Ranking(r.Context(), r.URL.Query().Get("q"))
		reply(w)(map[string]any{"players": rows}, err)
	}
}

func (h *hub) tourList(playerID string) []tourSummary {
	tb := h.tours
	tb.mu.Lock()
	defer tb.mu.Unlock()
	out, blocked := []tourSummary{}, h.tooManyGames(playerID)
	for _, t := range tb.list {
		joined := t.entrant(playerID) != nil
		if t.Ended == 0 || joined {
			s := summaryOf(t, playerID)
			s.Blocked = blocked && s.State == "open" && !joined && !t.Test
			out = append(out, s)
		}
	}
	slices.SortStableFunc(out, func(x, y tourSummary) int { return tourRank(x) - tourRank(y) })
	return out
}

func tourRank(s tourSummary) int {
	switch {
	case s.Joined && s.State != "ended":
		return 0
	case s.State == "open" && !s.Test:
		return 1
	case s.State != "ended":
		return 2
	}
	return 3
}

func summaryOf(t *tournament, playerID string) tourSummary {
	s := tourSummary{ID: t.ID, Name: t.Name, Test: t.Test, State: stateOf(t), Players: len(t.Entrants), Joined: t.entrant(playerID) != nil, EndedAt: t.Ended}
	if t.Started != 0 {
		s.StartedAt, s.ClosesAt, s.EndsAt = t.Started, t.closesAt().UnixMilli(), t.endsAt().UnixMilli()
	}
	if c := t.entrant(t.Champion); c != nil {
		s.Champion = c.Name
	}
	for place, r := range t.standings() {
		if place == 0 && r.Played > 0 {
			s.Leader = r.Name
		}
		if r.ID == playerID {
			s.MyPlace, s.MyPoints, s.MyLeft = place+1, r.Points, r.Left
		}
	}
	return s
}

func stateOf(t *tournament) string {
	switch {
	case t.Ended != 0:
		return "ended"
	case t.registering():
		return "open"
	}
	return "playing"
}

func (h *hub) tourDetail(id, playerID string) (tourView, error) {
	tb := h.tours
	tb.mu.Lock()
	defer tb.mu.Unlock()
	t := tb.find(id)
	if t == nil || (t.Ended != 0 && t.entrant(playerID) == nil) {
		return tourView{}, errTourMissing
	}
	v := tourView{tourSummary: summaryOf(t, playerID), Standings: t.standings(), Games: []tourGameView{}, Players: []entrantView{}}
	for _, e := range t.Entrants {
		v.Players = append(v.Players, entrantView{e.Name, e.Country})
	}
	h.mu.Lock()
	defer h.mu.Unlock()
	for _, g := range t.Games {
		v.Games = append(v.Games, h.gameView(t, g))
	}
	return v, nil
}

func (h *hub) gameView(t *tournament, g tourGame) tourGameView {
	v := tourGameView{ID: g.ID, A: entrantIndex(t, g.A), B: entrantIndex(t, g.B), Leg: g.Leg, Result: g.Outcome, Reason: g.Reason}
	v.ScoreA, v.ScoreB = g.scores()
	a, kept := h.adjourned[g.ID]
	v.View = kept
	if kept && !g.done() {
		v.ScoreA, v.ScoreB, v.AToMove = a.ScoreA, a.ScoreB, a.AToMove
	}
	return v
}

func entrantIndex(t *tournament, id string) int {
	for i, e := range t.Entrants {
		if e.ID == id {
			return i
		}
	}
	return -1
}

func (h *hub) titlesOf(playerID string) []string {
	tb := h.tours
	tb.mu.Lock()
	defer tb.mu.Unlock()
	out := []string{}
	for _, t := range tb.list {
		if t.Ended != 0 && !t.Test && t.Champion == playerID {
			out = append(out, "Campeón · "+t.Name)
		}
	}
	return out
}

func testTour(h *hub, st store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		key := os.Getenv("LEXICO_ADMIN_KEY")
		if key == "" || subtle.ConstantTimeCompare([]byte(r.Header.Get("X-Admin-Key")), []byte(key)) != 1 {
			writeJSON(w, http.StatusForbidden, map[string]string{"error": "No autorizado."})
			return
		}
		var body struct {
			Players []struct {
				Name    string
				Country string
				Bot     bool
			}
		}
		if !decode(w, r, &body) {
			return
		}
		var list []entrant
		for _, p := range body.Players {
			found, err := st.Find(r.Context(), p.Name, p.Country)
			if err != nil {
				reply(w)(nil, err)
				return
			}
			list = append(list, entrant{ID: found.ID, Name: found.Name, Country: found.Country, Bot: p.Bot})
		}
		id, err := h.startTestTour(list, time.Now())
		reply(w)(map[string]string{"id": id}, err)
	}
}

func (h *hub) startTestTour(list []entrant, now time.Time) (string, error) {
	tb := h.tours
	tb.mu.Lock()
	defer tb.mu.Unlock()
	if !tb.ready {
		return "", errToursOff
	}
	t := &tournament{ID: tourID(now), Name: testTourName(tb.count(true)), Test: true, Created: now.UnixMilli(), Entrants: []entrant{}, Games: []tourGame{}}
	tb.list = append(tb.list, t)
	for _, e := range list {
		h.enter(t, e, now)
	}
	tb.save(t)
	return t.ID, nil
}
