package main

import (
	"context"
	"encoding/json"
	"net/http"
	"testing"
	"time"
)

func TestRecordsShowTheHistoricBest(t *testing.T) {
	srv := newTestServer(t)
	srv.signUp(t, "Ana", "CU")
	srv.signUp(t, "Beto", "ES")
	ana, beto := findPlayer(t, srv, "Ana", "CU"), findPlayer(t, srv, "Beto", "ES")
	recordGame(srv, placing{UserID: ana.ID, Score: 410, BestBingo: 70, Result: "win"}, placing{UserID: beto.ID, Score: 380, BestBingo: 92, Result: "loss"})
	recordGame(srv, placing{UserID: ana.ID, Score: 300, Result: "win"}, placing{UserID: beto.ID, Score: 250, Result: "loss"})
	got := fetchRecords(t, srv)
	if got.Wins.Name != "Ana" || got.Wins.Value != 2 || got.Bingo.Name != "Beto" || got.Bingo.Value != 92 || got.Score.Value != 410 || got.Games.Value != 2 {
		t.Fatalf("récords inesperados: %+v %+v %+v %+v", got.Games, got.Wins, got.Bingo, got.Score)
	}
}

func findPlayer(t *testing.T, srv *testServer, name, country string) player {
	p, err := srv.store.Find(context.Background(), name, country)
	if err != nil {
		t.Fatal(err)
	}
	return p
}

func recordGame(srv *testServer, players ...placing) {
	srv.store.Record(context.Background(), result{Mode: modeClassic, StartedAt: time.Now(), Players: players})
}

func fetchRecords(t *testing.T, srv *testServer) records {
	resp, err := http.Get(srv.URL + "/records")
	if err != nil {
		t.Fatal(err)
	}
	defer resp.Body.Close()
	var r records
	json.NewDecoder(resp.Body).Decode(&r)
	if r.Games == nil || r.Wins == nil || r.Bingo == nil || r.Score == nil {
		t.Fatalf("faltan récords: %+v", r)
	}
	return r
}
