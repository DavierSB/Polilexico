package main

import (
	"context"
	"encoding/json"
	"io"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
)

var bigSave = strings.Repeat(`{"Words":"ÑANDÚ","Log":"[CH]A[LL]E"}`, 500)

type savedRows struct{ rows []json.RawMessage }

func (s *savedRows) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	if r.Method == "POST" {
		body, _ := io.ReadAll(r.Body)
		s.rows = append(s.rows, body)
		return
	}
	json.NewEncoder(w).Encode(s.rows)
}

func packedStore(t *testing.T) (*supabaseStore, *savedRows) {
	db := &savedRows{}
	srv := httptest.NewServer(db)
	t.Cleanup(srv.Close)
	return newSupabaseStore(srv.URL, "x"), db
}

func TestPackedSaveComesBackIdentical(t *testing.T) {
	st, db := packedStore(t)
	st.SaveAdjourned(context.Background(), adjourned{ID: "a", Save: bigSave})
	if len(db.rows[0]) > len(bigSave)/4 || !strings.Contains(string(db.rows[0]), packedPrefix) {
		t.Fatalf("no se comprimió: %d bytes", len(db.rows[0]))
	}
	for name, read := range adjournedReads(st) {
		if rows, err := read(); err != nil || len(rows) != 1 || rows[0].Save != bigSave {
			t.Errorf("%s: %v, %d filas", name, err, len(rows))
		}
	}
}

func adjournedReads(st *supabaseStore) map[string]func() ([]adjourned, error) {
	ctx := context.Background()
	return map[string]func() ([]adjourned, error){
		"Adjourned":      func() ([]adjourned, error) { return st.Adjourned(ctx, "x") },
		"DueAdjourned":   func() ([]adjourned, error) { return st.DueAdjourned(ctx, plainDebut) },
		"Correspondence": func() ([]adjourned, error) { return st.Correspondence(ctx) },
	}
}

func TestOldPlainSaveStillReads(t *testing.T) {
	st, db := packedStore(t)
	row, _ := json.Marshal(adjourned{ID: "vieja", Save: bigSave})
	db.rows = append(db.rows, row)
	if rows, err := st.Adjourned(context.Background(), "x"); err != nil || len(rows) != 1 || rows[0].Save != bigSave {
		t.Fatalf("%v, %d filas", err, len(rows))
	}
}

func TestDamagedSaveIsLeftAlone(t *testing.T) {
	good := adjourned{ID: "buena", Save: packSave(bigSave)}
	damaged := adjourned{ID: "rota", Save: good.Save[:len(good.Save)/2]}
	if rows := unpackAll([]adjourned{damaged, good}); len(rows) != 1 || rows[0].ID != "buena" {
		t.Fatalf("%d filas", len(rows))
	}
}

func TestSmallSaveStaysPlain(t *testing.T) {
	if packSave("{}") != "{}" {
		t.Fatal("comprimió una partida mínima")
	}
}
