package main

import (
	"bytes"
	"context"
	"encoding/json"
	"net/http"
	"testing"
)

func (s *testServer) adminReopen(t *testing.T, key, game string) int {
	t.Helper()
	data, _ := json.Marshal(map[string]string{"game": game})
	req, _ := http.NewRequest("POST", s.URL+"/admin/tournament/reopen", bytes.NewReader(data))
	req.Header.Set("X-Admin-Key", key)
	resp, err := http.DefaultClient.Do(req)
	if err != nil {
		t.Fatal(err)
	}
	resp.Body.Close()
	return resp.StatusCode
}

func TestAdminReopensAResignedTournamentGame(t *testing.T) {
	t.Setenv("LEXICO_ADMIN_KEY", "clave")
	srv := newTestServer(t)
	tour, sessions := srv.fillTour(t, "Ana", "Beto", "Caro", "Dani")
	id := tour.Games[0].ID
	first, second := srv.connect(t, sessions[0]), srv.connect(t, sessions[1])
	if tour.Games[0].A != srv.hub.tours.find(tour.ID).Entrants[0].ID {
		first, second = second, first
	}
	first.send(message{T: "resume", Code: id})
	first.waitFor("state")
	first.send(message{T: "move", Input: "pasar"})
	first.waitUntil(func(m message) bool { return m.T == "state" && !turnIsFirst(t, m.Save) })
	if code := srv.adminReopen(t, "clave", id); code != 400 {
		t.Fatalf("reabrió una partida en juego: %d", code)
	}
	first.send(message{T: "leave"})
	second.waitUntil(func(m message) bool { return finishedIn(m, id) })
	waitStats(t, srv, "Ana", "CU", "loss")
	if code := srv.adminReopen(t, "otra", id); code != 403 {
		t.Fatalf("sin clave: %d", code)
	}
	if code := srv.adminReopen(t, "clave", id); code != 200 {
		t.Fatalf("no se reabrió: %d", code)
	}
	srv.checkReopened(t, tour, id)
	second.send(message{T: "resume", Code: id})
	second.waitFor("state")
	second.send(message{T: "move", Input: "pasar"})
	second.waitUntil(func(m message) bool { return m.T == "state" && turnIsFirst(t, m.Save) })
	first.send(message{T: "resume", Code: id})
	first.waitFor("state")
	if code := srv.adminReopen(t, "clave", id); code != 400 {
		t.Fatalf("reabierta dos veces: %d", code)
	}
}

func finishedIn(m message, id string) bool {
	for _, a := range m.Adjourned {
		if a.ID == id && a.Result != "" {
			return true
		}
	}
	return false
}

func (s *testServer) checkReopened(t *testing.T, tour *tournament, id string) {
	t.Helper()
	s.hub.tours.mu.Lock()
	g := *tour.game(id)
	s.hub.tours.mu.Unlock()
	if g.done() || g.Reason != "" {
		t.Fatalf("sigue terminada: %+v", g)
	}
	for _, p := range []string{g.A, g.B} {
		if rows, _ := s.store.Stats(context.Background(), player{ID: p}); len(rows) != 0 {
			t.Fatalf("el resultado sigue contando: %+v", rows)
		}
		list, _ := s.store.Adjourned(context.Background(), p)
		for _, a := range list {
			if a.ID == id && (!a.pending() || a.SeenA || a.SeenB || a.AToMove || a.Moves != 1) {
				t.Fatalf("guardada mal: %+v", a)
			}
		}
	}
}

func TestOnlyResultNeedsTheSamePlayersAndScores(t *testing.T) {
	a := adjourned{PlayerA: "a", PlayerB: "b", ScoreA: 293, ScoreB: 466}
	row := func(id int64, x, y string, sx, sy int) resultRow {
		return resultRow{id, []placing{{UserID: x, Score: sx}, {UserID: y, Score: sy}}}
	}
	rows := []resultRow{row(1, "a", "c", 293, 466), row(2, "b", "a", 466, 293), row(3, "a", "b", 466, 293)}
	if id, err := onlyResult(rows, a); err != nil || id != 2 {
		t.Fatalf("%d %v", id, err)
	}
	if _, err := onlyResult([]resultRow{row(1, "a", "b", 293, 466), row(2, "a", "b", 293, 466)}, a); err == nil {
		t.Fatal("aceptó un resultado ambiguo")
	}
}
