package main

import (
	"bytes"
	"encoding/json"
	"net/http"
	"testing"
)

func TestAdminResetsThePassword(t *testing.T) {
	t.Setenv("LEXICO_ADMIN_KEY", "clave")
	srv := newTestServer(t)
	srv.signUp(t, "Ana", "CU")
	if code := srv.adminPost(t, "clave", account{Name: "ana", Country: "CU", Password: "nueva1"}); code != 200 {
		t.Fatalf("no se cambió: %d", code)
	}
	if code := srv.post(t, "/login", account{Name: "Ana", Country: "CU", Password: "nueva1"}, nil); code != 200 {
		t.Fatalf("no entra con la nueva: %d", code)
	}
}

func TestResetNeedsTheAdminKey(t *testing.T) {
	t.Setenv("LEXICO_ADMIN_KEY", "clave")
	srv := newTestServer(t)
	srv.signUp(t, "Ana", "CU")
	if code := srv.adminPost(t, "otra", account{Name: "Ana", Country: "CU", Password: "nueva1"}); code != 403 {
		t.Fatalf("cambió sin clave: %d", code)
	}
	srv.logIn(t, "Ana", "CU")
}

func TestResetOfAMissingAccount(t *testing.T) {
	t.Setenv("LEXICO_ADMIN_KEY", "clave")
	srv := newTestServer(t)
	if code := srv.adminPost(t, "clave", account{Name: "Nadie", Country: "CU", Password: "nueva1"}); code != 400 {
		t.Fatalf("respuesta inesperada: %d", code)
	}
}

func (s *testServer) adminPost(t *testing.T, key string, a account) int {
	t.Helper()
	data, _ := json.Marshal(a)
	req, _ := http.NewRequest("POST", s.URL+"/admin/password", bytes.NewReader(data))
	req.Header.Set("X-Admin-Key", key)
	resp, err := http.DefaultClient.Do(req)
	if err != nil {
		t.Fatal(err)
	}
	resp.Body.Close()
	return resp.StatusCode
}
