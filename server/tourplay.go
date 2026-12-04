package main

import (
	"context"
	"log"
	"strconv"
	"time"

	"lexico/engine/modes/classic"
)

func (h *hub) tourGameOver(a adjourned) {
	if a.Tournament == "" {
		return
	}
	tb := h.tours
	tb.mu.Lock()
	defer tb.mu.Unlock()
	t := tb.find(a.Tournament)
	if t == nil {
		return
	}
	if g := t.game(a.ID); g != nil {
		g.ScoreA, g.ScoreB, g.Outcome, g.Reason = a.ScoreA, a.ScoreB, a.Outcome, a.Reason
	}
	h.review(t, time.Now())
	tb.save(t)
}

func (h *hub) review(t *tournament, now time.Time) {
	h.closeIfDue(t, now)
	h.crown(t)
	h.warnEnding(t, now)
	if t.active() && (now.After(t.endsAt()) || (!t.registering() && t.pending() == 0)) {
		h.finish(t, now)
	}
	h.refreshTour(t)
}

func (h *hub) closeIfDue(t *tournament, now time.Time) {
	if !t.registering() || t.Started == 0 {
		return
	}
	if len(t.Entrants) >= tourMax || now.After(t.closesAt()) || t.someoneFinished() {
		t.Closed = now.UnixMilli()
		if !t.Test {
			h.tours.ensureOpen(now)
		}
	}
}

func (h *hub) crown(t *tournament) {
	if t.Champion != "" || t.Ended != 0 {
		return
	}
	if id := t.mathChampion(); id != "" {
		t.Champion = id
		h.tellTour(t, "", "champion", t.entrant(id).Name+" es campeón de "+t.Name+".")
	}
}

func (h *hub) warnEnding(t *tournament, now time.Time) {
	if t.Warned || !t.active() || t.pending() == 0 || now.Before(t.endsAt().Add(-tourWarnBefore)) {
		return
	}
	t.Warned = true
	h.tellTour(t, "", "ending", t.Name+" termina en 24 horas.")
}

func (h *hub) finish(t *tournament, now time.Time) {
	for i := range t.Games {
		if !t.Games[i].done() {
			h.adjudicateTourGame(t, &t.Games[i])
		}
	}
	t.Ended = now.UnixMilli()
	if t.Closed == 0 {
		t.Closed = t.Ended
		if !t.Test {
			h.tours.ensureOpen(now)
		}
	}
	list := t.standings()
	if t.Champion == "" && len(list) > 0 {
		t.Champion = list[0].ID
	}
	for place, r := range list {
		h.notify(r.ID, message{T: "tourNotice", Kind: "final", Code: t.ID, Name: t.Name,
			Text: t.Name + " terminó: quedaste en el lugar " + strconv.Itoa(place+1) + "."})
	}
}

func (h *hub) adjudicateTourGame(t *tournament, g *tourGame) {
	h.closeTourRoom(g.ID, "El torneo terminó.")
	h.mu.Lock()
	a, ok := h.adjourned[g.ID]
	h.mu.Unlock()
	if !ok {
		g.Outcome, g.Reason = outcomeNone, reasonAdjudicated
		return
	}
	a.Reason, a.Outcome = reasonAdjudicated, aheadOutcome(a.ScoreA, a.ScoreB)
	g.ScoreA, g.ScoreB, g.Outcome, g.Reason = a.ScoreA, a.ScoreB, a.Outcome, a.Reason
	h.keepAdjourned(a)
	h.refreshPlayers(a)
}

func aheadOutcome(a, b int) string {
	switch {
	case a > b:
		return outcomeA
	case b > a:
		return outcomeB
	}
	return outcomeNone
}

func (h *hub) sweepTournaments(now time.Time) {
	if !h.toursReady() {
		h.loadTournaments(context.Background())
		return
	}
	tb := h.tours
	tb.mu.Lock()
	defer tb.mu.Unlock()
	for _, t := range tb.list {
		if t.Ended == 0 {
			h.review(t, now)
			tb.save(t)
		}
	}
	tb.ensureOpen(now)
}

func (h *hub) tourBotsForever() {
	for {
		time.Sleep(time.Minute)
		h.moveTourBots(time.Now())
	}
}

func (h *hub) moveTourBots(now time.Time) {
	for _, a := range h.botTurns(now) {
		h.botMove(a)
	}
}

func (h *hub) botTurns(now time.Time) []adjourned {
	h.tours.mu.Lock()
	bots := map[string]bool{}
	var ids []string
	for _, t := range h.tours.list {
		if t.Ended != 0 {
			continue
		}
		for _, e := range t.Entrants {
			bots[e.ID] = bots[e.ID] || e.Bot
		}
		for _, g := range t.Games {
			if !g.done() {
				ids = append(ids, g.ID)
			}
		}
	}
	h.tours.mu.Unlock()
	return h.dueBotGames(ids, bots, now)
}

func (h *hub) dueBotGames(ids []string, bots map[string]bool, now time.Time) []adjourned {
	h.mu.Lock()
	defer h.mu.Unlock()
	var out []adjourned
	for _, id := range ids {
		a, ok := h.adjourned[id]
		if ok && a.pending() && bots[a.toMove()] && now.Sub(a.turnStart()) > botPause {
			out = append(out, a)
		}
	}
	return out
}

var botPause = 2 * time.Minute

func (a adjourned) toMove() string {
	if a.AToMove {
		return a.PlayerA
	}
	return a.PlayerB
}

func (h *hub) botMove(a adjourned) {
	h.corrMu.Lock()
	defer h.corrMu.Unlock()
	if r := h.corrRoomOf(a.ID); r != nil {
		r.botMove(a.toMove())
		return
	}
	m, err := classic.LoadMatch(a.Save, listener(func() {}))
	if err != nil {
		log.Printf("bot de torneo %s: %v", a.ID, err)
		return
	}
	defer m.Close()
	m.Resume()
	if _, err := m.Play(bestInput(m.Game(), a.AToMove)); err != nil {
		if _, err := m.Play("pasar"); err != nil {
			log.Printf("bot de torneo %s: %v", a.ID, err)
			return
		}
	}
	a.clearStrike(a.AToMove)
	h.afterSaved(a, m, false)
}

func (r *classicRoom) botMove(playerID string) {
	r.mu.Lock()
	defer r.mu.Unlock()
	s := r.seatOf(playerID)
	if s == nil || r.match == nil || r.match.Game().Status().HumanToMove != r.first(s) {
		return
	}
	if _, err := r.match.Play(bestInput(r.match.Game(), r.first(s))); err != nil {
		if _, err := r.match.Play("pasar"); err != nil {
			return
		}
	}
	r.moved(s)
}
