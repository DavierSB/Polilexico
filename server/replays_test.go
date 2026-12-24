package main

import (
	"context"
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"net/http/httptest"
	"strconv"
	"strings"
	"testing"
	"time"

	"lexico/engine/modes/classic"
)

type failingReplays struct{ *memoryStore }

func (failingReplays) SaveReplay(context.Context, int64, []byte) error {
	return errors.New("sin espacio")
}

func (failingReplays) RecordGames(ctx context.Context) ([]int64, error) {
	return []int64{1}, nil
}

func TestLiveRecordGameCanBeOpened(t *testing.T) {
	srv := newTestServer(t)
	mover, waiting := startedClassic(t, srv, false)
	playBest(t, srv, mover)
	waiting.waitUntil(func(m message) bool { return m.T == "state" && moveCount(t, m.Save) == 1 })
	mover.send(message{T: "leave"})
	waitStats(t, srv, waiting.name, waiting.country, "win")
	recording.Wait()
	checkOpenRecord(t, srv, mover, waiting)
}

func TestCorrespondenceRecordGameCanBeOpened(t *testing.T) {
	srv := newTestServer(t)
	mover, waiting := startedClassic(t, srv, true)
	playBest(t, srv, mover)
	waiting.waitUntil(func(m message) bool { return m.T == "state" && moveCount(t, m.Save) == 1 })
	waiting.send(message{T: "park"})
	mover.send(message{T: "park"})
	waitRoomsClosed(t, srv)
	if code := srv.post(t, "/account/delete", account{Name: waiting.name, Country: waiting.country, Password: "secreta"}, nil); code != 200 {
		t.Fatalf("no se borró: %d", code)
	}
	recording.Wait()
	checkOpenRecord(t, srv, mover, waiting)
}

func TestOnlyRecordGamesAreKept(t *testing.T) {
	st := newMemoryStore()
	st.users["a"] = &memoryUser{player: player{Name: "Ana"}}
	first := finishGame(st, 400, 90)
	finishGame(st, 300, 80)
	better := finishGame(st, 500, 70)
	for id, want := range map[int64]bool{first: true, first + 1: false, better: true} {
		if got, _ := st.Replay(context.Background(), id); (got != nil) != want {
			t.Fatalf("partida %d guardada: %v", id, got != nil)
		}
	}
	r, _ := st.Records(context.Background())
	if r.Score.Game != better || r.Bingo.Game != first || r.Games.Game != 0 || r.Wins.Game != 0 {
		t.Fatalf("%+v %+v %+v", r.Score, r.Bingo, r.Games)
	}
}

func TestTiedRecordKeepsTheFirstGame(t *testing.T) {
	st := newMemoryStore()
	st.users["a"] = &memoryUser{player: player{Name: "Ana"}}
	first := finishGame(st, 400, 90)
	tied := finishGame(st, 400, 90)
	if got, _ := st.Replay(context.Background(), tied); got != nil {
		t.Fatal("un empate no es récord")
	}
	if r, _ := st.Records(context.Background()); r.Score.Game != first {
		t.Fatalf("%+v", r.Score)
	}
}

func TestReplayFailureKeepsTheResult(t *testing.T) {
	st := failingReplays{newMemoryStore()}
	finishGame(st, 400, 90)
	if len(st.results) != 1 {
		t.Fatal("se perdió el resultado")
	}
}

func TestUnknownReplayIsNotFound(t *testing.T) {
	srv := newTestServer(t)
	for _, id := range []string{"7", "", "x"} {
		if code, _ := getReplay(t, srv, id); code != http.StatusNotFound {
			t.Fatalf("%q: %d", id, code)
		}
	}
}

func TestReplayIsServedWithoutGzipToo(t *testing.T) {
	data, _ := packReplay(&classic.Replay{Log: "{}", GCG: "g"})
	w := httptest.NewRecorder()
	sendReplay(w, httptest.NewRequest("GET", "/records/game?id=1", nil), data)
	if body := w.Body.String(); w.Header().Get("Content-Encoding") != "" || !strings.Contains(body, `"gcg":"g"`) {
		t.Fatal(body)
	}
}

func TestSupabaseWithoutTheTable(t *testing.T) {
	saved := 0
	st := fakeSupabase(t, func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusNotFound)
	}, &saved)
	r, err := st.Records(context.Background())
	if err != nil || r.Score == nil || r.Score.Value != 410 || r.Score.Game != 0 {
		t.Fatalf("%v %+v", err, r.Score)
	}
	finishGame(st, 410, 90)
	if saved != 1 {
		t.Fatalf("resultados guardados: %d", saved)
	}
}

func TestSupabaseKeepsAndServesTheReplay(t *testing.T) {
	kept, saved := map[string]string{}, 0
	st := fakeSupabase(t, func(w http.ResponseWriter, r *http.Request) {
		if r.Method == http.MethodPost {
			var row replayRow
			json.NewDecoder(r.Body).Decode(&row)
			kept[strconv.FormatInt(row.GameID, 10)] = row.Data
			return
		}
		rows := []replayRow{}
		for id, data := range kept {
			n, _ := strconv.ParseInt(id, 10, 64)
			rows = append(rows, replayRow{n, data})
		}
		json.NewEncoder(w).Encode(rows)
	}, &saved)
	if finishGame(st, 410, 90); len(kept) != 1 {
		t.Fatalf("guardadas: %d", len(kept))
	}
	r, _ := st.Records(context.Background())
	data, err := st.Replay(context.Background(), 9)
	if r.Score.Game != 9 || r.Games.Game != 0 || err != nil || len(data) == 0 {
		t.Fatalf("%+v %v %d", r.Score, err, len(data))
	}
}

