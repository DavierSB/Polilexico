package main

import (
	"sort"
	"time"
)

const (
	tourMin           = 4
	tourMax           = 8
	tourGamesLimit    = 21
	tourLength        = 14 * 24 * time.Hour
	tourWarnBefore    = 24 * time.Hour
	legOut            = 1
	legBack           = 2
	reasonAdjudicated = "adjudicated"
	errTesting        = userError("Estamos haciendo pruebas.")
	errTourClosed     = userError("Las inscripciones de ese torneo están cerradas.")
	errTourLimit      = userError("Demasiadas partidas: para unirte a un torneo debes tener 21 o menos sin terminar.")
	errTourMissing    = userError("Ese torneo ya no existe.")
	errTourStarted    = userError("El torneo ya empezó: no puedes salir.")
	errToursOff       = userError("Los torneos aún no están disponibles.")
)

type tournament struct {
	ID       string     `json:"id"`
	Name     string     `json:"name"`
	Test     bool       `json:"test,omitempty"`
	Created  int64      `json:"created"`
	Started  int64      `json:"started,omitempty"`
	Closed   int64      `json:"closed,omitempty"`
	Ended    int64      `json:"ended,omitempty"`
	Warned   bool       `json:"warned,omitempty"`
	Champion string     `json:"champion,omitempty"`
	Entrants []entrant  `json:"entrants"`
	Games    []tourGame `json:"games"`
	LastGame int        `json:"lastGame,omitempty"`
	Removed  []string   `json:"removed,omitempty"`
}

type entrant struct {
	ID      string `json:"id"`
	Name    string `json:"name"`
	Country string `json:"country"`
	Bot     bool   `json:"bot,omitempty"`
}

type tourGame struct {
	ID      string `json:"id"`
	A       string `json:"a"`
	B       string `json:"b"`
	Leg     int    `json:"leg"`
	ScoreA  int    `json:"scoreA"`
	ScoreB  int    `json:"scoreB"`
	Outcome string `json:"outcome,omitempty"`
	Reason  string `json:"reason,omitempty"`
}

type standing struct {
	ID       string  `json:"-"`
	Name     string  `json:"name"`
	Country  string  `json:"country"`
	Points   float64 `json:"points"`
	Played   int     `json:"played"`
	Left     int     `json:"left"`
	Wins     int     `json:"wins"`
	Draws    int     `json:"draws"`
	Losses   int     `json:"losses"`
	Berger   float64 `json:"berger"`
	Spread   int     `json:"spread"`
	Champion bool    `json:"champion,omitempty"`
	direct   float64
}

func (t *tournament) registering() bool {
	return t.Closed == 0 && t.Ended == 0
}

func (t *tournament) active() bool {
	return t.Started != 0 && t.Ended == 0
}

func (t *tournament) endsAt() time.Time {
	return time.UnixMilli(t.Started).Add(tourLength)
}

func (t *tournament) closesAt() time.Time {
	return time.UnixMilli(t.Started).Add(tourLength / 4)
}

func (t *tournament) entrant(id string) *entrant {
	for i := range t.Entrants {
		if t.Entrants[i].ID == id {
			return &t.Entrants[i]
		}
	}
	return nil
}

func (t *tournament) game(id string) *tourGame {
	for i := range t.Games {
		if t.Games[i].ID == id {
			return &t.Games[i]
		}
	}
	return nil
}

func (g tourGame) done() bool {
	return g.Outcome != ""
}

func (g tourGame) has(id string) bool {
	return g.A == id || g.B == id
}

func (g tourGame) scores() (int, int) {
	a, b := g.ScoreA, g.ScoreB
	if g.Reason != reasonTimeout && g.Reason != reasonResign {
		return a, b
	}
	switch {
	case g.Outcome == outcomeA && b >= a:
		b = a - 1
	case g.Outcome == outcomeB && a >= b:
		a = b - 1
	}
	return a, b
}

func (g tourGame) pointsFor(id string) float64 {
	switch {
	case g.Outcome == outcomeNone:
		return 0.5
	case (g.Outcome == outcomeA) == (g.A == id):
		return 1
	}
	return 0
}

func (g tourGame) rivalOf(id string) string {
	if g.A == id {
		return g.B
	}
	return g.A
}

func (t *tournament) pending() int {
	n := 0
	for _, g := range t.Games {
		if !g.done() {
			n++
		}
	}
	return n
}

func (t *tournament) someoneFinished() bool {
	rows := t.tally()
	for _, e := range t.Entrants {
		if r := rows[e.ID]; r.Played > 0 && r.Left == 0 {
			return true
		}
	}
	return false
}

func (t *tournament) tally() map[string]*standing {
	rows := map[string]*standing{}
	for _, e := range t.Entrants {
		rows[e.ID] = &standing{ID: e.ID, Name: e.Name, Country: e.Country}
	}
	for _, g := range t.Games {
		t.count(rows, g)
	}
	return rows
}

func (t *tournament) count(rows map[string]*standing, g tourGame) {
	a, b := rows[g.A], rows[g.B]
	if a == nil || b == nil {
		return
	}
	if !g.done() {
		a.Left, b.Left = a.Left+1, b.Left+1
		return
	}
	sa, sb := g.scores()
	score(a, g.pointsFor(g.A), sa-sb)
	score(b, g.pointsFor(g.B), sb-sa)
}

func score(r *standing, points float64, spread int) {
	r.Played++
	r.Points += points
	r.Spread += spread
	switch points {
	case 1:
		r.Wins++
	case 0:
		r.Losses++
	default:
		r.Draws++
	}
}

func (t *tournament) standings() []standing {
	rows := t.tally()
	t.addBerger(rows)
	t.addDirect(rows)
	list := make([]standing, 0, len(rows))
	for _, e := range t.Entrants {
		r := *rows[e.ID]
		r.Champion = r.ID == t.Champion
		list = append(list, r)
	}
	sort.SliceStable(list, func(i, j int) bool { return ahead(list[i], list[j]) })
	return list
}

func ahead(x, y standing) bool {
	switch {
	case x.Points != y.Points:
		return x.Points > y.Points
	case x.direct != y.direct:
		return x.direct > y.direct
	case x.Berger != y.Berger:
		return x.Berger > y.Berger
	}
	return x.Spread > y.Spread
}

func (t *tournament) addBerger(rows map[string]*standing) {
	for _, g := range t.Games {
		if !g.done() || rows[g.A] == nil || rows[g.B] == nil {
			continue
		}
		rows[g.A].Berger += g.pointsFor(g.A) * rows[g.B].Points
		rows[g.B].Berger += g.pointsFor(g.B) * rows[g.A].Points
	}
}

func (t *tournament) addDirect(rows map[string]*standing) {
	for _, g := range t.Games {
		a, b := rows[g.A], rows[g.B]
		if !g.done() || a == nil || b == nil || a.Points != b.Points {
			continue
		}
		a.direct += g.pointsFor(g.A)
		b.direct += g.pointsFor(g.B)
	}
}

func (t *tournament) mathChampion() string {
	if t.registering() || len(t.Entrants) < tourMin {
		return ""
	}
	list := t.standings()
	for _, r := range list[1:] {
		if r.Points+float64(r.Left) >= list[0].Points {
			return ""
		}
	}
	return list[0].ID
}
