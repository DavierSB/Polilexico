package duplicate

import (
	"testing"
	"time"

	"lexico/engine/internal/core"
	"lexico/engine/internal/testenv"
	"lexico/engine/internal/timing"
)

func TestSimulatedPositionsFollowTheSpec(t *testing.T) {
	testenv.Init(t)
	for range 8 {
		s, err := simulatePosition()
		if err != nil {
			t.Fatal(err)
		}
		checkPosition(t, s)
	}
}

func TestEveryRoundIndexCanBeSimulated(t *testing.T) {
	testenv.Init(t)
	for _, round := range []int{minPositionRound, maxPositionRound} {
		s := simulateUntilFound(t, round)
		if s.TurnCount() != round {
			t.Fatalf("ronda %d: %d jugadas en el tablero", round, s.TurnCount())
		}
		checkPosition(t, s)
	}
}

func TestPoliRoundsComeFromDifferentPositions(t *testing.T) {
	d := newPoliGame(t, 3)
	boards := map[string]bool{}
	for d.TurnCount() < 3 {
		mustDraw(t, d)
		if _, err := d.Confirm(masterInput(d)); err != nil {
			t.Fatal(err)
		}
		boards[d.RoundBoard(d.TurnCount()-1)] = true
	}
	if len(boards) != 3 || !d.Status().Over {
		t.Fatalf("%d tableros distintos, terminada %v", len(boards), d.Status().Over)
	}
}

func TestPoliRoundKeepsTheRankedPlays(t *testing.T) {
	d := newPoliGame(t, 1)
	mustDraw(t, d)
	top := masterInput(d)
	turn, err := d.Confirm(top)
	if err != nil || !turn.Hit {
		t.Fatalf("%+v %v", turn, err)
	}
	first := d.RoundTopAt(0, 0)
	if d.RoundTopCount(0) == 0 || first.Score != turn.MasterScore || first.Coords != turn.MasterCoords {
		t.Fatalf("%d jugadas, primera %+v, máster %+v", d.RoundTopCount(0), first, turn)
	}
	if d.Result() == nil || d.Result().RecordPath != "" {
		t.Fatalf("resultado %+v", d.Result())
	}
}

func TestPoliMatchPlaysItsRounds(t *testing.T) {
	testenv.Init(t)
	g, err := startPoli(2)
	if err != nil {
		t.Fatal(err)
	}
	clock := timing.NewFake()
	m := startMatch(g, TurnSeconds*time.Second, clock, nil, false)
	t.Cleanup(m.Close)
	for range 2 {
		mustShowRack(t, m, clock)
		clock.Advance(TurnSeconds * time.Second)
	}
	if m.Phase() != PhaseFinished || g.TurnCount() != 2 {
		t.Fatalf("fase %s, %d rondas", m.Phase(), g.TurnCount())
	}
}

func checkPosition(t *testing.T, s *Game) {
	t.Helper()
	if n := s.TurnCount(); n < 3 || n > 20 {
		t.Fatalf("%d jugadas en el tablero", n)
	}
	for i := range s.TurnCount() {
		if s.TurnAt(i).MasterTiles == "" {
			t.Fatalf("la ronda %d no colocó fichas", i+1)
		}
	}
	if tiles := len(s.g.RackFor(masterIdx).TilesOn()); tiles != fullRack || !s.Status().InTurn {
		t.Fatalf("atril %q con %d fichas", s.rack, tiles)
	}
	if core.PlayOf(s.plays[0]).Kind != core.KindPlay {
		t.Fatalf("sin colocación para %q", s.rack)
	}
}

func simulateUntilFound(t *testing.T, round int) *Game {
	t.Helper()
	for range maxSimulations {
		s, err := simulateGame(round)
		if err != nil {
			t.Fatal(err)
		}
		if s != nil {
			return s
		}
	}
	t.Fatalf("ninguna posición en la ronda %d", round)
	return nil
}

func newPoliGame(t *testing.T, rounds int) *Game {
	t.Helper()
	testenv.Init(t)
	d, err := startPoli(rounds)
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(d.stopFeed)
	return d
}