func fakeSupabase(t *testing.T, replays http.HandlerFunc, saved *int) *supabaseStore {
	mux := http.NewServeMux()
	mux.HandleFunc("/rest/v1/record_games", replays)
	mux.HandleFunc("GET /rest/v1/profiles", func(w http.ResponseWriter, r *http.Request) {
		if r.URL.Query().Has("unranked") {
			w.Write([]byte(`[{"id":"flota"}]`))
			return
		}
		w.Write([]byte(`[{"id":"a","username":"Ana","country":"CU"}]`))
	})
	mux.HandleFunc("GET /rest/v1/player_stats", func(w http.ResponseWriter, _ *http.Request) {
		w.Write([]byte(`[{"user_id":"a","value":3}]`))
	})
	mux.HandleFunc("GET /rest/v1/game_players", func(w http.ResponseWriter, r *http.Request) {
		if !strings.Contains(r.URL.RawQuery, "not.in.(flota)") {
			t.Errorf("sin filtro de cuentas: %s", r.URL.RawQuery)
		}
		w.Write([]byte(`[{"user_id":"a","value":410,"game_id":9}]`))
	})
	mux.HandleFunc("POST /rest/v1/games", func(w http.ResponseWriter, _ *http.Request) { w.Write([]byte(`[{"id":9}]`)) })
	mux.HandleFunc("POST /rest/v1/game_players", func(http.ResponseWriter, *http.Request) { *saved++ })
	srv := httptest.NewServer(mux)
	t.Cleanup(srv.Close)
	return newSupabaseStore(srv.URL, "k")
}

func finishGame(st store, score, bingo int) int64 {
	r := result{Mode: modeClassic, StartedAt: time.Now(), Replay: &classic.Replay{Log: "{}"},
		Players: []placing{{UserID: "a", Name: "Ana", Score: score, BestBingo: bingo, Result: "win"}}}
	record(st, r)
	recording.Wait()
	if m, ok := st.(*memoryStore); ok {
		return int64(len(m.results))
	}
	return 0
}

func startedClassic(t *testing.T, srv *testServer, untimed bool) (*testClient, *testClient) {
	if untimed {
		return startedCorrespondence(t, srv)
	}
	ana, beto := srv.player(t, "Ana", "CU"), srv.player(t, "Beto", "ES")
	ana.send(message{T: "create", Mode: modeClassic, TimeMs: 600_000})
	beto.send(message{T: "join", Code: ana.mySeeks(1)[0].ID})
	save := ana.waitFor("state").Save
	beto.waitFor("state")
	if turnIsFirst(t, save) {
		return ana, beto
	}
	return beto, ana
}

func playBest(t *testing.T, srv *testServer, c *testClient) {
	t.Helper()
	p, _ := srv.store.Find(context.Background(), c.name, c.country)
	r := srv.hub.roomOf(p.ID).(*classicRoom)
	r.mu.Lock()
	save, err := r.match.Save()
	r.mu.Unlock()
	if err != nil {
		t.Fatal(err)
	}
	input := bestInput(gameOf(t, save), c.name == "Ana")
	if input == "pasar" || strings.HasPrefix(input, "cambiar") {
		t.Skip("atril sin jugada con puntos")
	}
	c.send(message{T: "move", Input: input})
}

func gameOf(t *testing.T, save string) *classic.Game {
	t.Helper()
	m, err := classic.LoadMirror(save, true, listener(func() {}))
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(m.Close)
	return m.Game()
}

func moveCount(t *testing.T, save string) int {
	return gameOf(t, save).MoveCount()
}

func getReplay(t *testing.T, srv *testServer, id string) (int, string) {
	t.Helper()
	resp, err := http.Get(srv.URL + "/records/game?id=" + id)
	if err != nil {
		t.Fatal(err)
	}
	defer resp.Body.Close()
	body, _ := io.ReadAll(resp.Body)
	return resp.StatusCode, string(body)
}

func checkOpenRecord(t *testing.T, srv *testServer, mover, waiting *testClient) {
	t.Helper()
	r, err := srv.store.Records(context.Background())
	if err != nil || r.Score == nil || r.Score.Game == 0 {
		t.Fatalf("récord sin partida: %v %+v", err, r.Score)
	}
	code, body := getReplay(t, srv, strconv.FormatInt(r.Score.Game, 10))
	var got classic.Replay
	if code != 200 || json.Unmarshal([]byte(body), &got) != nil || got.GCG == "" {
		t.Fatalf("%d %.200s", code, body)
	}
	var kept struct {
		Turns     []struct{}
		Countries []string
		Human     string `json:"human_name"`
		Bot       string `json:"bot_name"`
	}
	json.Unmarshal([]byte(got.Log), &kept)
	if len(kept.Turns) == 0 || kept.Human != "Ana" || kept.Bot != "Beto" || len(kept.Countries) != 2 || kept.Countries[0] != "CU" {
		t.Fatalf("%+v", kept)
	}
	checkNothingPrivate(t, srv, body)
}

func checkNothingPrivate(t *testing.T, srv *testServer, body string) {
	t.Helper()
	srv.store.mu.Lock()
	defer srv.store.mu.Unlock()
	secrets := []string{`\"ids\"`}
	for _, p := range srv.store.results[0].Players {
		secrets = append(secrets, p.UserID)
	}
	for key := range srv.store.access {
		secrets = append(secrets, key)
	}
	for _, s := range secrets {
		if strings.Contains(body, s) {
			t.Fatalf("la partida pública lleva %q", s)
		}
	}
}
