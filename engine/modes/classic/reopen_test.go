package classic

import (
	"strings"
	"testing"
)

func TestReopenUndoesAResignation(t *testing.T) {
	for _, first := range []bool{true, false} {
		m, err := NewLocalMatch("Ana", "Beto", StarterHuman, 0, 0, true, nil)
		if err != nil {
			t.Fatal(err)
		}
		if _, err := m.Play("pasar"); err != nil {
			t.Fatal(err)
		}
		before, _ := m.Save()
		m.Resign(first)
		resigned, _ := m.Save()
		after, err := Reopen(resigned)
		if err != nil || after != strings.Replace(before, "Created with Macondo", "Poliléxico", 1) {
			t.Fatalf("%v\n%s\n%s", err, before, after)
		}
		again, err := LoadMatch(after, nil)
		if err != nil {
			t.Fatal(err)
		}
		again.Resume()
		if _, err := again.Play("pasar"); err != nil {
			t.Fatal(err)
		}
	}
}

func TestReopenRejectsAGameInPlay(t *testing.T) {
	m, err := NewLocalMatch("Ana", "Beto", StarterHuman, 0, 0, true, nil)
	if err != nil {
		t.Fatal(err)
	}
	save, _ := m.Save()
	if _, err := Reopen(save); err == nil {
		t.Fatal("reopened a game in play")
	}
}
