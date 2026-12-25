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

func TestRecordsCarryTheWord(t *testing.T) {
	srv := newTestServer(t)
	srv.signUp(t, "Ana", "CU")
	ana := findPlayer(t, srv, "Ana", "CU")
	recordGame(srv, placing{UserID: ana.ID, Score: 410, BestBingo: 104, BestBingoWord: "CABALLAJE", BestPlain: 66, BestPlainWord: "XI", Result: "win"})
	got, err := srv.store.Records(context.Background())
	if err != nil {
		t.Fatal(err)
	}
	if got.Bingo.Word != "CABALLAJE" || got.Plain == nil || got.Plain.Value != 66 || got.Plain.Word != "XI" {
		t.Fatalf("récords sin palabra: %+v %+v", got.Bingo, got.Plain)
	}
}

func TestPlainRecordIsEmptyWithoutPlays(t *testing.T) {
	srv := newTestServer(t)
	srv.signUp(t, "Ana", "CU")
	recordGame(srv, placing{UserID: findPlayer(t, srv, "Ana", "CU").ID, Score: 300, BestBingo: 80, Result: "win"})
	if got := fetchRecords(t, srv); got.Plain != nil {
		t.Fatalf("récord de jugada inventado: %+v", got.Plain)
	}
}

func TestPlainRecordWaitsForItsDebut(t *testing.T) {
	all := records{Bingo: &holder{Value: 90}, Plain: &holder{Value: 40}}
	if early := all.shownAt(plainDebut.Add(-time.Second)); early.Plain != nil || early.Bingo == nil {
		t.Fatalf("récord antes de tiempo: %+v", early)
	}
	if all.shownAt(plainDebut).Plain == nil {
		t.Fatal("el récord no aparece en su fecha")
	}
}

func TestBestsSplitBingoAndPlain(t *testing.T) {
	b := better(better(better(bests{}, 90, 7, "CABALLAJE"), 40, 3, "XI"), 30, 2, "OS")
	if b.bingo != 90 || b.bingoWord != "CABALLAJE" || b.plain != 40 || b.plainWord != "XI" || b.play != 90 {
		t.Fatalf("mejores jugadas mal separadas: %+v", b)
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
