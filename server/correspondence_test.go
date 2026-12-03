package main

import (
	"testing"
	"time"
)

func TestCorrespondenceStaysAliveAfterBothLeave(t *testing.T) {
	srv := newTestServer(t)
	mover, waiting := startedCorrespondence(t, srv)
	item := waiting.waitUntil(corrListed).Adjourned[0]
	if item.DeadlineMs != defaultDeadline.Milliseconds() || item.MyTurn {
		t.Fatalf("plazo o turno mal: %+v", item)
	}
	waiting.send(message{T: "park"})
	mover.waitUntil(func(m message) bool { return m.T == "rival" && !m.Online })
	mover.send(message{T: "move", Input: "pasar"})
	if n := waiting.waitFor("corrMove"); n.Kind != "pass" || n.Code != item.ID || len(n.Scores) != 2 {
		t.Fatalf("aviso inesperado: %+v", n)
	}
	mover.send(message{T: "park"})
	waitRoomsClosed(t, srv)
	waiting.send(message{T: "resume", Code: item.ID})
	waiting.waitFor("state")
}

func TestTwoMissedTurnsInARowLoseTheGame(t *testing.T) {
	srv := newTestServer(t)
	mover, waiting := startedCorrespondence(t, srv)
	id := waiting.waitUntil(corrListed).Adjourned[0].ID
	mover.send(message{T: "park"})
	waiting.send(message{T: "park"})
	waitRoomsClosed(t, srv)
	overdue(srv, id)
	if n := waiting.waitFor("corrMove"); n.Kind != kindTimeout {
		t.Fatalf("aviso inesperado: %+v", n)
	}
	overdue(srv, id)
	overdue(srv, id)
	won := waiting.waitUntil(func(m message) bool { return m.T == "lobby" && len(m.Adjourned) == 1 && m.Adjourned[0].Result != "" })
	if r := won.Adjourned[0]; r.Result != "win" || r.Reason != reasonTimeout {
		t.Fatalf("resultado inesperado: %+v", r)
	}
}

func TestCorrespondenceDoesNotBlockATimedGame(t *testing.T) {
	srv := newTestServer(t)
	mover, _ := startedCorrespondence(t, srv)
	carla := srv.player(t, "Carla", "MX")
	carla.send(message{T: "create", Mode: modeClassic, TimeMs: 600_000})
	mover.send(message{T: "join", Code: carla.mySeeks(1)[0].ID})
	mover.waitUntil(func(m message) bool { return m.T == "room" && !m.Untimed })
	carla.waitFor("state")
}

func TestOldClientAdjournKeepsTheCorrespondence(t *testing.T) {
	srv := newTestServer(t)
	ana := srv.connectAs(t, srv.signUp(t, "Ana", "CU"), recordProtocol)
	beto := srv.player(t, "Beto", "ES")
	ana.send(message{T: "create", Mode: modeClassic, Untimed: true})
	beto.send(message{T: "join", Code: ana.mySeeks(1)[0].ID})
	ana.waitFor("state")
	ana.send(message{T: "adjourn"})
	ana.waitUntil(func(m message) bool { return m.T == "closed" && m.Reason == adjournedReason })
	if item := beto.waitUntil(corrListed).Adjourned[0]; item.Result != "" {
		t.Fatalf("la partida terminó: %+v", item)
	}
}

func TestResigningEndsTheCorrespondence(t *testing.T) {
	srv := newTestServer(t)
	mover, waiting := startedCorrespondence(t, srv)
	waiting.send(message{T: "park"})
	mover.send(message{T: "leave"})
	won := waiting.waitUntil(func(m message) bool { return m.T == "lobby" && len(m.Adjourned) == 1 && m.Adjourned[0].Result != "" })
	if r := won.Adjourned[0]; r.Result != "win" || r.Reason != reasonResign {
		t.Fatalf("resultado inesperado: %+v", r)
	}
}

func startedCorrespondence(t *testing.T, srv *testServer) (*testClient, *testClient) {
	ana, beto := srv.player(t, "Ana", "CU"), srv.player(t, "Beto", "ES")
	ana.send(message{T: "create", Mode: modeClassic, Untimed: true})
	beto.send(message{T: "join", Code: ana.mySeeks(1)[0].ID})
	a := ana.waitFor("state")
	beto.waitFor("state")
	if turnIsFirst(t, a.Save) {
		return ana, beto
	}
	return beto, ana
}

func corrListed(m message) bool {
	return m.T == "lobby" && len(m.Adjourned) == 1 && m.Adjourned[0].Untimed
}

func overdue(srv *testServer, id string) {
	srv.hub.mu.Lock()
	a := srv.hub.adjourned[id]
	srv.hub.mu.Unlock()
	a.TurnAt = time.Now().Add(-a.deadline() - time.Minute).UTC().Format(time.RFC3339)
	srv.hub.storeRecord(a)
	srv.hub.sweep(time.Now())
}

func waitRoomsClosed(t *testing.T, srv *testServer) {
	t.Helper()
	for range 50 {
		srv.hub.mu.Lock()
		open := len(srv.hub.rooms)
		srv.hub.mu.Unlock()
		if open == 0 {
			return
		}
		time.Sleep(50 * time.Millisecond)
	}
	t.Fatal("la sala no se cerró")
}
