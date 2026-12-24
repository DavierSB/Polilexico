package main

import (
	"log"
	"time"
)

func (r *classicRoom) openRecord() {
	if r.resumed != nil {
		r.reopenRecord(*r.resumed)
		return
	}
	save, err := r.match.Save()
	if err != nil {
		log.Printf("abrir correspondencia %s: %v", r.code, err)
		return
	}
	a := r.adjournedAs(save)
	a.DeadlineMs, a.TurnAt = r.deadlineMs, nowText()
	a.refresh(r.match, save)
	r.corr = &a
	r.hub.trackCorrespondence(a.ID, r)
	r.hub.keepAdjourned(a)
}

func (r *classicRoom) reopenRecord(a adjourned) {
	a.DeadlineMs = clampDeadline(a.DeadlineMs)
	if a.TurnAt == "" {
		a.TurnAt = nowText()
	}
	r.corr, r.started = &a, a.createdAt()
}

func (r *classicRoom) join(c *client) {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.match == nil {
		r.start()
	}
	s := r.seatOf(c.player.ID)
	if r.match == nil || s == nil {
		return
	}
	r.hub.seat(c.player.ID, r)
	r.attach(s, c)
}

func (r *classicRoom) moved(s *seat) {
	if r.corr == nil {
		return
	}
	r.corr.clearStrike(r.first(s))
	r.advance(false)
}

func (r *classicRoom) advance(timeout bool) {
	if r.match.Game().Status().Over {
		return
	}
	save, err := r.match.Save()
	if err != nil {
		log.Printf("guardar correspondencia %s: %v", r.code, err)
		return
	}
	r.corr.refresh(r.match, save)
	r.corr.TurnAt = nowText()
	r.hub.storeRecord(*r.corr)
	r.tellAbsent(timeout)
	go r.hub.refreshPlayers(*r.corr)
}

func (r *classicRoom) tellAbsent(timeout bool) {
	if waiting := r.seatToMove(); !waiting.online() {
		r.hub.notify(waiting.player.ID, moveNotice(*r.corr, waiting.player.ID, r.match.Game(), timeout))
	}
}

func (r *classicRoom) expire() {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.corr == nil || !r.inPlay() || time.Now().Before(r.corr.dueAt()) {
		return
	}
	s := r.seatToMove()
	if r.corr.strike(r.first(s)) >= maxStrikes {
		r.corr.Reason = reasonTimeout
		r.match.Forfeit(r.first(s))
		return
	}
	if _, err := r.match.Play("pasar"); err != nil {
		log.Printf("pasar por plazo %s: %v", r.code, err)
		return
	}
	r.advance(true)
}

func (r *classicRoom) resigned(s *seat) {
	if r.corr == nil {
		return
	}
	r.corr.Reason = reasonResign
	r.corr.see(r.first(s))
}

func (r *classicRoom) closeRecord() {
	res := r.match.Game().Result()
	if r.corr == nil || res == nil {
		return
	}
	a := *r.corr
	r.corr = nil
	if save, err := r.match.Save(); err == nil {
		a.refresh(r.match, save)
	}
	a.settle(res)
	go r.hub.tourGameOver(a)
	a.SeenA, a.SeenB = a.SeenA || r.seats[0].online(), a.SeenB || r.seats[1].online()
	if a.SeenA && a.SeenB {
		r.hub.forgetAdjourned(a.ID)
		return
	}
	r.hub.keepAdjourned(a)
}

func (r *classicRoom) park(s *seat) {
	if r.corr == nil && !r.untimed && r.inPlay() {
		r.parkLive(s)
		return
	}
	if r.corr == nil {
		r.leave(s)
		return
	}
	if s.client != nil {
		s.client.room = nil
	}
	s.client = nil
	r.hub.unseat(s.player.ID, r)
	if r.nobodyLeft() {
		r.closeAll("")
		return
	}
	r.sendPresence()
}

func (r *classicRoom) parkIfCorrespondence(c *client) bool {
	r.mu.Lock()
	defer r.mu.Unlock()
	s := r.seatOf(c.player.ID)
	if r.corr == nil || s == nil || s.client != c {
		return false
	}
	r.park(s)
	return true
}

func (r *classicRoom) vacate(c *client) {
	if !r.parkIfCorrespondence(c) && !r.parkIfLive(c) {
		r.handle(c, message{T: "leave"})
	}
}

func (r *duplicateRoom) vacate(c *client) {
	r.handle(c, message{T: "leave"})
}

func (r *classicRoom) adjournCorrespondence(s *seat) {
	s.send(notice("closed", adjournedReason))
	r.park(s)
}

func (r *classicRoom) awayInCorrespondence(s *seat) {
	if s.online() {
		stopTimer(r.vacantTimer)
		return
	}
	if r.nobodyLeft() {
		stopTimer(r.vacantTimer)
		r.vacantTimer = time.AfterFunc(corrGrace, r.closeVacant)
	}
}

func (r *classicRoom) closeVacant() {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.corr != nil && r.nobodyLeft() {
		r.closeAll("")
	}
}
