package duplicate

import "testing"

func TestReloadEveryRoundUntilTheEnd(t *testing.T) {
	for k := 0; k < 8; k++ {
		d := newTestGame(t)
		for i := 0; i < 60; i++ {
			d = mustReload(t, d)
			if d.Status().Over {
				break
			}
			draw := mustDraw(t, d)
			if draw.GameOver {
				break
			}
			if _, err := d.Confirm(masterInput(d)); err != nil {
				t.Fatalf("game %d turn %d bag %d: %v", k, i, d.g.Bag().TilesRemaining(), err)
			}
		}
	}
}
