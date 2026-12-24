package main

import (
	"sync"
	"time"

	"lexico/engine/modes/classic"
)

const (
	waitingTTL  = 30 * time.Minute
	finishedTTL = 10 * time.Minute
)

type classicRoom struct {
	mu          sync.Mutex
	hub         *hub
	code        string
	timeMs      int64
	overtimeMs  int64
	seats       []*seat
	match       *classic.Match
	started     time.Time
	recorded    bool
	timer       *time.Timer
	invitee     string
	inviteeTo   string
	voidMode    bool
	untimed     bool
	watchers    spectators
	hostID      string
	asker       *seat
	askTimer    *time.Timer
	vacantTimer *time.Timer
	resumed     *adjourned
	final       finalPass
	deadlineMs  int64
	corr        *adjourned
	moves       int
}

type listener func()

func (l listener) OnChange() { go l() }

func newClassicRoom(h *hub, code string, host player, m message, invitee *player) *classicRoom {
	r := &classicRoom{hub: h, code: code, timeMs: clamp(m.TimeMs, 60_000, 90*60_000, 25*60_000),
		overtimeMs: clamp(m.OvertimeMs, 0, 30*60_000, 10*60_000), seats: []*seat{{player: host, name: host.Name}},
		voidMode: m.Void, untimed: m.Untimed, hostID: host.ID}
	if invitee != nil {
		r.invitee, r.inviteeTo = invitee.ID, invitee.Name
	}
	if r.untimed {
		r.timeMs, r.overtimeMs, r.deadlineMs = 0, 0, clampDeadline(m.DeadlineMs)
	}
	r.expireIn(waitingTTL)
	return r
}

func (r *classicRoom) enter(c *client) {
	r.mu.Lock()
	defer r.mu.Unlock()
	s := r.seatOf(c.player.ID)
	if s == nil {
		if s = r.admit(c); s == nil {
			return
		}
	}
	r.attach(s, c)
}

func (r *classicRoom) handle(c *client, m message) {
	r.mu.Lock()
	defer r.mu.Unlock()
	s := r.seatOf(c.player.ID)
	if s == nil || s.client != c {
		if m.T == "leave" && r.watchers.remove(c) {
			r.watchers.countFor(r.seats)
		}
		return
	}
	switch m.T {
	case "move":
		r.play(s, m.Input)
	case "chat":
		relayChat(s, r.seats, m.Text)
	case "leave":
		r.resigned(s)
		r.leave(s)
	case "park":
		r.park(s)
	case "adjourn":
		r.adjourn(s)
	case "adjournReply":
		r.replyAdjourn(s, m.Accept)
	}
}

func (r *classicRoom) drop(c *client) {
	r.mu.Lock()
	defer r.mu.Unlock()
	if s := r.seatOf(c.player.ID); s != nil && s.client == c {
		s.client, s.awayAt = nil, time.Now()
		r.awayChanged(s)
		r.sendPresence()
		if r.nobodyLeft() {
			r.watchers.dismiss(playersGone)
		}
		return
	}
	if r.watchers.remove(c) {
		r.watchers.countFor(r.seats)
	}
}

func (r *classicRoom) ongoing() (liveGame, bool) {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.untimed || r.match == nil || r.match.Game().Status().Over || r.nobodyLeft() {
		return liveGame{}, false
	}
	names, countries := seatNames(r.seats)
	st := r.match.Game().Status()
	return liveGame{ID: r.code, Mode: modeClassic, Players: names, Countries: countries, Watchers: len(r.watchers.list),
		Scores: []int{st.HumanScore, st.BotScore}, Bag: st.BagCount}, true
}

func (r *classicRoom) watch(c *client) bool {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.untimed || r.match == nil || r.match.Game().Status().Over || r.nobodyLeft() {
		return false
	}
	r.watchers.add(c, r)
	r.watchers.countFor(r.seats)
	c.send(r.watcherMessage(c))
	r.sendSpectatorState()
	return true
}

func (r *classicRoom) watcherMessage(c *client) message {
	m := r.roomMessage(r.seats[0])
	m.Name, m.First, m.Watching = c.player.Name, true, true
	return m
}

