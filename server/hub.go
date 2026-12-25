package main

import (
	"context"
	"crypto/rand"
	"math/big"
	"net/http"
	"strconv"
	"strings"
	"sync"

	"github.com/coder/websocket"
)

const codeAlphabet = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

type room interface {
	enter(c *client)
	handle(c *client, m message)
	drop(c *client)
	decline(c *client)
	listing() (listing, bool)
	cancel(playerID, reason string)
	startBy(c *client)
	active() bool
	finished() bool
	ongoing() (liveGame, bool)
	watch(c *client) bool
	forceAdjourn() bool
	vacate(c *client)
}

type hub struct {
	mu         sync.Mutex
	store      store
	rooms      map[string]room
	opened     map[string]uint64
	nextRoom   uint64
	seats      map[string]room
	online     map[string]*client
	adjourned  map[string]adjourned
	missed     map[string]bool
	corrRooms  map[string]*classicRoom
	corrMu     sync.Mutex
	resumeAsks map[string]string
	tours      *tourBook
}

func newHub(st store) *hub {
	return &hub{store: st, rooms: map[string]room{}, opened: map[string]uint64{}, seats: map[string]room{}, online: map[string]*client{}, adjourned: map[string]adjourned{}, missed: map[string]bool{}, corrRooms: map[string]*classicRoom{}, resumeAsks: map[string]string{}, tours: newTourBook(st)}
}

func (h *hub) serve(w http.ResponseWriter, r *http.Request) {
	conn, err := websocket.Accept(w, r, &websocket.AcceptOptions{InsecureSkipVerify: true})
	if err != nil {
		return
	}
	c := newClient(conn)
	ctx := r.Context()
	go c.writeLoop(ctx)
	c.readLoop(ctx, func(m message) { h.handle(ctx, c, m) })
	if c.room != nil {
		c.room.drop(c)
	}
	if h.goOffline(c) {
		h.withdrawSeeksOf(c.player.ID, h.waitingRoomOf(c.player.ID))
		h.awayFromLive(c.player.ID)
	}
	h.changed()
}

func (h *hub) handle(ctx context.Context, c *client, m message) {
	switch {
	case m.T == "ping":
		c.send(message{T: "pong"})
	case m.T == "hello":
		h.hello(ctx, c, m)
	case c.player.ID == "":
		c.send(notice("refused", errSession.Error()))
	case m.T == "create":
		h.create(c, m, nil)
	case m.T == "challenge":
		h.challenge(c, m)
	case m.T == "join":
		h.join(c, m.Code)
	case m.T == "decline":
		h.decline(c, m.Code)
	case m.T == "cancel":
		h.cancel(c, m.Code)
	case m.T == "watch":
		h.watch(c, m.Code)
	case m.T == "resume":
		h.resume(c, m.Code)
	case m.T == "seen":
		h.markSeen(c, m.Code)
	case m.T == "adjournReply" && m.Code != "":
		h.answerAdjourn(c, m)
	case m.T == "resumeReply":
		h.answerResume(c, m)
	case m.T == "tell":
		h.tell(c, m)
	case m.T == "start" && m.Code != "":
		h.startSeek(c, m.Code)
	case c.room != nil:
		c.room.handle(c, m)
		h.changedOn(m)
	}
}

func (h *hub) changedOn(m message) {
	if m.T == "leave" || m.T == "park" {
		h.changed()
	}
}

func (h *hub) hello(ctx context.Context, c *client, m message) {
	if m.Version < minProtocol {
		c.send(notice("refused", "Actualiza Polilexico para jugar en línea."))
		return
	}
	p, err := h.store.Identify(ctx, m.Token)
	if err != nil {
		c.send(notice("refused", asUserError(err, errSession).Error()))
		return
	}
	c.player, c.version = p, m.Version
	h.goOnline(c)
	go h.loadAdjourned(p.ID)
	defer h.changed()
	c.send(message{T: "welcome", Name: p.Name, Country: p.Country})
	if h.takeMissed(p.ID) {
		c.send(notice("closed", adjournedReason))
	}
	if r := h.roomOf(p.ID); r != nil && !r.finished() {
		r.enter(c)
	}
	h.backToLive(p.ID)
	c.send(h.lobbyFor(p))
	h.tellRemovals(p.ID)
}

