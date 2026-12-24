package main

import (
	"context"
	"log"
	"net/http"

	"lexico/engine/modes/classic"
)

const deletedReason = "Cuenta borrada."

func deleteAccount(h *hub, st store, photos *photoCache) http.HandlerFunc {
	return withAccount(false, func(w http.ResponseWriter, r *http.Request, a account) {
		p, err := credentialed(r.Context(), st, a)
		if err != nil {
			reply(w)(nil, err)
			return
		}
		h.retire(r.Context(), p)
		photos.forget(p)
		reply(w)(map[string]bool{"ok": true}, st.DeleteAccount(r.Context(), p))
	})
}

func credentialed(ctx context.Context, st store, a account) (player, error) {
	s, err := st.LogIn(ctx, a)
	if err != nil {
		return player{}, err
	}
	return st.Identify(ctx, s.AccessToken)
}

func (h *hub) retire(ctx context.Context, p player) {
	h.disconnect(p.ID)
	h.withdrawEverywhere(p.ID)
	for _, a := range h.pendingOf(ctx, p.ID) {
		h.concede(a, p.ID)
	}
	recording.Wait()
}

func (h *hub) disconnect(playerID string) {
	h.mu.Lock()
	c, r := h.online[playerID], h.seats[playerID]
	h.mu.Unlock()
	if c == nil {
		return
	}
	if r != nil {
		r.handle(c, message{T: "leave"})
	}
	c.kick(deletedReason)
}

func (h *hub) withdrawEverywhere(playerID string) {
	tb := h.tours
	tb.mu.Lock()
	defer tb.mu.Unlock()
	for _, t := range tb.list {
		if t.registering() && t.Started == 0 && t.entrant(playerID) != nil {
			h.withdraw(t, playerID)
			tb.save(t)
		}
	}
}

func (h *hub) pendingOf(ctx context.Context, playerID string) []adjourned {
	list, err := h.store.Adjourned(ctx, playerID)
	if err != nil {
		log.Printf("aplazadas de %s al borrar la cuenta: %v", playerID, err)
	}
	var out []adjourned
	for _, a := range list {
		if a = h.current(a); a.pending() {
			out = append(out, a)
		}
	}
	return out
}

func (h *hub) concede(a adjourned, playerID string) {
	if a.Mode == modeDuplicate {
		h.forgetAdjourned(a.ID)
		return
	}
	h.corrMu.Lock()
	defer h.corrMu.Unlock()
	if r := h.corrRoomOf(a.ID); r != nil {
		r.concede(playerID)
		return
	}
	h.concedeSaved(a, playerID)
}

func (r *classicRoom) concede(playerID string) {
	r.mu.Lock()
	defer r.mu.Unlock()
	if s := r.seatOf(playerID); s != nil {
		r.resigned(s)
		r.leave(s)
	}
}

func (h *hub) concedeSaved(a adjourned, playerID string) {
	m, err := classic.LoadMatch(a.Save, listener(func() {}))
	if err != nil {
		log.Printf("abandonar %s al borrar la cuenta: %v", a.ID, err)
		h.forgetAdjourned(a.ID)
		return
	}
	defer m.Close()
	m.Resume()
	a.Reason = reasonResign
	m.Resign(a.PlayerA == playerID)
	h.afterSaved(a, m, false)
}
