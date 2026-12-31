package main

import (
	"context"
	"log"
	"net/http"
	"strings"
	"sync"
	"time"
)

const recordsTTL = 10 * time.Minute

var plainDebut = time.Date(2026, time.December, 28, 0, 0, 0, 0, time.UTC)

type holder struct {
	Name    string `json:"name"`
	Country string `json:"country"`
	Value   int    `json:"value"`
	Word    string `json:"word,omitempty"`
	Game    int64  `json:"game,omitempty"`
}

type records struct {
	Games *holder `json:"games,omitempty"`
	Wins  *holder `json:"wins,omitempty"`
	Bingo *holder `json:"bingo,omitempty"`
	Score *holder `json:"score,omitempty"`
	Plain *holder `json:"plain,omitempty"`
}

type recordCache struct {
	mu    sync.Mutex
	value records
	at    time.Time
}

func serveRecords(st store, cache *recordCache) http.HandlerFunc {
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
	value = value.shownAt(time.Now())
	if err == nil {
		c.value, c.at = value, time.Now()
	}
	return value, err
}

func (r records) shownAt(now time.Time) records {
	if now.Before(plainDebut) {
		r.Plain = nil
	}
	return r
}

type holderRow struct {
	UserID string `json:"user_id"`
	Value  int    `json:"value"`
	Word   string `json:"word"`
	GameID int64  `json:"game_id"`
}

type idRow struct {
	ID string `json:"id"`
}

const (
	mostGames = "/rest/v1/player_stats?select=user_id,value:games&mode=eq.classic&order=games.desc&limit=1"
	mostWins  = "/rest/v1/player_stats?select=user_id,value:wins&mode=eq.classic&order=wins.desc&limit=1"
	bestBingo = "/rest/v1/game_players?select=game_id,user_id,value:best_bingo,word:best_bingo_word,games!inner(mode)&games.mode=eq.classic&user_id=not.is.null&order=best_bingo.desc,game_id.asc&limit=1"
	bestScore = "/rest/v1/game_players?select=game_id,user_id,value:score,games!inner(mode)&games.mode=eq.classic&user_id=not.is.null&order=score.desc,game_id.asc&limit=1"
	bestPlain = "/rest/v1/game_players?select=game_id,user_id,value:best_plain,word:best_plain_word,games!inner(mode)&games.mode=eq.classic&user_id=not.is.null&order=best_plain.desc,game_id.asc&limit=1"
)

func (s *supabaseStore) Records(ctx context.Context) (records, error) {
	rows, err := s.topRows(ctx, mostGames, mostWins, bestBingo, bestScore, bestPlain)
	if err != nil {
		return records{}, err
	}
	found := make([]*holder, len(rows))
	for i, row := range rows {
		if found[i], err = s.holderOf(ctx, row); err != nil {
			return records{}, err
		}
	}
	return s.withReplays(ctx, records{Games: found[0], Wins: found[1], Bingo: found[2], Score: found[3], Plain: found[4]}), nil
}

func (s *supabaseStore) RecordGames(ctx context.Context) ([]int64, error) {
	rows, err := s.topRows(ctx, bestBingo, bestScore, bestPlain)
	if err != nil {
		return nil, err
	}
	recent, err := s.topsSince(ctx, startsAt(time.Now()).list())
	if err != nil {
		log.Printf("récords por período: %v", err)
	}
	return append(gamesIn(rows), topGames(recent)...), nil
}

func (s *supabaseStore) withReplays(ctx context.Context, r records) records {
	saved, err := s.savedReplays(ctx, r.gameIDs())
	if err != nil {
		log.Printf("partidas récord: %v", err)
	}
	return r.onlySaved(func(id int64) bool { return saved[id] })
}

func (r records) gameIDs() []int64 {
	var ids []int64
	for _, h := range []*holder{r.Bingo, r.Score, r.Plain} {
		if h != nil && h.Game != 0 {
			ids = append(ids, h.Game)
		}
	}
	return ids
}

func (r records) onlySaved(saved func(int64) bool) records {
	for _, h := range []*holder{r.Bingo, r.Score, r.Plain} {
		if h != nil && !saved(h.Game) {
			h.Game = 0
		}
	}
	return r
}

func gamesIn(rows []holderRow) []int64 {
	var ids []int64
	for _, r := range rows {
		if r.Value > 0 {
			ids = append(ids, r.GameID)
		}
	}
	return ids
}

func (s *supabaseStore) topRows(ctx context.Context, paths ...string) ([]holderRow, error) {
	skip, err := s.unrankedFilter(ctx)
	if err != nil {
		return nil, err
	}
	tops := make([]holderRow, len(paths))
	for i, path := range paths {
		var rows []holderRow
		if err := s.call(ctx, request{method: "GET", path: path + skip}, &rows); err != nil {
			return nil, err
		}
		if len(rows) > 0 {
			tops[i] = rows[0]
		}
	}
	return tops, nil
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

func (s *supabaseStore) holderOf(ctx context.Context, row holderRow) (*holder, error) {
	if row.Value <= 0 {
		return nil, nil
	}
	prof, err := s.profileByID(ctx, row.UserID)
	if err != nil {
		return nil, err
	}
	return &holder{Name: prof.Username, Country: prof.Country, Value: row.Value, Word: row.Word, Game: row.GameID}, nil
}

func (s *memoryStore) Records(context.Context) (records, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	return s.recordsSince(time.Time{}), nil
}

func (s *memoryStore) recordsSince(since time.Time) records {
	games, wins := s.classicCounts(since)
	bingo, score, plain := s.classicTops(since)
	found := records{Games: s.holderOf(most(games)), Wins: s.holderOf(most(wins)), Bingo: s.holderOf(bingo), Score: s.holderOf(score), Plain: s.holderOf(plain)}
	return found.onlySaved(func(id int64) bool { return s.replays[id] != nil })
}

func (s *memoryStore) RecordGames(context.Context) ([]int64, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	var ids []int64
	for _, since := range append(startsAt(time.Now()).list(), time.Time{}) {
		bingo, score, plain := s.classicTops(since)
		ids = append(ids, gamesIn([]holderRow{bingo, score, plain})...)
	}
	return ids, nil
}

func (s *memoryStore) classicCounts(since time.Time) (games, wins map[string]int) {
	games, wins = map[string]int{}, map[string]int{}
	for _, r := range s.results {
		if r.Mode != modeClassic || r.EndedAt.Before(since) {
			continue
		}
		for _, p := range r.Players {
			games[p.UserID]++
			if p.Result == "win" {
				wins[p.UserID]++
			}
		}
	}
	return games, wins
}

func (s *memoryStore) classicTops(since time.Time) (bingo, score, plain holderRow) {
	for i, r := range s.results {
		if r.Mode != modeClassic || r.EndedAt.Before(since) {
			continue
		}
		id := int64(i + 1)
		for _, p := range r.Players {
			bingo = higher(bingo, holderRow{p.UserID, p.BestBingo, p.BestBingoWord, id})
			score = higher(score, holderRow{UserID: p.UserID, Value: p.Score, GameID: id})
			plain = higher(plain, holderRow{p.UserID, p.BestPlain, p.BestPlainWord, id})
		}
	}
	return bingo, score, plain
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
		best = higher(best, holderRow{UserID: id, Value: n})
	}
	return best
}

func (s *memoryStore) holderOf(row holderRow) *holder {
	u := s.users[row.UserID]
	if u == nil || row.Value <= 0 {
		return nil
	}
	return &holder{Name: u.Name, Country: u.Country, Value: row.Value, Word: row.Word, Game: row.GameID}
}
