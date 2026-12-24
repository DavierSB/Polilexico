package main

import (
	"testing"

	"github.com/coder/websocket"
)

func TestTimedGamesRunSideBySide(t *testing.T) {
	srv := newTestServer(t)
	onTurn, other, _ := secondGame(t, srv)
	waitGames(t, srv.hub, "Beto", 2)
	ana, _ := byName(onTurn, other, "Ana")
	ana.waitUntil(func(m message) bool { return m.T == "rival" && m.Online && m.Elsewhere })
}

func TestParkedPlayerHearsTheMove(t *testing.T) {
	srv := newTestServer(t)
	onTurn, other, codes := secondGame(t, srv)
	ana, beto := byName(onTurn, other, "Ana")
	code := codes["Ana"]
	if onTurn == beto {
		openGame(beto, codes["Ana"])
		beto.send(message{T: "move", Input: "pasar"})
		openGame(beto, codes["Caro"])
	}
	ana.send(message{T: "move", Input: "pasar"})
	m := beto.waitUntil(func(m message) bool { return m.T == "corrMove" && m.Live })
	if m.Code != code || m.Name != "Ana" {
		t.Fatalf("aviso %+v", m)
	}
}

func TestAdjournAskReachesAParkedPlayer(t *testing.T) {
	srv := newTestServer(t)
	onTurn, other, codes := secondGame(t, srv)
	ana, beto := byName(onTurn, other, "Ana")
	code := codes["Ana"]
	ana.send(message{T: "adjourn"})
	ask := beto.waitFor("adjournAsk")
	if ask.Code != code {
		t.Fatalf("código %q, quería %q", ask.Code, code)
	}
	beto.send(message{T: "adjournReply", Code: ask.Code, Accept: true})
	ana.waitUntil(func(m message) bool { return m.T == "closed" && m.Reason == adjournedReason })
	waitGames(t, srv.hub, "Beto", 1)
}

func TestParkedPlayerWhoDisconnectsIsAway(t *testing.T) {
	srv := newTestServer(t)
	onTurn, other, _ := secondGame(t, srv)
	ana, beto := byName(onTurn, other, "Ana")
	ana.waitUntil(func(m message) bool { return m.T == "rival" && m.Elsewhere })
	beto.conn.Close(websocket.StatusNormalClosure, "")
	ana.waitUntil(func(m message) bool { return m.T == "rival" && !m.Online })
	srv.connect(t, srv.logIn(t, "Beto", "ES"))
	ana.waitUntil(func(m message) bool { return m.T == "rival" && m.Online && m.Elsewhere })
}

func TestPublishingDuringAGame(t *testing.T) {
	srv := newTestServer(t)
	onTurn, other, _ := startedGame(t, srv)
	_, beto := byName(onTurn, other, "Ana")
	beto.send(message{T: "create", Mode: modeClassic})
	beto.mySeeks(1)
	beto.send(message{T: "create", Mode: modeDuplicate})
	beto.waitFor("involved")
}

func TestResumeDeclinedTellsTheAsker(t *testing.T) {
	srv := newTestServer(t)
	a, b, _ := startedGame(t, srv)
	agreeToAdjourn(a, b)
	item := b.waitUntil(func(m message) bool { return m.T == "lobby" && len(m.Adjourned) == 1 }).Adjourned[0]
	b.send(message{T: "resume", Code: item.ID})
	ask := a.waitFor("resumeAsk")
	a.send(message{T: "resumeReply", Code: ask.Code})
	if m := b.waitFor("resumeReply"); m.Code != item.ID || m.Accept {
		t.Fatalf("respuesta %+v", m)
	}
}

func secondGame(t *testing.T, srv *testServer) (*testClient, *testClient, map[string]string) {
	onTurn, other, _ := startedGame(t, srv)
	_, beto := byName(onTurn, other, "Ana")
	caro := srv.player(t, "Caro", "MX")
	caro.send(message{T: "create", Mode: modeClassic, TimeMs: 600_000})
	beto.send(message{T: "join", Code: caro.mySeeks(1)[0].ID})
	caro.waitFor("state")
	return onTurn, other, liveCodes(beto)
}

func liveCodes(c *testClient) map[string]string {
	codes := map[string]string{}
	for _, s := range c.waitUntil(func(m message) bool { return m.T == "lobby" && len(m.LiveSeats) == 2 }).LiveSeats {
		codes[s.Opponent] = s.ID
	}
	return codes
}

func openGame(c *testClient, code string) {
	c.send(message{T: "join", Code: code})
	c.waitUntil(func(m message) bool { return m.T == "room" && m.Code == code })
}

func byName(a, b *testClient, name string) (*testClient, *testClient) {
	if a.name == name {
		return a, b
	}
	return b, a
}

func TestSeekAcceptedDuringAGameStartsAside(t *testing.T) {
	srv := newTestServer(t)
	onTurn, other, _ := startedGame(t, srv)
	_, beto := byName(onTurn, other, "Ana")
	beto.send(message{T: "create", Mode: modeClassic, TimeMs: 600_000})
	code := beto.mySeeks(1)[0].ID
	caro := srv.player(t, "Caro", "MX")
	caro.send(message{T: "join", Code: code})
	m := beto.waitUntil(func(m message) bool { return m.T == "corrMove" || m.T == "room" })
	if m.T != "corrMove" || m.Kind != kindStart || m.Code != code {
		t.Fatalf("aviso %+v", m)
	}
	caro.waitUntil(func(m message) bool { return m.T == "rival" && m.Elsewhere })
}

func TestParkedPlayerHearsTheEnd(t *testing.T) {
	srv := newTestServer(t)
	onTurn, other, codes := secondGame(t, srv)
	ana, beto := byName(onTurn, other, "Ana")
	code := codes["Ana"]
	ana.send(message{T: "leave"})
	m := beto.waitUntil(func(m message) bool { return m.T == "corrMove" && m.Kind == kindEnd })
	if m.Code != code || m.Reason != "win" {
		t.Fatalf("aviso %+v", m)
	}
	beto.waitUntil(func(m message) bool {
		return m.T == "lobby" && len(m.LiveSeats) == 2 && m.LiveSeats[0].Result+m.LiveSeats[1].Result == "win"
	})
}