func (r *classicRoom) sendSpectatorState() {
	if view, err := r.match.SpectatorView(); err == nil {
		r.watchers.send(message{T: "state", Save: view, First: true})
	}
}

func (r *classicRoom) decline(c *client) {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.match == nil && c.player.ID == r.invitee {
		r.hub.notify(r.seats[0].player.ID, notice("closed", c.player.Name+" rechazó el reto."))
		r.closeAll("")
	}
}

func (r *classicRoom) cancel(playerID, reason string) {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.match == nil && r.seats[0].player.ID == playerID {
		r.closeAll(reason)
	}
}

func (r *classicRoom) startBy(*client) {}

func (r *classicRoom) active() bool {
	r.mu.Lock()
	defer r.mu.Unlock()
	return !r.untimed && r.match != nil && !r.match.Game().Status().Over
}

func (r *classicRoom) finished() bool {
	r.mu.Lock()
	defer r.mu.Unlock()
	return r.match != nil && r.match.Game().Status().Over
}

func (r *classicRoom) listing() (listing, bool) {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.match != nil || len(r.seats) == 2 {
		return listing{}, false
	}
	host := r.seats[0]
	return listing{seek: seek{ID: r.code, Mode: modeClassic, Host: host.name, Country: host.player.Country, TimeMs: r.timeMs,
		OvertimeMs: r.overtimeMs, Void: r.voidMode, Untimed: r.untimed, DeadlineMs: r.deadlineMs, Players: len(r.seats), To: r.inviteeTo, hostID: host.player.ID},
		invitee: r.invitee}, true
}

func (r *classicRoom) admit(c *client) *seat {
	switch {
	case len(r.seats) == 2:
		c.send(notice("error", "Esa partida ya empezó."))
		return nil
	case r.invitee != "" && c.player.ID != r.invitee:
		c.send(notice("error", "Ese reto es para otro jugador."))
		return nil
	}
	s := &seat{player: c.player, name: displayName(c.player, []string{r.seats[0].name})}
	r.seats = append(r.seats, s)
	r.hub.seat(c.player.ID, r)
	r.start()
	if r.match != nil {
		r.seatHost()
	}
	return s
}

func (r *classicRoom) seatHost() {
	host := r.seatOf(r.hostID)
	r.hub.matched(host.player.ID, r.code)
	c := r.hub.clientOf(host.player.ID)
	if c != nil && c.version >= multiProtocol && c.room != room(r) && r.hub.viewingGame(c) {
		r.parkHost(host, c)
		return
	}
	prev := r.hub.seat(host.player.ID, r)
	if c == nil || (c.room != nil && c.room == prev && prev != r) {
		return
	}
	if c.room != nil && c.room != r {
		r.hub.leaveCurrent(c)
	}
	r.attach(host, c)
}

func (r *classicRoom) attach(s *seat, c *client) {
	if s.client != nil && s.client != c {
		s.client.send(notice("closed", "Entraste desde otro dispositivo."))
		s.client.room = nil
	}
	s.client, c.room = c, r
	s.awayAt, s.parked, s.unseen = time.Time{}, false, false
	if r.match != nil {
		r.hub.seat(s.player.ID, r)
	}
	c.send(r.roomMessage(s))
	r.keepClaimsFor(c)
	if r.match != nil {
		r.watchFinalPass()
		r.sendState(s)
		r.awayChanged(s)
	}
	r.sendPresence()
	s.send(message{T: "watchers", Watchers: len(r.watchers.list)})
}

func (r *classicRoom) start() {
	m, err := r.newMatch()
	if err != nil {
		r.closeAll("No se pudo empezar la partida.")
		return
	}
	r.match, r.started, r.moves = m, time.Now(), m.Game().MoveCount()
	r.timer.Stop()
	m.SetClaims(r.claimsAllowed())
	r.identify(m)
	if r.untimed {
		r.openRecord()
	}
}

func (r *classicRoom) identify(m *classic.Match) {
	for _, s := range r.seats {
		m.SetIdentity(r.first(s), s.player.Country, s.player.ID)
	}
}

func (r *classicRoom) claimsAllowed() bool {
	if r.voidMode {
		return false
	}
	for _, s := range r.seats {
		c := r.hub.clientOf(s.player.ID)
		if c == nil && r.untimed {
			continue
		}
		if c == nil || c.version < claimProtocol {
			return false
		}
	}
	return true
}

