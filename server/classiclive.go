package main

import (
	"time"

	"lexico/engine/modes/classic"
)

const kindStart, kindEnd = "start", "end"

func (r *classicRoom) hasSeat(playerID string) bool {
	r.mu.Lock()
	defer r.mu.Unlock()
	return r.match != nil && r.seatOf(playerID) != nil
}

func (r *classicRoom) liveSeats() map[string]liveSeat {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.untimed || r.match == nil || len(r.seats) < 2 {
		return nil
	}
	st, clocks := r.match.Game().Status(), r.match.Clocks()
	out := map[string]liveSeat{}
	for _, s := range r.seats {
		if !st.Over || s.unseen {
			out[s.player.ID] = r.liveSeatFor(s, st, clocks)
		}
	}
	return out
}

func (r *classicRoom) liveSeatFor(s *seat, st *classic.Status, clocks *classic.Clocks) liveSeat {
	other, first := r.rival(s), r.first(s)
	item := liveSeat{ID: r.code, Opponent: other.player.Name, Country: other.player.Country, MyTurn: !st.Over && st.HumanToMove == first}
	item.MyScore, item.RivalScore = sides(first, st.HumanScore, st.BotScore)
	if clocks != nil {
		item.MyMs, item.RivalMs = sides(first, clocks.HumanMs, clocks.BotMs)
	}
	if st.Over {
		item.Result = r.resultFor(s)
	}
	return item
}

func sides[T any](first bool, a, b T) (T, T) {
	if first {
		return a, b
	}
	return b, a
}

func (r *classicRoom) resultFor(s *seat) string {
	res := r.match.Game().Result()
	if res == nil {
		return ""
	}
	outcome := res.Outcome
	if !r.first(s) {
		outcome = map[string]string{"win": "loss", "loss": "win"}[outcome]
	}
	return outcomeResult(outcome)
}

func (r *classicRoom) parkIfLive(c *client) bool {
	r.mu.Lock()
	defer r.mu.Unlock()
	s := r.seatOf(c.player.ID)
	if r.untimed || !r.inPlay() || s == nil || s.client != c {
		return false
	}
	r.parkLive(s)
	return true
}

func (r *classicRoom) parkLive(s *seat) {
	if s.client != nil {
		s.client.room = nil
	}
	s.client, s.parked, s.awayAt = nil, true, time.Time{}
	r.hub.unseat(s.player.ID, r)
	r.sendPresence()
}

func (r *classicRoom) playerAway(playerID string) {
	r.mu.Lock()
	defer r.mu.Unlock()
	s := r.seatOf(playerID)
	if s == nil || s.client != nil || !s.parked {
		return
	}
	s.parked, s.awayAt = false, time.Now()
	r.awayChanged(s)
	r.sendPresence()
}

func (r *classicRoom) playerBack(playerID string) {
	r.mu.Lock()
	defer r.mu.Unlock()
	s := r.seatOf(playerID)
	if s == nil || s.client != nil || s.parked || !r.inPlay() {
		return
	}
	s.parked, s.awayAt = true, time.Time{}
	r.awayChanged(s)
	r.sendPresence()
}

func (r *classicRoom) answerFrom(playerID string, accept bool) {
	r.mu.Lock()
	defer r.mu.Unlock()
	if s := r.seatOf(playerID); s != nil {
		r.replyAdjourn(s, accept)
	}
}

func (r *classicRoom) deliver(s *seat, m message) {
	if s.client != nil {
		s.client.send(m)
		return
	}
	if s.parked {
		r.hub.notify(s.player.ID, m)
	}
}

func (r *classicRoom) tellParked() {
	g := r.match.Game()
	n := g.MoveCount()
	if n <= r.moves || g.Status().Over {
		r.moves = max(r.moves, n)
		return
	}
	r.moves = n
	for _, s := range r.seats {
		if s.client == nil && s.parked {
			r.hub.notify(s.player.ID, r.liveNotice(s, ""))
			go r.hub.refreshLobby(s.player.ID)
		}
	}
}

func (r *classicRoom) tellEnded() {
	for _, s := range r.seats {
		if s.client == nil && (s.parked || !s.awayAt.IsZero()) {
			s.unseen = true
			r.hub.notify(s.player.ID, r.liveNotice(s, kindEnd))
		}
	}
}

func (r *classicRoom) liveNotice(s *seat, kind string) message {
	other, g := r.rival(s), r.match.Game()
	st := g.Status()
	mine, theirs := sides(r.first(s), st.HumanScore, st.BotScore)
	m := message{T: "corrMove", Code: r.code, Live: true, Name: other.player.Name, Country: other.player.Country,
		Scores: []int{mine, theirs}, Kind: kind, First: st.HumanToMove == r.first(s)}
	switch {
	case kind == kindEnd:
		m.Reason = r.resultFor(s)
	case kind == "" && g.MoveCount() > 0:
		last := g.MoveAt(g.MoveCount() - 1)
		m.Kind, m.Word, m.Points, m.Tiles = last.Kind, firstWord(last.Words), last.Score, last.TileCount
	case kind == "":
		m.Kind = kindStart
	}
	return m
}

func (r *classicRoom) parkHost(host *seat, c *client) {
	host.parked = true
	c.send(r.liveNotice(host, kindStart))
	go r.hub.refreshLobby(host.player.ID)
}