func (h *hub) create(c *client, m message, invitee *player) {
	duplicate := m.Mode == modeDuplicate
	if h.cannotCreate(c, duplicate) {
		c.send(notice("involved", involvedReason))
		return
	}
	if err := h.canPublish(c); err != "" {
		c.send(notice("error", err))
		return
	}
	if duplicate || !h.viewingGame(c) {
		h.leaveCurrent(c)
	}
	h.mu.Lock()
	code := h.freeCode()
	r := newRoom(h, code, c.player, m, invitee)
	h.register(code, r)
	h.mu.Unlock()
	if duplicate {
		h.seatHost(c, r, code)
	}
	h.changed()
}

func (h *hub) seatHost(c *client, r room, code string) {
	h.withdrawSeeksOf(c.player.ID, code)
	h.seat(c.player.ID, r)
	r.enter(c)
	h.announceDuplicate(c, code)
}

func (h *hub) canPublish(c *client) string {
	switch {
	case h.seekCount(c.player.ID) >= maxSeeks:
		return "Ya tienes " + strconv.Itoa(maxSeeks) + " búsquedas publicadas."
	}
	return ""
}

func (h *hub) seekCount(playerID string) int {
	n := 0
	for _, l := range h.listings() {
		if l.seek.hostID == playerID {
			n++
		}
	}
	return n
}

func (h *hub) challenge(c *client, m message) {
	target := h.findOnline(m.Name, m.Country)
	switch {
	case target == nil:
		c.send(notice("error", "Ese jugador no está conectado."))
	case target.player.ID == c.player.ID:
		c.send(notice("error", "No puedes retarte a ti mismo."))
	default:
		m.Mode = modeClassic
		h.create(c, m, &target.player)
	}
}

func (h *hub) join(c *client, code string) {
	r := h.roomByCode(code)
	if r != c.room && h.blocked(c, isDuplicate(r)) {
		c.send(notice("error", "Termina tu partida antes de entrar a otra."))
		return
	}
	if r == nil || !h.joinable(r, c) {
		c.send(notice("error", "Esa partida ya no está disponible."))
		return
	}
	if cr, ok := r.(*classicRoom); ok && cr.hasSeat(c.player.ID) {
		h.reopen(c, cr)
		return
	}
	if r != c.room {
		h.leaveCurrent(c)
	}
	h.withdrawSeeksOf(c.player.ID, code)
	r.enter(c)
	h.changed()
}

func (h *hub) reopen(c *client, r *classicRoom) {
	if c.room != room(r) {
		h.leaveCurrent(c)
	}
	r.enter(c)
	h.changed()
}

func (h *hub) joinable(r room, c *client) bool {
	l, waiting := r.listing()
	return !waiting || (l.seek.hostID != c.player.ID && h.isOnline(l.seek.hostID))
}

func (h *hub) cancel(c *client, code string) {
	if r := h.roomByCode(code); r != nil {
		r.cancel(c.player.ID, hostClosed)
	}
}

func isDuplicate(r room) bool {
	_, dup := r.(*duplicateRoom)
	return dup
}

func (h *hub) playing(c *client) bool {
	return h.busy(c.player.ID)
}

func (h *hub) involved(playerID string) bool {
	r := h.roomOf(playerID)
	return r != nil && !r.finished() && !isCorrespondence(r)
}

func (h *hub) busy(playerID string) bool {
	r := h.roomOf(playerID)
	return r != nil && r.active()
}

