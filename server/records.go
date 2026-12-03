package main

import (
	"context"
	"net/http"
	"strings"
	"sync"
	"time"
)

const recordsTTL = 10 * time.Minute

type holder struct {
	Name    string `json:"name"`
	Country string `json:"country"`
	Value   int    `json:"value"`
}

type records struct {
	Games *holder `json:"games,omitempty"`
	Wins  *holder `json:"wins,omitempty"`
	Bingo *holder `json:"bingo,omitempty"`
	Score *holder `json:"score,omitempty"`
}

type recordCache struct {
	mu    sync.Mutex
	value records
	at    time.Time
}

func serveRecords(st store) http.HandlerFunc {
	cache := &recordCache{}
	return func(w http.ResponseWriter, r *http.Request) {
		reply(w)(cache.get(r.Context(), st))
	}
}

func (c *recordCache) get(ctx context.Context, st store) (records, error) {
	c.mu.Lock()
	defer c.mu.Unlock()
	if time.Since(c.at) < recordsTTL {
		return c.value, nil
	}
	value, err := st.Records(ctx)
	if err == nil {
		c.value, c.at = value, time.Now()
	}
	return value, err
}

type holderRow struct {
	UserID string `json:"user_id"`
	Value  int    `json:"value"`
}

type idRow struct {
	ID string `json:"id"`
}

func (s *supabaseStore) Records(ctx context.Context) (records, error) {
	skip, err := s.unrankedFilter(ctx)
	if err != nil {
		return records{}, err
	}
	paths := []string{
		"/rest/v1/player_stats?select=user_id,value:games&mode=eq.classic&order=games.desc&limit=1",
		"/rest/v1/player_stats?select=user_id,value:wins&mode=eq.classic&order=wins.desc&limit=1",
		"/rest/v1/game_players?select=user_id,value:best_bingo,games!inner(mode)&games.mode=eq.classic&user_id=not.is.null&order=best_bingo.desc,game_id.asc&limit=1",
		"/rest/v1/game_players?select=user_id,value:score,games!inner(mode)&games.mode=eq.classic&user_id=not.is.null&order=score.desc,game_id.asc&limit=1",
	}
	found := make([]*holder, len(paths))
	for i, path := range paths {
		h, err := s.topHolder(ctx, path+skip)
		if err != nil {
			return records{}, err
		}
		found[i] = h
	}
	return records{Games: found[0], Wins: found[1], Bingo: found[2], Score: found[3]}, nil
}

func (s *supabaseStore) unrankedFilter(ctx context.Context) (string, error) {
	var rows []idRow
	if err := s.call(ctx, request{method: "GET", path: "/rest/v1/profiles?select=id&unranked=is.true"}, &rows); err != nil || len(rows) == 0 {
		return "", err
	}
	ids := make([]string, len(rows))
	for i, r := range rows {
		ids[i] = r.ID
	}
	return "&user_id=not.in.(" + strings.Join(ids, ",") + ")", nil
}

func (s *supabaseStore) topHolder(ctx context.Context, path string) (*holder, error) {
	var rows []holderRow
	if err := s.call(ctx, request{method: "GET", path: path}, &rows); err != nil || len(rows) == 0 || rows[0].Value <= 0 {
		return nil, err
	}
	prof, err := s.profileByID(ctx, rows[0].UserID)
	if err != nil {
		return nil, err
	}
	return &holder{Name: prof.Username, Country: prof.Country, Value: rows[0].Value}, nil
}

func (s *memoryStore) Records(context.Context) (records, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	games, wins := map[string]int{}, map[string]int{}
	var bingo, score holderRow
	for _, r := range s.results {
		if r.Mode != modeClassic {
			continue
		}
		for _, p := range r.Players {
			games[p.UserID]++
			if p.Result == "win" {
				wins[p.UserID]++
			}
			bingo = higher(bingo, holderRow{p.UserID, p.BestBingo})
			score = higher(score, holderRow{p.UserID, p.Score})
		}
	}
	return records{Games: s.holderOf(most(games)), Wins: s.holderOf(most(wins)), Bingo: s.holderOf(bingo), Score: s.holderOf(score)}, nil
}

func higher(best, row holderRow) holderRow {
	if row.UserID != "" && row.Value > best.Value {
		return row
	}
	return best
}

func most(counts map[string]int) holderRow {
	var best holderRow
	for id, n := range counts {
		best = higher(best, holderRow{id, n})
	}
	return best
}

func (s *memoryStore) holderOf(row holderRow) *holder {
	u := s.users[row.UserID]
	if u == nil || row.Value <= 0 {
		return nil
	}
	return &holder{Name: u.Name, Country: u.Country, Value: row.Value}
}
