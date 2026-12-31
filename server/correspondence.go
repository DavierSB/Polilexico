package main

import (
	"context"
	"log"
	"strings"
	"time"

	"lexico/engine/modes/classic"
)

const (
	defaultDeadline = 24 * time.Hour
	minDeadline     = 12 * time.Hour
	maxDeadline     = 7 * 24 * time.Hour
	maxStrikes      = 2
	reasonEnd       = "end"
	reasonTimeout   = "timeout"
	reasonResign    = "resign"
	kindTimeout     = "timeout"
)

var corrGrace = time.Minute

type corresponding struct {
	DeadlineMs int64  `json:"deadlineMs,omitempty"`
	DueAt      int64  `json:"dueAt,omitempty"`
	MyTurn     bool   `json:"myTurn,omitempty"`
	MyScore    int    `json:"myScore,omitempty"`
	RivalScore int    `json:"rivalScore,omitempty"`
	Warned     bool   `json:"warned,omitempty"`
	Fresh      bool   `json:"fresh,omitempty"`
	Reason     string `json:"reason,omitempty"`
}

func isCorrespondence(r room) bool {
	cr, ok := r.(*classicRoom)
	return ok && cr.untimed
}

func clampDeadline(ms int64) int64 {
	if ms <= 0 {
		return defaultDeadline.Milliseconds()
	}
	return min(max(ms, minDeadline.Milliseconds()), maxDeadline.Milliseconds())
}

func nowText() string {
	return time.Now().UTC().Format(time.RFC3339)
}

func (a adjourned) correspondence() bool {
	return a.Untimed && a.Mode != modeDuplicate
}

func (a adjourned) deadline() time.Duration {
	return time.Duration(clampDeadline(a.DeadlineMs)) * time.Millisecond
}

func (a adjourned) turnStart() time.Time {
	at, err := time.Parse(time.RFC3339, a.TurnAt)
	if err != nil {
		return a.createdAt()
	}
	return at
}

func (a adjourned) dueAt() time.Time {
	return a.turnStart().Add(a.deadline())
}

func (a adjourned) viewFor(playerID string) corresponding {
	mine := a.PlayerA == playerID
	v := corresponding{DeadlineMs: a.deadline().Milliseconds(), DueAt: a.dueAt().UnixMilli(), MyTurn: a.AToMove == mine,
		Fresh: a.Moves == 0, Reason: a.Reason, MyScore: a.ScoreA, RivalScore: a.ScoreB}
	strikes := a.StrikesA
	if !mine {
		v.MyScore, v.RivalScore, strikes = a.ScoreB, a.ScoreA, a.StrikesB
	}
	v.Warned = v.MyTurn && strikes > 0
	return v
}

func (a *adjourned) refresh(m *classic.Match, save string) {
	st := m.Game().Status()
	a.Save, a.ScoreA, a.ScoreB, a.AToMove, a.Moves = save, st.HumanScore, st.BotScore, st.HumanToMove, m.Game().MoveCount()
}

func (a *adjourned) strike(first bool) int {
	if first {
		a.StrikesA++
		return a.StrikesA
	}
	a.StrikesB++
	return a.StrikesB
}

func (a *adjourned) clearStrike(first bool) {
	if first {
		a.StrikesA = 0
		return
	}
	a.StrikesB = 0
}

func (a *adjourned) see(first bool) {
	if first {
		a.SeenA = true
		return
	}
	a.SeenB = true
}

func (a *adjourned) settle(res *classic.Result) {
	a.Outcome = outcomeOf(res)
	if a.Reason == "" {
		a.Reason = reasonEnd
	}
}

func outcomeOf(res *classic.Result) string {
	switch res.Outcome {
	case "win":
		return outcomeA
	case "loss":
		return outcomeB
	}
	return outcomeNone
}

func moveNotice(a adjourned, recipient string, g *classic.Game, timeout bool) message {
	_, name, country := a.opponentOf(recipient)
	v := a.viewFor(recipient)
	m := message{T: "corrMove", Code: a.ID, Name: name, Country: country, Scores: []int{v.MyScore, v.RivalScore}, DueAt: v.DueAt}
	if timeout {
		m.Kind = kindTimeout
		return m
	}
	if last := g.MoveAt(g.MoveCount() - 1); last != nil {
		m.Kind, m.Word, m.Points, m.Tiles = last.Kind, firstWord(last.Words), last.Score, last.TileCount
	}
	return m
}

func firstWord(words string) string {
	if fields := strings.Fields(words); len(fields) > 0 {
		return fields[0]
	}
	return ""
}

