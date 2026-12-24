package main

import (
	"bytes"
	"compress/gzip"
	"context"
	"encoding/base64"
	"encoding/json"
	"io"
	"log"
	"net/http"
	"slices"
	"strconv"
	"strings"
	"time"

	"lexico/engine/modes/classic"
)

const (
	replayTimeout = 30 * time.Second
	replayCaching = "public, max-age=86400"
	errNoReplay   = "Esa partida no está guardada."
)

func replayOf(g *classic.Game) *classic.Replay {
	r, err := g.PublicReplay()
	if err != nil {
		log.Printf("no se pudo copiar la partida: %v", err)
		return nil
	}
	return r
}

func keepReplay(st store, gameID int64, r *classic.Replay) {
	if r == nil {
		return
	}
	ctx, cancel := context.WithTimeout(context.Background(), replayTimeout)
	defer cancel()
	if err := keepIfRecord(ctx, st, gameID, r); err != nil {
		log.Printf("no se guardó la partida récord %d: %v", gameID, err)
	}
}

func keepIfRecord(ctx context.Context, st store, gameID int64, r *classic.Replay) error {
	tops, err := st.RecordGames(ctx)
	if err != nil || !slices.Contains(tops, gameID) {
		return err
	}
	data, err := packReplay(r)
	if err != nil {
		return err
	}
	return st.SaveReplay(ctx, gameID, data)
}

func packReplay(r *classic.Replay) ([]byte, error) {
	var out bytes.Buffer
	w := gzip.NewWriter(&out)
	if err := json.NewEncoder(w).Encode(r); err != nil {
		return nil, err
	}
	err := w.Close()
	return out.Bytes(), err
}

func serveReplay(st store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, err := strconv.ParseInt(r.URL.Query().Get("id"), 10, 64)
		if err != nil {
			noReplay(w)
			return
		}
		data, err := st.Replay(r.Context(), id)
		switch {
		case err != nil:
			reply(w)(nil, err)
		case data == nil:
			noReplay(w)
		default:
			sendReplay(w, r, data)
		}
	}
}

func noReplay(w http.ResponseWriter) {
	writeJSON(w, http.StatusNotFound, map[string]string{"error": errNoReplay})
}

func sendReplay(w http.ResponseWriter, r *http.Request, packed []byte) {
	w.Header().Set("Content-Type", "application/json")
	w.Header().Set("Cache-Control", replayCaching)
	w.Header().Set("Vary", "Accept-Encoding")
	if strings.Contains(r.Header.Get("Accept-Encoding"), "gzip") {
		w.Header().Set("Content-Encoding", "gzip")
		w.Write(packed)
		return
	}
	if plain, err := gzip.NewReader(bytes.NewReader(packed)); err == nil {
		io.Copy(w, plain)
	}
}

type replayRow struct {
	GameID int64  `json:"game_id"`
	Data   string `json:"data,omitempty"`
}

func (s *supabaseStore) SaveReplay(ctx context.Context, gameID int64, data []byte) error {
	body := replayRow{GameID: gameID, Data: base64.StdEncoding.EncodeToString(data)}
	return s.call(ctx, request{method: "POST", path: "/rest/v1/record_games", body: body, prefer: "resolution=merge-duplicates"}, nil)
}

func (s *supabaseStore) Replay(ctx context.Context, gameID int64) ([]byte, error) {
	var rows []replayRow
	path := "/rest/v1/record_games?select=game_id,data&game_id=" + eq(strconv.FormatInt(gameID, 10))
	if err := s.call(ctx, request{method: "GET", path: path}, &rows); err != nil || len(rows) == 0 {
		return nil, err
	}
	return base64.StdEncoding.DecodeString(rows[0].Data)
}

func (s *supabaseStore) savedReplays(ctx context.Context, ids []int64) (map[int64]bool, error) {
	if len(ids) == 0 {
		return nil, nil
	}
	texts := make([]string, len(ids))
	for i, id := range ids {
		texts[i] = strconv.FormatInt(id, 10)
	}
	var rows []replayRow
	err := s.call(ctx, request{method: "GET", path: "/rest/v1/record_games?select=game_id&game_id=in.(" + strings.Join(texts, ",") + ")"}, &rows)
	saved := map[int64]bool{}
	for _, r := range rows {
		saved[r.GameID] = true
	}
	return saved, err
}

func (s *memoryStore) SaveReplay(_ context.Context, gameID int64, data []byte) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	s.replays[gameID] = data
	return nil
}

func (s *memoryStore) Replay(_ context.Context, gameID int64) ([]byte, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	return s.replays[gameID], nil
}
