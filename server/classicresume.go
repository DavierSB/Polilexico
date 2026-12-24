package main

import (
	"lexico/engine/modes/classic"
)

type resumable interface {
	room
	resumeWith(clients map[string]*client)
}

func newResumedRoom(h *hub, code string, a adjourned) *classicRoom {
	m := message{TimeMs: a.TimeMs, OvertimeMs: a.OvertimeMs, Void: a.Void, Untimed: a.Untimed, DeadlineMs: a.DeadlineMs}
	r := newClassicRoom(h, code, player{ID: a.PlayerA, Name: a.NameA, Country: a.CountryA}, m, nil)
	r.resumed = &a
	r.seats = append(r.seats, &seat{player: player{ID: a.PlayerB, Name: a.NameB, Country: a.CountryB}, name: a.NameB})
	return r
}

func (r *classicRoom) resumeWith(clients map[string]*client) {
	r.mu.Lock()
	defer r.mu.Unlock()
	r.start()
	if r.match == nil {
		return
	}
	for _, s := range r.seats {
		r.hub.seat(s.player.ID, r)
		r.hub.matched(s.player.ID, r.code)
		s.awayAt = r.started
	}
	for _, s := range r.seats {
		if c := clients[s.player.ID]; c != nil {
			r.attach(s, c)
		}
	}
}

func (r *classicRoom) newMatch() (*classic.Match, error) {
	if r.resumed == nil {
		return classic.NewLocalMatch(r.seats[0].name, r.seats[1].name, classic.StarterAny, r.timeMs, r.overtimeMs, !r.voidMode, listener(r.changed))
	}
	m, err := classic.LoadMatch(r.resumed.Save, listener(r.changed))
	if err != nil {
		return nil, err
	}
	m.Resume()
	if !r.untimed {
		r.hub.forgetAdjourned(r.resumed.ID)
	}
	return m, nil
}

func (h *hub) resume(c *client, id string) {
	a, ok := h.findAdjourned(id, c.player.ID)
	if !ok {
		c.send(notice("error", "Esa partida aplazada ya no está."))
		return
	}
	if a.correspondence() {
		h.openCorrespondence(c, a)
		return
	}
	rivalID, rivalName, _ := a.opponentOf(c.player.ID)
	target := h.clientOf(rivalID)
	switch {
	case target == nil && !a.Untimed:
		c.send(notice("error", "Tu rival no está conectado."))
	case h.rivalBlocked(rivalID, target, a):
		c.send(notice("error", rivalName+" está jugando otra partida."))
	case h.blocked(c, a.Mode == modeDuplicate):
		c.send(notice("error", "Termina tu partida antes de retomar otra."))
	case asksToResume(c, target, a):
		h.askResume(c, target, a)
	default:
		h.openResumed(a, c, target)
	}
}

func (h *hub) rivalBlocked(rivalID string, target *client, a adjourned) bool {
	if target == nil || target.version < multiProtocol {
		return h.busy(rivalID)
	}
	return h.blocked(target, a.Mode == modeDuplicate)
}

func asksToResume(c, target *client, a adjourned) bool {
	return a.Mode == modeClassic && target != nil && c.version >= multiProtocol && target.version >= multiProtocol
}

func (h *hub) askResume(c, target *client, a adjourned) {
	h.mu.Lock()
	h.resumeAsks[a.ID] = c.player.ID
	h.mu.Unlock()
	target.send(message{T: "resumeAsk", Code: a.ID, Name: c.player.Name, Country: c.player.Country})
}

func (h *hub) takeResumeAsk(id string) string {
	h.mu.Lock()
	defer h.mu.Unlock()
	asker := h.resumeAsks[id]
	delete(h.resumeAsks, id)
	return asker
}

func (h *hub) answerResume(c *client, m message) {
	a, ok := h.findAdjourned(m.Code, c.player.ID)
	asker := h.takeResumeAsk(m.Code)
	if !ok || asker == "" || asker == c.player.ID {
		return
	}
	from := h.clientOf(asker)
	switch {
	case from == nil:
		c.send(notice("rejected", "Tu rival ya no está conectado."))
	case !m.Accept:
		from.send(message{T: "resumeReply", Code: m.Code, Name: c.player.Name, Country: c.player.Country})
	case h.blocked(c, false) || h.blocked(from, false):
		c.send(notice("rejected", "No se pudo retomar la partida."))
	default:
		h.openResumed(a, from, c)
	}
}

func (h *hub) openResumed(a adjourned, clients ...*client) {
	present := map[string]*client{}
	for _, c := range clients {
		if c != nil {
			h.leaveCurrent(c)
			present[c.player.ID] = c
		}
	}
	h.mu.Lock()
	code := h.freeCode()
	r := newResumed(h, code, a)
	h.register(code, r)
	h.mu.Unlock()
	r.resumeWith(present)
	h.changed()
}

func newResumed(h *hub, code string, a adjourned) resumable {
	if a.Mode == modeDuplicate {
		return newResumedDuplicate(h, code, a)
	}
	return newResumedRoom(h, code, a)
}
