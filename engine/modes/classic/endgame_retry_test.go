package classic

import (
	"testing"

	"lexico/engine/internal/testenv"
)

func TestRetryStartsTheSameEndgameAgain(t *testing.T) {
	m := findEndgameMatch(t)
	rack, board, moves := m.Game().Rack(), m.Game().Board(), m.Game().MoveCount()
	playYourTurn(t, m)
	retried := mustRetry(t, m)
	g := retried.Game()
	if g.Rack() != rack || g.Board() != board || g.MoveCount() != moves || retried.Paused() || !retried.CanRetry() {
		t.Fatalf("atril %q tablero igual %v jugadas %d pausa %v", g.Rack(), g.Board() == board, g.MoveCount(), retried.Paused())
	}
}

func TestRetrySurvivesSaving(t *testing.T) {
	m := findEndgameMatch(t)
	rack := m.Game().Rack()
	playYourTurn(t, m)
	text, err := m.Save()
	if err != nil {
		t.Fatal(err)
	}
	loaded, err := LoadMatch(text, nil)
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(loaded.Close)
	if got := mustRetry(t, loaded).Game().Rack(); got != rack {
		t.Fatalf("atril %q, debía ser %q", got, rack)
	}
}

func TestClassicMatchCannotRetry(t *testing.T) {
	m, _, _ := newTestMatch(t, 0, false)
	if _, err := m.Retry(nil); m.CanRetry() || err == nil {
		t.Fatal("una clásica no debería poder reintentarse")
	}
}

func findEndgameMatch(t *testing.T) *Match {
	t.Helper()
	testenv.Init(t)
	m, err := NewEndgameSearch(EndgameMinBag, EndgameMaxBag, -LeadLimit, LeadLimit, QAnywhere).Match(0, 0, false, nil)
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(m.Close)
	return m
}

func mustRetry(t *testing.T, m *Match) *Match {
	t.Helper()
	retried, err := m.Retry(nil)
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(retried.Close)
	return retried
}
