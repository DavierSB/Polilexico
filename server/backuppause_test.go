package main

import (
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
)

func TestBackupsArePaused(t *testing.T) {
	st := newMemoryStore()
	api := routes(newHub(st), st)
	for _, method := range []string{"GET", "PUT"} {
		w := httptest.NewRecorder()
		api.ServeHTTP(w, httptest.NewRequest(method, "/backup", strings.NewReader(`{"data":"x"}`)))
		if w.Code != http.StatusServiceUnavailable || w.Body.Len() > 200 {
			t.Errorf("%s /backup: %d, %d bytes", method, w.Code, w.Body.Len())
		}
	}
}
