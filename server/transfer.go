package main

import (
	"io"
	"net/http"
	"regexp"
	"sync"
	"time"
)

const (
	maxParcelBytes  = 8 << 20
	maxParcelsBytes = 64 << 20
	parcelTTL       = 10 * time.Minute
)

var parcelCode = regexp.MustCompile(`^[0-9a-f]{64}$`)

type parcel struct {
	data    []byte
	size    int64
	expires time.Time
}

type parcels struct {
	mu    sync.Mutex
	items map[string]*parcel
	bytes int64
	now   func() time.Time
}

func transferRoutes(mux *http.ServeMux) {
	p := newParcels()
	mux.HandleFunc("GET /transfer", transferReady)
	mux.HandleFunc("PUT /transfer/{code}", p.leave)
	mux.HandleFunc("GET /transfer/{code}", p.collect)
}

func newParcels() *parcels {
	return &parcels{items: map[string]*parcel{}, now: time.Now}
}

func transferReady(w http.ResponseWriter, _ *http.Request) {
	w.Write([]byte("ok"))
}

func (p *parcels) leave(w http.ResponseWriter, r *http.Request) {
	code := r.PathValue("code")
	if !parcelCode.MatchString(code) || r.ContentLength <= 0 {
		http.Error(w, "", http.StatusBadRequest)
		return
	}
	if status := p.reserve(code, r.ContentLength); status != http.StatusOK {
		http.Error(w, "", status)
		return
	}
	data, err := io.ReadAll(http.MaxBytesReader(w, r.Body, maxParcelBytes))
	if err != nil {
		p.drop(code)
		http.Error(w, "", http.StatusBadRequest)
		return
	}
	p.fill(code, data)
	w.WriteHeader(http.StatusNoContent)
}

func (p *parcels) collect(w http.ResponseWriter, r *http.Request) {
	data := p.take(r.PathValue("code"))
	if data == nil {
		http.Error(w, "", http.StatusNotFound)
		return
	}
	w.Header().Set("Content-Type", "application/octet-stream")
	w.Header().Set("Cache-Control", "no-store")
	w.Write(data)
}

func (p *parcels) reserve(code string, size int64) int {
	p.mu.Lock()
	defer p.mu.Unlock()
	p.sweep()
	switch {
	case size > maxParcelBytes:
		return http.StatusRequestEntityTooLarge
	case p.items[code] != nil:
		return http.StatusConflict
	case p.bytes+size > maxParcelsBytes:
		return http.StatusServiceUnavailable
	}
	p.items[code] = &parcel{size: size, expires: p.now().Add(parcelTTL)}
	p.bytes += size
	return http.StatusOK
}

func (p *parcels) fill(code string, data []byte) {
	p.mu.Lock()
	defer p.mu.Unlock()
	if item := p.items[code]; item != nil {
		item.data = data
	}
}

func (p *parcels) take(code string) []byte {
	p.mu.Lock()
	defer p.mu.Unlock()
	p.sweep()
	item := p.items[code]
	if item == nil || item.data == nil {
		return nil
	}
	p.remove(code)
	return item.data
}

func (p *parcels) drop(code string) {
	p.mu.Lock()
	defer p.mu.Unlock()
	p.remove(code)
}

func (p *parcels) sweep() {
	for code, item := range p.items {
		if p.now().After(item.expires) {
			p.remove(code)
		}
	}
}

func (p *parcels) remove(code string) {
	if item := p.items[code]; item != nil {
		p.bytes -= item.size
		delete(p.items, code)
	}
}
