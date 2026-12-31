package main

import (
	"context"
	"net/http"
	"net/url"
	"slices"
	"strconv"

	"lexico/engine/modes/classic"
)

const (
	errGameMissing    = userError("Esa partida no está guardada.")
	errNotResigned    = userError("Esa partida no terminó por abandono en un torneo en juego.")
	errResultNotFound = userError("No se encontró un único resultado de esa partida.")
)

func (h *hub) reopenTourGame(ctx context.Context, id string) error {
	a, err := h.resignedGame(ctx, id)
	if err != nil {
		return err
	}
	resultID, err := h.store.FindResult(ctx, a)
	if err != nil {
		return err
	}
	if a, err = reopened(a); err != nil {
		return err
	}
	h.closeTourRoom(id, "La partida se reabrió.")
	if err := h.store.SaveAdjourned(ctx, a); err != nil {
		return err
	}
	h.keepAdjourned(a)
	h.clearTourResult(a)
	h.refreshPlayers(a)
	return h.store.DropResult(ctx, resultID)
}

func (h *hub) resignedGame(ctx context.Context, id string) (adjourned, error) {
	playerID := h.resignedPlayer(id)
	if playerID == "" {
		return adjourned{}, errNotResigned
	}
	list, err := h.store.Adjourned(ctx, playerID)
	if err != nil {
		return adjourned{}, err
	}
	i := slices.IndexFunc(list, func(a adjourned) bool { return a.ID == id })
	if i < 0 || list[i].Reason != reasonResign {
		return adjourned{}, errGameMissing
	}
	return list[i], nil
}

func (h *hub) resignedPlayer(id string) string {
	tb := h.tours
	tb.mu.Lock()
	defer tb.mu.Unlock()
	for _, t := range tb.list {
		if g := t.game(id); g != nil && t.Ended == 0 && g.Reason == reasonResign {
			return g.A
		}
	}
	return ""
}

func reopened(a adjourned) (adjourned, error) {
	save, err := classic.Reopen(a.Save)
	if err != nil {
		return a, err
	}
	m, err := classic.LoadMatch(save, listener(func() {}))
	if err != nil {
		return a, err
	}
	defer m.Close()
	a.refresh(m, save)
	a.Outcome, a.Reason, a.SeenA, a.SeenB = "", "", false, false
	a.TurnAt = nowText()
	return a, nil
}

func (h *hub) clearTourResult(a adjourned) {
	tb := h.tours
	tb.mu.Lock()
	defer tb.mu.Unlock()
	t := tb.find(a.Tournament)
	if t == nil {
		return
	}
	if g := t.game(a.ID); g != nil {
		g.ScoreA, g.ScoreB, g.Outcome, g.Reason = 0, 0, "", ""
	}
	t.Champion = t.mathChampion()
	tb.save(t)
	h.refreshTour(t)
}

func adminReopenTourGame(h *hub) http.HandlerFunc {
	return adminOnly(func(w http.ResponseWriter, r *http.Request) {
		var body struct{ Game string }
		if decode(w, r, &body) {
			reply(w)(map[string]bool{"ok": true}, h.reopenTourGame(r.Context(), body.Game))
		}
	})
}

type resultRow struct {
	GameID  int64     `json:"id"`
	Players []placing `json:"game_players"`
}

func (s *supabaseStore) FindResult(ctx context.Context, a adjourned) (int64, error) {
	path := "/rest/v1/games?select=id,game_players(user_id,name,score,result)&mode=eq." + modeClassic + "&started_at=eq." + url.QueryEscape(a.CreatedAt)
	var rows []resultRow
	if err := s.call(ctx, request{method: "GET", path: path}, &rows); err != nil {
		return 0, err
	}
	return onlyResult(rows, a)
}

func onlyResult(rows []resultRow, a adjourned) (int64, error) {
	rows = slices.DeleteFunc(rows, func(r resultRow) bool { return !sameGame(r.Players, a) })
	if len(rows) != 1 {
		return 0, errResultNotFound
	}
	return rows[0].GameID, nil
}

func sameGame(players []placing, a adjourned) bool {
	scored := func(id string, score int) bool {
		return slices.ContainsFunc(players, func(p placing) bool { return p.UserID == id && p.Score == score })
	}
	return len(players) == 2 && scored(a.PlayerA, a.ScoreA) && scored(a.PlayerB, a.ScoreB)
}

func (s *supabaseStore) DropResult(ctx context.Context, gameID int64) error {
	return s.call(ctx, request{method: "DELETE", path: "/rest/v1/games?id=eq." + strconv.FormatInt(gameID, 10)}, nil)
}

func (s *memoryStore) FindResult(_ context.Context, a adjourned) (int64, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	var rows []resultRow
	for i, r := range s.results {
		rows = append(rows, resultRow{int64(i + 1), r.Players})
	}
	return onlyResult(rows, a)
}

func (s *memoryStore) DropResult(_ context.Context, gameID int64) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	s.results[gameID-1] = result{}
	return nil
}
