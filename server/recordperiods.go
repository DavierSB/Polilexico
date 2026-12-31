package main

import (
	"context"
	"log"
	"net/http"
	"sync"
	"time"
	_ "time/tzdata"
)

const recordsZone = "America/Havana"

type periodStarts struct {
	month, week, day time.Time
}

type recordPeriods struct {
	All   records  `json:"all"`
	Month *records `json:"month,omitempty"`
	Week  *records `json:"week,omitempty"`
	Day   *records `json:"day,omitempty"`
}

type periodCache struct {
	mu     sync.Mutex
	value  recordPeriods
	starts periodStarts
	at     time.Time
}

func startsAt(now time.Time) periodStarts {
	now = now.In(havana())
	year, month, day := now.Date()
	sinceMonday := (int(now.Weekday()) + 6) % 7
	at := func(d int) time.Time { return time.Date(year, month, d, 0, 0, 0, 0, now.Location()) }
	return periodStarts{month: at(1), week: at(day - sinceMonday), day: at(day)}
}

func havana() *time.Location {
	zone, err := time.LoadLocation(recordsZone)
	if err != nil {
		return time.UTC
	}
	return zone
}

func (p periodStarts) list() []time.Time { return []time.Time{p.month, p.week, p.day} }

func serveRecordPeriods(st store, all *recordCache) http.HandlerFunc {
	cache := &periodCache{}
	return func(w http.ResponseWriter, r *http.Request) {
		historic, err := all.get(r.Context(), st)
		if err != nil {
			reply(w)(nil, err)
			return
		}
		found := cache.get(r.Context(), st, time.Now())
		found.All = historic
		reply(w)(found, nil)
	}
}

func (c *periodCache) get(ctx context.Context, st store, now time.Time) recordPeriods {
	c.mu.Lock()
	defer c.mu.Unlock()
	starts := startsAt(now)
	if now.Sub(c.at) < recordsTTL && starts.day.Equal(c.starts.day) {
		return c.value
	}
	found, err := st.RecordsSince(ctx, starts.list())
	if err != nil {
		log.Printf("récords por período: %v", err)
		return recordPeriods{}
	}
	c.value, c.starts, c.at = recordPeriods{Month: &found[0], Week: &found[1], Day: &found[2]}, starts, now
	return c.value
}

type topRow struct {
	Period int    `json:"period"`
	Kind   string `json:"kind"`
	holder
	GameID int64 `json:"game_id"`
}

func (s *supabaseStore) RecordsSince(ctx context.Context, starts []time.Time) ([]records, error) {
	rows, err := s.topsSince(ctx, starts)
	if err != nil {
		return nil, err
	}
	saved, err := s.savedReplays(ctx, topGames(rows))
	if err != nil {
		log.Printf("partidas récord: %v", err)
	}
	return groupTops(rows, len(starts), saved), nil
}

func (s *supabaseStore) topsSince(ctx context.Context, starts []time.Time) ([]topRow, error) {
	texts := make([]string, len(starts))
	for i, t := range starts {
		texts[i] = t.UTC().Format(time.RFC3339)
	}
	var rows []topRow
	body := map[string]any{"starts": texts}
	err := s.call(ctx, request{method: "POST", path: "/rest/v1/rpc/record_tops", body: body}, &rows)
	return rows, err
}

func topGames(rows []topRow) []int64 {
	var ids []int64
	for _, r := range rows {
		if r.GameID != 0 {
			ids = append(ids, r.GameID)
		}
	}
	return ids
}

func groupTops(rows []topRow, periods int, saved map[int64]bool) []records {
	found := make([]records, periods)
	for _, r := range rows {
		if r.Period < 1 || r.Period > periods {
			continue
		}
		h := r.holder
		if saved[r.GameID] {
			h.Game = r.GameID
		}
		found[r.Period-1].put(r.Kind, &h)
	}
	return found
}

func (r *records) put(kind string, h *holder) {
	switch kind {
	case "games":
		r.Games = h
	case "wins":
		r.Wins = h
	case "bingo":
		r.Bingo = h
	case "plain":
		r.Plain = h
	case "score":
		r.Score = h
	}
}

func (s *memoryStore) RecordsSince(_ context.Context, starts []time.Time) ([]records, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	found := make([]records, len(starts))
	for i, since := range starts {
		found[i] = s.recordsSince(since)
	}
	return found, nil
}
