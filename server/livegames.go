package main

type liveSeat struct {
	ID         string `json:"id"`
	Opponent   string `json:"opponent"`
	Country    string `json:"country"`
	MyTurn     bool   `json:"myTurn,omitempty"`
	MyMs       int64  `json:"myMs"`
	RivalMs    int64  `json:"rivalMs"`
	MyScore    int    `json:"myScore,omitempty"`
	RivalScore int    `json:"rivalScore,omitempty"`
	Result     string `json:"result,omitempty"`
}

func (h *hub) blocked(c *client, duplicate bool) bool {
	id := c.player.ID
	switch {
	case c.version < multiProtocol:
		return h.playing(c)
	case duplicate:
		return h.playing(c) || h.hasLive(id)
	}
	return isDuplicate(h.roomOf(id)) && h.playing(c)
}

func (h *hub) cannotCreate(c *client, duplicate bool) bool {
	id := c.player.ID
	switch {
	case c.version < multiProtocol:
		return h.involved(id)
	case duplicate:
		return h.involved(id) || h.hasLive(id)
	}
	return isDuplicate(h.roomOf(id)) && h.involved(id)
}

func (h *hub) viewingGame(c *client) bool {
	return c.room != nil && c.room.active()
}

func (h *hub) timedRooms() []*classicRoom {
	h.mu.Lock()
	defer h.mu.Unlock()
	var out []*classicRoom
	for _, r := range h.rooms {
		if cr, ok := r.(*classicRoom); ok && !cr.untimed {
			out = append(out, cr)
		}
	}
	return out
}

func (h *hub) liveRoomsOf(playerID string) []*classicRoom {
	var out []*classicRoom
	for _, r := range h.timedRooms() {
		if r.hasSeat(playerID) {
			out = append(out, r)
		}
	}
	return out
}

func (h *hub) hasLive(playerID string) bool {
	for _, r := range h.liveRoomsOf(playerID) {
		if r.active() {
			return true
		}
	}
	return false
}

func (h *hub) liveSeats() map[string][]liveSeat {
	out := map[string][]liveSeat{}
	for _, r := range h.timedRooms() {
		for id, item := range r.liveSeats() {
			out[id] = append(out[id], item)
		}
	}
	return out
}

func (h *hub) awayFromLive(playerID string) {
	for _, r := range h.liveRoomsOf(playerID) {
		r.playerAway(playerID)
	}
}

func (h *hub) backToLive(playerID string) {
	for _, r := range h.liveRoomsOf(playerID) {
		r.playerBack(playerID)
	}
}

func (h *hub) answerAdjourn(c *client, m message) {
	if r, ok := h.roomByCode(m.Code).(*classicRoom); ok {
		r.answerFrom(c.player.ID, m.Accept)
	}
}

func (h *hub) refreshLobby(playerID string) {
	if c := h.clientOf(playerID); c != nil {
		c.send(h.lobbyFor(c.player))
	}
}