func (r *classicRoom) keepClaimsFor(c *client) {
	if r.match != nil && c.version < claimProtocol {
		r.match.SetClaims(false)
	}
}

func (r *classicRoom) changed() {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.match == nil {
		return
	}
	r.watchFinalPass()
	for _, s := range r.seats {
		r.sendState(s)
	}
	r.sendSpectatorState()
	if !r.untimed {
		r.tellParked()
	}
	if r.match.Game().Status().Over {
		r.finish()
	}
}

func (r *classicRoom) play(s *seat, input string) {
	if r.match == nil {
		return
	}
	status := r.match.Game().Status()
	if status.Over {
		return
	}
	if status.HumanToMove != r.first(s) {
		s.send(notice("rejected", "No es tu turno."))
		return
	}
	if _, err := r.match.Play(input); err != nil {
		s.send(notice("rejected", err.Error()))
		return
	}
	r.moved(s)
}

func (r *classicRoom) leave(s *seat) {
	if r.match != nil {
		r.match.Resign(r.first(s))
	}
	if s.client != nil {
		s.client.room = nil
	}
	s.client = nil
	r.hub.unseat(s.player.ID, r)
	switch {
	case r.match == nil:
		r.closeAll(hostClosed)
	case r.nobodyLeft():
		r.closeAll("")
	default:
		r.sendPresence()
	}
}

func (r *classicRoom) finish() {
	if r.recorded {
		return
	}
	r.recorded = true
	record(r.hub.store, classicResult(r))
	r.closeRecord()
	if !r.untimed {
		r.tellEnded()
	}
	r.expireIn(finishedTTL)
	r.hub.changed()
}

func (r *classicRoom) expireIn(d time.Duration) {
	if r.timer != nil {
		r.timer.Stop()
	}
	r.timer = time.AfterFunc(d, func() {
		r.mu.Lock()
		defer r.mu.Unlock()
		r.closeAll("La sala se cerró.")
	})
}

func (r *classicRoom) closeAll(reason string) {
	stopTimer(r.askTimer)
	stopTimer(r.vacantTimer)
	r.stopFinalPass()
	for _, s := range r.seats {
		if reason != "" {
			s.send(notice("closed", reason))
		}
		if s.client != nil {
			s.client.room = nil
		}
		s.client = nil
	}
	r.watchers.dismiss(reason)
	r.hub.release(r.code, r)
	if r.match != nil {
		r.match.Close()
	}
}

func (r *classicRoom) sendState(s *seat) {
	view, err := r.match.ViewFor(r.first(s))
	if err == nil {
		s.send(message{T: "state", Save: view, First: r.first(s), FinalMs: r.finalMsFor(s)})
	}
}

func (r *classicRoom) sendPresence() {
	if len(r.seats) < 2 {
		return
	}
	r.seats[0].send(r.presenceOf(r.seats[1]))
	r.seats[1].send(r.presenceOf(r.seats[0]))
}

func (r *classicRoom) presenceOf(s *seat) message {
	return message{T: "rival", Online: s.online(), Elsewhere: s.parked, AwayMs: r.awayMs(s)}
}

func (r *classicRoom) roomMessage(s *seat) message {
	names := make([]string, len(r.seats))
	for i, seated := range r.seats {
		names[i] = seated.name
	}
	return message{T: "room", Mode: modeClassic, Code: r.code, Name: s.name, Host: r.seats[0].name, Players: names,
		First: r.first(s), TimeMs: r.timeMs, OvertimeMs: r.overtimeMs, Void: r.voidMode, Untimed: r.untimed, DeadlineMs: r.deadlineMs}
}

func (r *classicRoom) seatOf(playerID string) *seat {
	for _, s := range r.seats {
		if s.player.ID == playerID {
			return s
		}
	}
	return nil
}

func (r *classicRoom) first(s *seat) bool {
	return s == r.seats[0]
}

func (r *classicRoom) nobodyLeft() bool {
	return nobodyOnline(r.seats)
}

func clamp(v, low, high, fallback int64) int64 {
	if v == 0 {
		return fallback
	}
	return min(max(v, low), high)
}
