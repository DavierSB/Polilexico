package main

import (
	"sort"
	"strings"
)

const maxSeeks = 6

type seek struct {
	ID         string `json:"id"`
	To         string `json:"to,omitempty"`
	Mode       string `json:"mode"`
	Host       string `json:"host"`
	Country    string `json:"country"`
	TimeMs     int64  `json:"timeMs,omitempty"`
	OvertimeMs int64  `json:"overtimeMs,omitempty"`
	TurnMs     int64  `json:"turnMs,omitempty"`
	Rounds     int    `json:"rounds,omitempty"`
	Live       bool   `json:"live,omitempty"`
	Void       bool   `json:"void,omitempty"`
	Untimed    bool   `json:"untimed,omitempty"`
	DeadlineMs int64  `json:"deadlineMs,omitempty"`
	Players    int    `json:"players"`
	Mine       bool   `json:"mine,omitempty"`
	hostID     string
}

type listing struct {
	seek    seek
	invitee string
}

type liveGame struct {
	ID         string   `json:"id"`
	Mode       string   `json:"mode"`
	Players    []string `json:"players"`
	Countries  []string `json:"countries"`
	Watchers   int      `json:"watchers,omitempty"`
	Scores     []int    `json:"scores,omitempty"`
	Bag        int      `json:"bag"`
	Round      int      `json:"round,omitempty"`
	Leader     string   `json:"leader,omitempty"`
	Efficiency int      `json:"efficiency,omitempty"`
	Tied       int      `json:"tied,omitempty"`
}

type person struct {
	Name    string `json:"name"`
	Country string `json:"country"`
	Playing bool   `json:"playing,omitempty"`
}

func (h *hub) goOnline(c *client) {
	h.mu.Lock()
	defer h.mu.Unlock()
	if old := h.online[c.player.ID]; old != nil && old != c {
		old.kick("Entraste desde otro dispositivo.")
	}
	h.online[c.player.ID] = c
}

func (h *hub) onlineCount() int {
	h.mu.Lock()
	defer h.mu.Unlock()
	return len(h.online)
}

func (h *hub) goOffline(c *client) bool {
	h.mu.Lock()
	defer h.mu.Unlock()
	if c.player.ID == "" || h.online[c.player.ID] != c {
		return false
	}
	delete(h.online, c.player.ID)
	return true
}

func (h *hub) findOnline(name, country string) *client {
	h.mu.Lock()
	defer h.mu.Unlock()
	for _, c := range h.online {
		if nameKey(c.player.Name) == nameKey(strings.TrimSpace(name)) && c.player.Country == country {
			return c
		}
	}
	return nil
}

func (h *hub) changed() {
	go h.broadcastLobby()
}

func (h *hub) broadcastLobby() {
	live := h.liveSeats()
	listings, people, games := h.visibleListings(), h.people(live), h.liveGames()
	for _, c := range h.onlineClients() {
		c.send(h.lobbyWith(c.player, lobbyMessage(listings, people, c.player), games, live))
	}
}

func (h *hub) lobbyFor(p player) message {
	live := h.liveSeats()
	return h.lobbyWith(p, lobbyMessage(h.visibleListings(), h.people(live), p), h.liveGames(), live)
}

func (h *hub) lobbyWith(p player, m message, games []liveGame, live map[string][]liveSeat) message {
	m.Games, m.Adjourned, m.LiveSeats = games, h.adjournedItems(p.ID), live[p.ID]
	return m
}

func (h *hub) liveGames() []liveGame {
	h.mu.Lock()
	codes := make([]string, 0, len(h.rooms))
	for code := range h.rooms {
		codes = append(codes, code)
	}
	sort.Slice(codes, func(i, j int) bool { return h.opened[codes[i]] < h.opened[codes[j]] })
	rooms := make([]room, len(codes))
	for i, code := range codes {
		rooms[i] = h.rooms[code]
	}
	h.mu.Unlock()
	games := []liveGame{}
	for _, r := range rooms {
		if g, ok := r.ongoing(); ok {
			games = append(games, g)
		}
	}
	sort.Slice(games, func(i, j int) bool { return games[i].ID < games[j].ID })
	return games
}

func (h *hub) visibleListings() []listing {
	var out []listing
	for _, l := range h.listings() {
		if h.isOnline(l.seek.hostID) {
			out = append(out, l)
		}
	}
	return out
}

func (h *hub) people(live map[string][]liveSeat) []person {
	h.mu.Lock()
	defer h.mu.Unlock()
	out := make([]person, 0, len(h.online))
	for id, c := range h.online {
		playing := pending(live[id]) || (h.seats[id] != nil && !isCorrespondence(h.seats[id]))
		out = append(out, person{Name: c.player.Name, Country: c.player.Country, Playing: playing})
	}
	sort.Slice(out, func(i, j int) bool { return nameKey(out[i].Name) < nameKey(out[j].Name) })
	return out
}

func (h *hub) listings() []listing {
	h.mu.Lock()
	codes := make([]string, 0, len(h.rooms))
	for code := range h.rooms {
		codes = append(codes, code)
	}
	sort.Slice(codes, func(i, j int) bool { return h.opened[codes[i]] < h.opened[codes[j]] })
	rooms := make([]room, len(codes))
	for i, code := range codes {
		rooms[i] = h.rooms[code]
	}
	h.mu.Unlock()
	var out []listing
	for _, r := range rooms {
		if l, ok := r.listing(); ok {
			out = append(out, l)
		}
	}
	return out
}

func (h *hub) onlineClients() []*client {
	h.mu.Lock()
	defer h.mu.Unlock()
	out := make([]*client, 0, len(h.online))
	for _, c := range h.online {
		out = append(out, c)
	}
	return out
}

func lobbyMessage(listings []listing, people []person, p player) message {
	m := message{T: "lobby", Seeks: []seek{}, Invites: []seek{}, People: others(people, p)}
	for _, l := range listings {
		s := l.seek
		s.Mine = s.hostID == p.ID
		switch {
		case l.invitee == "" || s.Mine:
			m.Seeks = append(m.Seeks, s)
		case l.invitee == p.ID:
			m.Invites = append(m.Invites, s)
		}
	}
	return m
}

func others(people []person, p player) []person {
	out := []person{}
	for _, someone := range people {
		if someone.Name != p.Name || someone.Country != p.Country {
			out = append(out, someone)
		}
	}
	return out
}

func pending(seats []liveSeat) bool {
	for _, s := range seats {
		if s.Result == "" {
			return true
		}
	}
	return false
}
