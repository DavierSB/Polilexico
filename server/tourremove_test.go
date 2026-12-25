package main

import (
	"bytes"
	"context"
	"encoding/json"
	"net/http"
	"testing"
)

func (s *testServer) adminRemove(t *testing.T, key, tour, name string) int {
	t.Helper()
	data, _ := json.Marshal(map[string]string{"tournament": tour, "name": name, "country": "CU"})
	req, _ := http.NewRequest("POST", s.URL+"/admin/tournament/remove", bytes.NewReader(data))
	req.Header.Set("X-Admin-Key", key)
	resp, err := http.DefaultClient.Do(req)
	if err != nil {
		t.Fatal(err)
	}
	resp.Body.Close()
	return resp.StatusCode
}

func (s *testServer) fillTour(t *testing.T, names ...string) (*tournament, []session) {
	t.Helper()
	s.hub.loadTournaments(context.Background())
	tour := s.hub.tours.open()
	var sessions []session
	for _, name := range names {
		sess := s.signUp(t, name, "CU")
		p, _ := s.store.Find(context.Background(), sess.Name, "CU")
		if err := s.hub.joinTour(tour.ID, p); err != nil {
			t.Fatal(err)
		}
		sessions = append(sessions, sess)
	}
	return tour, sessions
}

func TestAdminRemovesFromAStartedTournamentAndTellsLater(t *testing.T) {
	t.Setenv("LEXICO_ADMIN_KEY", "clave")
	srv := newTestServer(t)
	tour, sessions := srv.fillTour(t, "Ana", "Beto", "Caro", "Dani", "Eva")
	if code := srv.adminRemove(t, "otra", tour.Name, "Ana"); code != 403 {
		t.Fatalf("sin clave: %d", code)
	}
	if code := srv.adminRemove(t, "clave", tour.Name, "Ana"); code != 200 {
		t.Fatalf("no se retiró: %d", code)
	}
	if len(tour.Entrants) != 4 || len(tour.Games) != 12 {
		t.Fatalf("%d jugadores y %d partidas", len(tour.Entrants), len(tour.Games))
	}
	m := srv.connect(t, sessions[0]).waitFor("tourNotice")
	if m.Kind != "removed" || m.Name != tour.Name || m.Text == "" {
		t.Fatalf("%+v", m)
	}
	if code := srv.adminRemove(t, "clave", tour.Name, "Ana"); code != 400 {
		t.Fatalf("retirada dos veces: %d", code)
	}
}

func TestJoiningAfterARemovalNeverReusesGames(t *testing.T) {
	srv := newTestServer(t)
	tour, _ := srv.fillTour(t, "Ana", "Beto", "Caro", "Dani")
	started := tour.Started
	if err := srv.hub.removeFromTour(tour.Name, player{ID: tour.Entrants[0].ID}); err != nil {
		t.Fatal(err)
	}
	srv.fillTour(t, "Eva")
	seen := map[string]bool{}
	for _, g := range tour.Games {
		if seen[g.ID] {
			t.Fatalf("partida repetida %s", g.ID)
		}
		seen[g.ID] = true
	}
	if len(seen) != 12 || tour.Started != started {
		t.Fatalf("%d partidas, empezó %d", len(seen), tour.Started)
	}
}