func (h *hub) watch(c *client, code string) {
	if h.blocked(c, false) {
		c.send(notice("error", "Termina tu partida antes de mirar otra."))
		return
	}
	h.leaveCurrent(c)
	if r := h.roomByCode(code); r == nil || !r.watch(c) {
		c.send(notice("error", "Esa partida ya no se puede ver."))
		return
	}
	h.changed()
}

func (h *hub) startSeek(c *client, code string) {
	if h.blocked(c, true) {
		c.send(notice("error", "Termina tu partida antes de empezar otra."))
		return
	}
	if r := h.roomByCode(code); r != nil {
		if c.room != r {
			h.leaveCurrent(c)
		}
		r.startBy(c)
	}
}

func (h *hub) matched(playerID, code string) {
	go h.withdrawSeeksOf(playerID, code)
}

func (h *hub) withdrawSeeksOf(playerID, except string) {
	for _, l := range h.listings() {
		if l.seek.hostID == playerID && l.seek.ID != except {
			if r := h.roomByCode(l.seek.ID); r != nil {
				r.cancel(playerID, "El anfitrión empezó otra partida.")
			}
		}
	}
}

func (h *hub) notify(playerID string, m message) {
	if c := h.clientOf(playerID); c != nil {
		c.send(m)
	}
}

func (h *hub) clientOf(playerID string) *client {
	h.mu.Lock()
	defer h.mu.Unlock()
	return h.online[playerID]
}

func (h *hub) isOnline(playerID string) bool {
	return h.clientOf(playerID) != nil
}

func (h *hub) decline(c *client, code string) {
	if r := h.roomByCode(code); r != nil {
		r.decline(c)
	}
}

func newRoom(h *hub, code string, host player, m message, invitee *player) room {
	if m.Mode == modeDuplicate {
		return newDuplicateRoom(h, code, host, m)
	}
	return newClassicRoom(h, code, host, m, invitee)
}

func (h *hub) leaveCurrent(c *client) {
	if c.room != nil {
		c.room.vacate(c)
	}
}

func (h *hub) roomByCode(code string) room {
	h.mu.Lock()
	defer h.mu.Unlock()
	return h.rooms[strings.ToUpper(strings.TrimSpace(code))]
}

func (h *hub) roomOf(playerID string) room {
	h.mu.Lock()
	defer h.mu.Unlock()
	return h.seats[playerID]
}

func (h *hub) seat(playerID string, r room) room {
	h.mu.Lock()
	prev := h.seats[playerID]
	h.seats[playerID] = r
	h.mu.Unlock()
	if prev != nil && prev != r {
		go h.settleSeat(playerID, prev, r)
	}
	return prev
}

func (h *hub) unseat(playerID string, r room) {
	h.mu.Lock()
	defer h.mu.Unlock()
	if h.seats[playerID] == r {
		delete(h.seats, playerID)
	}
}

func (h *hub) register(code string, r room) {
	h.nextRoom++
	h.rooms[code] = r
	h.opened[code] = h.nextRoom
}

func (h *hub) release(code string, r room) {
	h.mu.Lock()
	defer h.mu.Unlock()
	if h.rooms[code] == r {
		delete(h.rooms, code)
		delete(h.opened, code)
	}
	for id, seated := range h.seats {
		if seated == r {
			delete(h.seats, id)
		}
	}
	for id, kept := range h.corrRooms {
		if room(kept) == r {
			delete(h.corrRooms, id)
		}
	}
	go h.broadcastLobby()
}

func (h *hub) freeCode() string {
	for {
		if code := randomCode(); h.rooms[code] == nil {
			return code
		}
	}
}

func randomCode() string {
	var b strings.Builder
	for range 4 {
		n, _ := rand.Int(rand.Reader, big.NewInt(int64(len(codeAlphabet))))
		b.WriteByte(codeAlphabet[n.Int64()])
	}
	return b.String()
}
