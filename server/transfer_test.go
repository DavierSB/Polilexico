package main

import (
	"bytes"
	"io"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"
)

var testCode = strings.Repeat("a1", 32)

func TestTransferDeliversOnce(t *testing.T) {
	srv := newTestServer(t)
	if status, _ := transferCall(t, "PUT", srv.URL+"/transfer/"+testCode, []byte("cifrado")); status != http.StatusNoContent {
		t.Fatalf("no lo guardó: %d", status)
	}
	if status, _ := transferCall(t, "PUT", srv.URL+"/transfer/"+testCode, []byte("otro")); status != http.StatusConflict {
		t.Fatalf("aceptó pisar un envío: %d", status)
	}
	if status, body := transferCall(t, "GET", srv.URL+"/transfer/"+testCode, nil); status != 200 || body != "cifrado" {
		t.Fatalf("no lo entregó: %d %q", status, body)
	}
	if status, _ := transferCall(t, "GET", srv.URL+"/transfer/"+testCode, nil); status != http.StatusNotFound {
		t.Fatalf("lo entregó dos veces: %d", status)
	}
}

func TestTransferIsReady(t *testing.T) {
	srv := newTestServer(t)
	if status, body := transferCall(t, "GET", srv.URL+"/transfer", nil); status != 200 || body != "ok" {
		t.Fatalf("%d %q", status, body)
	}
}

func TestTransferRejectsBadRequests(t *testing.T) {
	srv := newTestServer(t)
	cases := []struct {
		code string
		size int
		want int
	}{{"corto", 5, 400}, {strings.Repeat("Z", 64), 5, 400}, {testCode, 0, 400}, {testCode, maxParcelBytes + 1, 413}}
	for _, c := range cases {
		if status := leaveDirectly(srv, c.code, c.size); status != c.want {
			t.Errorf("%.8s con %d bytes: %d", c.code, c.size, status)
		}
	}
}

func TestTransferExpiresAndFreesSpace(t *testing.T) {
	p, now := newParcels(), time.Now()
	p.now = func() time.Time { return now }
	for i := range maxParcelsBytes / maxParcelBytes {
		if status := p.reserve(string(rune('a'+i)), maxParcelBytes); status != http.StatusOK {
			t.Fatalf("envío %d: %d", i, status)
		}
	}
	if status := p.reserve("lleno", 1); status != http.StatusServiceUnavailable {
		t.Fatalf("pasó del tope: %d", status)
	}
	p.fill("a", []byte("x"))
	now = now.Add(parcelTTL + time.Second)
	if p.take("a") != nil || p.bytes != 0 || len(p.items) != 0 {
		t.Fatalf("no caducó: %d bytes, %d envíos", p.bytes, len(p.items))
	}
}

func TestTransferForgetsBrokenUploads(t *testing.T) {
	p := newParcels()
	r := httptest.NewRequest("PUT", "/transfer/"+testCode, io.MultiReader(strings.NewReader("a"), brokenReader{}))
	r.SetPathValue("code", testCode)
	r.ContentLength = 10
	p.leave(httptest.NewRecorder(), r)
	if p.bytes != 0 || len(p.items) != 0 {
		t.Fatal("quedó reservado un envío cortado")
	}
}

type brokenReader struct{}

func (brokenReader) Read([]byte) (int, error) { return 0, io.ErrUnexpectedEOF }

func leaveDirectly(srv *testServer, code string, size int) int {
	r := httptest.NewRequest("PUT", "/transfer/"+code, bytes.NewReader(make([]byte, size)))
	w := httptest.NewRecorder()
	srv.Config.Handler.ServeHTTP(w, r)
	return w.Code
}

func transferCall(t *testing.T, method, url string, body []byte) (int, string) {
	r, err := http.NewRequest(method, url, bytes.NewReader(body))
	if err != nil {
		t.Fatal(err)
	}
	res, err := http.DefaultClient.Do(r)
	if err != nil {
		t.Fatal(err)
	}
	defer res.Body.Close()
	data, _ := io.ReadAll(res.Body)
	return res.StatusCode, string(data)
}
