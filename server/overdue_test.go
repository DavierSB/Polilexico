package main

import (
	"context"
	"errors"
	"testing"
	"time"
)

type brokenStore struct{ store }

func (brokenStore) DueAdjourned(context.Context, time.Time) ([]adjourned, error) {
	return nil, errors.New("sin base de datos")
}

func (brokenStore) Correspondence(context.Context) ([]adjourned, error) {
	return nil, errors.New("sin base de datos")
}

func TestOverdueTurnPassesWithoutTheDatabase(t *testing.T) {
	srv := newTestServer(t)
	srv.hub.store = brokenStore{srv.hub.store}
	first, second := startedCorrespondence(t, srv)
	first.send(message{T: "park"})
	second.send(message{T: "park"})
	waitRoomsClosed(t, srv)
	late := lateGame(srv)
	srv.hub.expireOverdue(time.Now())
	second.waitUntil(func(m message) bool {
		return corrListed(m) && m.Adjourned[0].MyTurn && m.Adjourned[0].DueAt > time.Now().UnixMilli()
	})
	srv.hub.expire(late, time.Now())
	if a := srv.hub.current(late); !a.pending() || a.StrikesA+a.StrikesB != 1 {
		t.Fatalf("el turno venció dos veces: %+v", a)
	}
}

func TestOverdueTurnPassesInAnOpenRoom(t *testing.T) {
	srv := newTestServer(t)
	_, second := startedCorrespondence(t, srv)
	late := lateGame(srv)
	r := srv.hub.corrRoomOf(late.ID)
	r.mu.Lock()
	r.corr.TurnAt = late.TurnAt
	r.mu.Unlock()
	srv.hub.expireOverdue(time.Now())
	second.waitUntil(func(m message) bool { return corrListed(m) && m.Adjourned[0].MyTurn })
}

func TestTurnWithinItsDeadlineStays(t *testing.T) {
	srv := newTestServer(t)
	startedCorrespondence(t, srv)
	if late := srv.hub.overdueGames(time.Now()); len(late) != 0 {
		t.Fatalf("venció antes de tiempo: %+v", late)
	}
}

func lateGame(srv *testServer) adjourned {
	srv.hub.mu.Lock()
	defer srv.hub.mu.Unlock()
	for id, a := range srv.hub.adjourned {
		a.TurnAt = time.Now().Add(-a.deadline() - time.Second).UTC().Format(time.RFC3339)
		srv.hub.adjourned[id] = a
		return a
	}
	return adjourned{}
}
