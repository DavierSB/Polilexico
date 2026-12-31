package main

import (
	"context"
	"encoding/json"
	"net/http"
	"testing"
	"time"
)

func TestPeriodsStartOnTheHavanaCalendar(t *testing.T) {
	got := startsAt(time.Date(2026, time.November, 2, 3, 0, 0, 0, time.UTC))
	want := []string{"2026-11-01 00:00", "2026-10-26 00:00", "2026-11-01 00:00"}
	for i, at := range got.list() {
		if at.Format("2006-01-02 15:04") != want[i] {
			t.Fatalf("período %d empieza %v, no %s", i, at, want[i])
		}
	}
}

func TestEachPeriodHasItsOwnRecords(t *testing.T) {
	srv := newTestServer(t)
	srv.signUp(t, "Ana", "CU")
	srv.signUp(t, "Beto", "ES")
	ana, beto := findPlayer(t, srv, "Ana", "CU"), findPlayer(t, srv, "Beto", "ES")
	old := result{Mode: modeClassic, EndedAt: time.Now().AddDate(0, -2, 0), Players: []placing{{UserID: ana.ID, Score: 600, Result: "win"}}}
	srv.store.Record(context.Background(), old)
	recordGame(srv, placing{UserID: beto.ID, Score: 350, Result: "win"})
	got := fetchPeriods(t, srv)
	if got.All.Score.Name != "Ana" || got.Month.Score.Name != "Beto" || got.Week.Score.Value != 350 || got.Day.Wins.Value != 1 {
		t.Fatalf("períodos mezclados: %+v", got)
	}
}

func TestDailyRecordGamesAreKept(t *testing.T) {
	srv := newTestServer(t)
	srv.signUp(t, "Ana", "CU")
	ana := findPlayer(t, srv, "Ana", "CU")
	old := result{Mode: modeClassic, EndedAt: time.Now().AddDate(0, -2, 0), Players: []placing{{UserID: ana.ID, Score: 600}}}
	srv.store.Record(context.Background(), old)
	today, _ := srv.store.Record(context.Background(), result{Mode: modeClassic, Players: []placing{{UserID: ana.ID, Score: 300}}})
	ids, _ := srv.store.RecordGames(context.Background())
	for _, id := range ids {
		if id == today {
			return
		}
	}
	t.Fatalf("no se guarda la partida récord de hoy: %v", ids)
}

func TestTopsAreGroupedByPeriod(t *testing.T) {
	var rows []topRow
	data := `[{"period":1,"kind":"score","name":"Ana","country":"CU","value":500,"word":"","game_id":7},
		{"period":3,"kind":"bingo","name":"Beto","country":"ES","value":90,"word":"CABALLAJE","game_id":8}]`
	if err := json.Unmarshal([]byte(data), &rows); err != nil {
		t.Fatal(err)
	}
	got := groupTops(rows, 3, map[int64]bool{7: true})
	if got[0].Score.Game != 7 || got[0].Score.Name != "Ana" || got[2].Bingo.Word != "CABALLAJE" || got[2].Bingo.Game != 0 || got[1].Score != nil {
		t.Fatalf("filas mal repartidas: %+v", got)
	}
}

func fetchPeriods(t *testing.T, srv *testServer) recordPeriods {
	resp, err := http.Get(srv.URL + "/records/periods")
	if err != nil {
		t.Fatal(err)
	}
	defer resp.Body.Close()
	var r recordPeriods
	if err := json.NewDecoder(resp.Body).Decode(&r); err != nil || r.Month == nil || r.Week == nil || r.Day == nil {
		t.Fatalf("faltan períodos: %+v %v", r, err)
	}
	return r
}
