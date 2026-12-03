package classic

import (
	"testing"
	"time"

	"lexico/engine/internal/timing"
)

func TestClocksStopWhileTheFinalPlayAwaits(t *testing.T) {
	c := newClaimGame(t)
	untilFinalPass(t, c)
	clock := timing.NewFake()
	m := startMatch(c, newClockPair(clock, 60_000, 0, 0, 0), clock, newTestListener(), false)
	t.Cleanup(m.Close)
	before := m.Clocks()
	clock.Advance(10 * time.Second)
	if after := m.Clocks(); after.Running != "" || *after != *before {
		t.Fatalf("antes %+v, después %+v", before, after)
	}
}

func TestClocksRunAgainAfterTheClaim(t *testing.T) {
	c := newClaimGame(t)
	untilFinalPass(t, c)
	clock := timing.NewFake()
	m := startMatch(c, newClockPair(clock, 60_000, 0, 0, 0), clock, newTestListener(), false)
	t.Cleanup(m.Close)
	if _, err := m.Play("reclamar"); err != nil {
		t.Fatal(err)
	}
	if !m.Game().Status().Over && m.Clocks().Running == "" {
		t.Fatal("tras anular la jugada el reloj no volvió a correr")
	}
}

func untilFinalPass(t *testing.T, c *Game) {
	t.Helper()
	for i := 0; i < 200 && !c.FinalPass(); i++ {
		if c.Status().Over {
			t.Skip("la partida terminó sin esperar el pase final")
		}
		if _, err := c.Play(nextInput(c)); err != nil {
			t.Fatal(err)
		}
	}
	if !c.FinalPass() {
		t.Fatal("nunca llegó el pase final")
	}
}