func (h *hub) storeRecord(a adjourned) {
	if a.CreatedAt == "" {
		a.CreatedAt = nowText()
	}
	h.mu.Lock()
	h.adjourned[a.ID] = a
	h.mu.Unlock()
	go h.persist(a)
}

func (h *hub) refreshPlayers(a adjourned) {
	for _, id := range []string{a.PlayerA, a.PlayerB} {
		if c := h.clientOf(id); c != nil {
			c.send(h.lobbyFor(c.player))
		}
	}
}

func (h *hub) trackCorrespondence(id string, r *classicRoom) {
	h.mu.Lock()
	defer h.mu.Unlock()
	h.corrRooms[id] = r
}

func (h *hub) corrRoomOf(id string) *classicRoom {
	h.mu.Lock()
	defer h.mu.Unlock()
	return h.corrRooms[id]
}

func (h *hub) openCorrespondence(c *client, a adjourned) {
	if h.blocked(c, false) {
		c.send(notice("involved", involvedReason))
		return
	}
	r := h.corrRoomFor(a)
	if c.room != room(r) {
		h.leaveCurrent(c)
	}
	r.join(c)
	h.changed()
}

func (h *hub) corrRoomFor(a adjourned) *classicRoom {
	h.corrMu.Lock()
	defer h.corrMu.Unlock()
	if r := h.corrRoomOf(a.ID); r != nil {
		return r
	}
	a = h.current(a)
	h.mu.Lock()
	defer h.mu.Unlock()
	code := h.freeCode()
	r := newResumedRoom(h, code, a)
	h.register(code, r)
	h.corrRooms[a.ID] = r
	return r
}

func (h *hub) sweepCorrespondence(ctx context.Context, now time.Time) {
	list, err := h.store.Correspondence(ctx)
	if err != nil {
		log.Printf("partidas por correspondencia: %v", err)
		return
	}
	for _, a := range list {
		h.check(h.current(a), now)
	}
}

func (h *hub) check(a adjourned, now time.Time) {
	switch {
	case !a.pending() || !a.correspondence():
	case a.TurnAt == "":
		h.upgrade(a)
	case a.overdue(now):
		h.expire(a, now)
	}
}

func (h *hub) upgrade(a adjourned) {
	m, err := classic.LoadMatch(a.Save, listener(func() {}))
	if err != nil {
		log.Printf("actualizar %s: %v", a.ID, err)
		return
	}
	defer m.Close()
	a.refresh(m, a.Save)
	a.DeadlineMs, a.TurnAt = clampDeadline(a.DeadlineMs), nowText()
	h.storeRecord(a)
}

func (h *hub) expire(a adjourned, now time.Time) {
	h.corrMu.Lock()
	defer h.corrMu.Unlock()
	if r := h.corrRoomOf(a.ID); r != nil {
		r.expire()
		return
	}
	if a = h.current(a); a.overdue(now) {
		h.expireSaved(a)
	}
}

func (h *hub) expireSaved(a adjourned) {
	m, err := classic.LoadMatch(a.Save, listener(func() {}))
	if err != nil {
		log.Printf("vencer %s: %v", a.ID, err)
		return
	}
	defer m.Close()
	m.Resume()
	first := a.AToMove
	if a.strike(first) >= maxStrikes {
		a.Reason = reasonTimeout
		m.Forfeit(first)
	} else if _, err := m.Play("pasar"); err != nil {
		log.Printf("pasar por plazo %s: %v", a.ID, err)
		return
	}
	h.afterSaved(a, m, true)
}

func (h *hub) afterSaved(a adjourned, m *classic.Match, timeout bool) {
	save, err := m.Save()
	if err != nil {
		log.Printf("guardar %s: %v", a.ID, err)
		return
	}
	a.refresh(m, save)
	if res := m.Game().Result(); res != nil {
		h.closeSaved(a, m, res)
		return
	}
	a.TurnAt = nowText()
	h.storeRecord(a)
	h.tellWaiting(a, m.Game(), timeout)
	h.refreshPlayers(a)
}

func (h *hub) closeSaved(a adjourned, m *classic.Match, res *classic.Result) {
	a.settle(res)
	record(h.store, classicResult(settledRoom(a, m)))
	h.keepAdjourned(a)
	go h.tourGameOver(a)
}

func (h *hub) tellWaiting(a adjourned, g *classic.Game, timeout bool) {
	waiting := a.PlayerB
	if a.AToMove {
		waiting = a.PlayerA
	}
	h.notify(waiting, moveNotice(a, waiting, g, timeout))
}
