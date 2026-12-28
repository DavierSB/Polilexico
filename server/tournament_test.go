package main

import (
	"context"
	"strconv"
	"testing"
	"time"
)

func fourPlayers() *tournament {
	t := &tournament{ID: "t1", Name: "Saetando", Started: 1, Closed: 2}
	for _, id := range []string{"a", "b", "c", "d"} {
		t.Entrants = append(t.Entrants, entrant{ID: id, Name: id})
	}
	return t
}

func played(sa, sb int, a, b string) tourGame {
	return tourGame{A: a, B: b, ScoreA: sa, ScoreB: sb, Outcome: aheadOutcome(sa, sb)}
}

func TestStandingsBreakTiesByDirectEncounter(t *testing.T) {
	tour := fourPlayers()
	tour.Games = []tourGame{
		played(400, 300, "a", "c"),
		played(310, 300, "b", "a"),
		played(500, 300, "a", "d"),
	}
	tour.Games = append(tour.Games, played(300, 400, "b", "c"), played(300, 400, "b", "d"))
	list := tour.standings()
	if list[0].ID != "a" || list[0].Points != 2 {
		t.Fatalf("%+v", list)
	}
}

func TestDirectEncounterBeatsSpread(t *testing.T) {
	tour := fourPlayers()
	tour.Games = []tourGame{
		played(301, 300, "a", "b"),
		played(600, 300, "b", "c"),
		played(300, 400, "a", "d"),
		played(300, 400, "b", "d"),
	}
	list := tour.standings()
	if list[1].ID != "a" || list[2].ID != "b" {
		t.Fatalf("%+v", list)
	}
}

func TestTimeoutLossDropsLoserBelowWinner(t *testing.T) {
	g := tourGame{A: "a", B: "b", ScoreA: 350, ScoreB: 200, Outcome: outcomeB, Reason: reasonTimeout}
	if a, b := g.scores(); a != 199 || b != 200 {
		t.Fatalf("%d %d", a, b)
	}
	g.Reason = reasonEnd
	if a, _ := g.scores(); a != 350 {
		t.Fatalf("%d", a)
	}
}

func TestMathChampionNeedsUnreachableLead(t *testing.T) {
	tour := fourPlayers()
	for _, rival := range []string{"b", "c", "d"} {
		tour.Games = append(tour.Games, played(400, 300, "a", rival), played(400, 300, "a", rival))
	}
	tour.Games = append(tour.Games, tourGame{A: "b", B: "c"})
	if tour.mathChampion() != "a" {
		t.Fatal("a ya es campeón")
	}
	tour.Closed = 0
	if tour.mathChampion() != "" {
		t.Fatal("con inscripciones abiertas no hay campeón")
	}
}

func TestJoiningCreatesGamesAndStartsAtFour(t *testing.T) {
	srv := newTestServer(t)
	srv.hub.loadTournaments(context.Background())
	id := srv.hub.tours.open().ID
	for i, name := range []string{"Ana", "Beto", "Caro", "Dani"} {
		p, _ := srv.store.Find(context.Background(), srv.signUp(t, name, "CU").Name, "CU")
		if err := srv.hub.joinTour(id, p); err != nil {
			t.Fatal(err)
		}
		if got := len(srv.hub.tours.find(id).Games); got != i*(i+1) {
			t.Fatalf("%d partidas con %d jugadores", got, i+1)
		}
	}
	tour := srv.hub.tours.find(id)
	if tour.Started == 0 || srv.hub.tours.open().ID != id {
		t.Fatalf("debe empezar y seguir abierto: %+v", tour.Started)
	}
	if err := srv.hub.leaveTour(id, player{ID: tour.Entrants[0].ID}); err != errTourStarted {
		t.Fatalf("%v", err)
	}
}

func TestEachPlayerStartsOneGameOfThePair(t *testing.T) {
	tour := fourPlayers()
	for range 10 {
		for _, pair := range [][2]int{{0, 1}, {1, 0}} {
			first, second := tour.Entrants[pair[0]], tour.Entrants[pair[1]]
			a, err := newTourGame(tour, first, second, legOut)
			if err != nil {
				t.Fatal(err)
			}
			if a.PlayerA != first.ID || !a.AToMove {
				t.Fatalf("debe salir %s: %+v", first.ID, a.AToMove)
			}
		}
	}
}

func TestTournamentEndsAdjudicatingByScore(t *testing.T) {
	srv := newTestServer(t)
	var list []entrant
	for _, name := range []string{"Ana", "Beto", "Caro", "Dani"} {
		p, _ := srv.store.Find(context.Background(), srv.signUp(t, name, "CU").Name, "CU")
		list = append(list, entrant{ID: p.ID, Name: p.Name, Country: p.Country})
	}
	srv.hub.loadTournaments(context.Background())
	id, err := srv.hub.startTestTour(list, time.Now())
	if err != nil {
		t.Fatal(err)
	}
	srv.hub.sweepTournaments(time.Now().Add(tourLength + time.Hour))
	tour := srv.hub.tours.find(id)
	if tour.Ended == 0 || tour.pending() != 0 || tour.Champion == "" {
		t.Fatalf("%+v", tour)
	}
	if srv.hub.joinTour(id, player{ID: "x"}) != errTesting {
		t.Fatal("las de prueba no admiten inscripciones")
	}
}

func (s *testServer) giveGames(playerID string, from, to int, outcome string) {
	for i := from; i < to; i++ {
		id := "g" + strconv.Itoa(i)
		s.hub.mu.Lock()
		s.hub.adjourned[id] = adjourned{ID: id, PlayerA: playerID, PlayerB: "x", Untimed: true, Outcome: outcome}
		s.hub.mu.Unlock()
	}
}

func (s *testServer) blockedFor(playerID string) bool {
	return s.hub.tourList(playerID)[0].Blocked
}

func TestJoiningNeedsAtMostTwentyOneUnfinishedGames(t *testing.T) {
	srv := newTestServer(t)
	srv.hub.loadTournaments(context.Background())
	p, _ := srv.store.Find(context.Background(), srv.signUp(t, "Ana", "CU").Name, "CU")
	id := srv.hub.tours.open().ID
	srv.giveGames(p.ID, 0, tourGamesLimit+1, "")
	srv.giveGames(p.ID, 100, 110, outcomeA)
	if err := srv.hub.joinTour(id, p); err != errTourLimit || !srv.blockedFor(p.ID) {
		t.Fatalf("entró con 22: %v", err)
	}
	srv.giveGames(p.ID, 0, 1, outcomeA)
	if srv.blockedFor(p.ID) {
		t.Fatal("con 21 no está bloqueado")
	}
	if err := srv.hub.joinTour(id, p); err != nil {
		t.Fatalf("con 21: %v", err)
	}
	srv.giveGames(p.ID, 200, 210, "")
	if err := srv.hub.joinTour(id, p); err != nil || srv.blockedFor(p.ID) {
		t.Fatalf("ya inscrita: %v", err)
	}
}
