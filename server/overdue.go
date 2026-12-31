package main

import "time"

const expireEvery = 10 * time.Second

func (h *hub) expireForever() {
	for {
		time.Sleep(expireEvery)
		h.expireOverdue(time.Now())
	}
}

func (h *hub) expireOverdue(now time.Time) {
	for _, a := range h.overdueGames(now) {
		h.expire(a, now)
	}
}

func (h *hub) overdueGames(now time.Time) []adjourned {
	h.mu.Lock()
	defer h.mu.Unlock()
	var out []adjourned
	for _, a := range h.adjourned {
		if a.overdue(now) {
			out = append(out, a)
		}
	}
	return out
}

func (a adjourned) overdue(now time.Time) bool {
	return a.pending() && a.correspondence() && a.TurnAt != "" && now.After(a.dueAt())
}
