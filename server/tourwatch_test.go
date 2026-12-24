package main

import (
	"context"
	"strings"
	"testing"
	"time"
)

func TestAnyoneSeesATournamentGameWithoutRacks(t *testing.T) {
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
	game := srv.hub.tours.find(id).Games[0]
	snap, err := srv.hub.tourGameSnapshot(id, game.ID)
	if err != nil {
		t.Fatal(err)
	}
	if len(snap.Names) != 2 || snap.Names[0] == "" || !strings.Contains(strings.ReplaceAll(snap.Save, `\"`, `"`), `lastKnownRacks":["",""]`) {
		t.Fatalf("vista inesperada: %+v %.300s", snap.Names, snap.Save)
	}
	if _, err := srv.hub.tourGameSnapshot(id, "otra"); err != errTourGameMissing {
		t.Fatalf("partida ajena al torneo: %v", err)
	}
}
