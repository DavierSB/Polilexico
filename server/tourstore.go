package main

import (
	"context"
	"net/url"
	"slices"
	"sort"
	"strconv"
	"strings"
)

type tourRow struct {
	ID        string     `json:"id"`
	Data      tournament `json:"data"`
	Ended     bool       `json:"ended"`
	UpdatedAt string     `json:"updated_at"`
}

type rankRow struct {
	Name    string `json:"name"`
	Country string `json:"country"`
	Games   int    `json:"games"`
	Wins    int    `json:"wins"`
	Losses  int    `json:"losses"`
	Draws   int    `json:"draws"`
}

const rankingLimit = 1000

func (s *supabaseStore) SaveTournament(ctx context.Context, t tournament) error {
	body := tourRow{ID: t.ID, Data: t, Ended: t.Ended != 0, UpdatedAt: nowText()}
	return s.call(ctx, request{method: "POST", path: "/rest/v1/tournaments", body: body, prefer: "resolution=merge-duplicates"}, nil)
}

func (s *supabaseStore) Tournaments(ctx context.Context) ([]tournament, error) {
	var rows []tourRow
	if err := s.call(ctx, request{method: "GET", path: "/rest/v1/tournaments?select=*&order=id.asc"}, &rows); err != nil {
		return nil, err
	}
	out := make([]tournament, len(rows))
	for i, r := range rows {
		out[i] = r.Data
	}
	return out, nil
}

func (s *supabaseStore) Ranking(ctx context.Context, query string) ([]rankRow, error) {
	path := "/rest/v1/player_ranking?select=name,country,games,wins,losses,draws&order=wins.desc,games.desc&limit=" + strconv.Itoa(rankingLimit)
	if q := strings.TrimSpace(query); q != "" {
		path += "&name=ilike." + url.QueryEscape("*"+q+"*")
	}
	var rows []rankRow
	err := s.call(ctx, request{method: "GET", path: path}, &rows)
	return rows, err
}

func (s *memoryStore) SaveTournament(_ context.Context, t tournament) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	if s.tours == nil {
		s.tours = map[string]tournament{}
	}
	s.tours[t.ID] = t
	return nil
}

func (s *memoryStore) Tournaments(context.Context) ([]tournament, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	out := make([]tournament, 0, len(s.tours))
	for _, t := range s.tours {
		out = append(out, t)
	}
	slices.SortFunc(out, func(x, y tournament) int { return strings.Compare(x.ID, y.ID) })
	return out, nil
}

func (s *memoryStore) Ranking(_ context.Context, query string) ([]rankRow, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	rows := map[string]*rankRow{}
	for _, r := range s.results {
		for _, p := range r.Players {
			s.rank(rows, p)
		}
	}
	return rankingOf(rows, strings.ToLower(strings.TrimSpace(query))), nil
}

func (s *memoryStore) rank(rows map[string]*rankRow, p placing) {
	u := s.users[p.UserID]
	if u == nil {
		return
	}
	row := rows[u.ID]
	if row == nil {
		row = &rankRow{Name: u.Name, Country: u.Country}
		rows[u.ID] = row
	}
	row.Games++
	switch p.Result {
	case "win":
		row.Wins++
	case "loss":
		row.Losses++
	default:
		row.Draws++
	}
}

func rankingOf(rows map[string]*rankRow, query string) []rankRow {
	out := []rankRow{}
	for _, r := range rows {
		if strings.Contains(strings.ToLower(r.Name), query) {
			out = append(out, *r)
		}
	}
	sort.Slice(out, func(i, j int) bool {
		if out[i].Wins != out[j].Wins {
			return out[i].Wins > out[j].Wins
		}
		return out[i].Games > out[j].Games
	})
	return out[:min(len(out), rankingLimit)]
}
