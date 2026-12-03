package classic

import (
	"os"
	"strings"
	"testing"
)

func TestRetryFromTheFinishedRecord(t *testing.T) {
	m := findEndgameMatch(t)
	rack, board, moves := m.Game().Rack(), m.Game().Board(), m.Game().MoveCount()
	playYourTurn(t, m)
	m.Resign(m.game.humanIdx == 0)
	log, gcg := readRecord(t, m.Game().Result().RecordPath)
	if !CanRetryRecord(log) {
		t.Fatal("el final terminado debería poder volver a jugarse")
	}
	retried, err := RetryRecord(log, gcg, 0, 0, false, nil)
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(retried.Close)
	g := retried.Game()
	if g.Rack() != rack || g.Board() != board || g.MoveCount() != moves || g.Result() != nil || !retried.CanRetry() {
		t.Fatalf("atril %q (debía %q) tablero igual %v jugadas %d (debían %d)", g.Rack(), rack, g.Board() == board, g.MoveCount(), moves)
	}
}

func TestClassicRecordCannotBeRetried(t *testing.T) {
	m, _, _ := newTestMatch(t, 0, false)
	playYourTurn(t, m)
	m.Resign(true)
	log, _ := readRecord(t, m.Game().Result().RecordPath)
	if CanRetryRecord(log) {
		t.Fatal("una clásica no es un final")
	}
}

func readRecord(t *testing.T, path string) (string, string) {
	t.Helper()
	log, err := os.ReadFile(path)
	if err != nil {
		t.Fatal(err)
	}
	gcg, err := os.ReadFile(strings.TrimSuffix(path, "-log.json") + ".gcg")
	if err != nil {
		t.Fatal(err)
	}
	return string(log), string(gcg)
}
